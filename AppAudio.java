package dev.layerblinker;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Sound of one program, using Windows' own per-process loopback (Windows 10 2004 or newer).
 * A small helper is compiled by PowerShell and sends that program's audio back to us.
 * It only runs after you pick a window.
 */
public final class AppAudio {
	public record Window(long pid, String program, String title) { }

	public static volatile List<Window> windows = List.of();
	public static volatile boolean loading;

	private AppAudio() { }

	private static ProcessBuilder powershell(String script) {
		String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
		return new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-MTA", "-EncodedCommand", encoded);
	}

	/** Reads the titles of the open windows in the background. */
	public static void refresh() {
		if (!Voice.windows() || loading) return;
		loading = true;
		Thread thread = new Thread(() -> {
			try {
				ProcessBuilder builder = powershell("$ProgressPreference = 'SilentlyContinue';"
						+ "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8;"
						+ "Get-Process | Where-Object { $_.MainWindowTitle } |"
						+ " ForEach-Object { '{0}|{1}|{2}' -f $_.Id, $_.ProcessName, $_.MainWindowTitle }");
				builder.redirectError(ProcessBuilder.Redirect.DISCARD);
				String out = new String(builder.start().getInputStream().readAllBytes(), StandardCharsets.UTF_8);
				List<Window> found = new ArrayList<>();
				for (String line : out.split("\\R")) {
					String[] part = line.trim().split("\\|", 3);
					// Sending Minecraft itself would echo other players back to them.
					if (part.length == 3 && part[0].matches("\\d+")
							&& Long.parseLong(part[0]) != ProcessHandle.current().pid()) {
						found.add(new Window(Long.parseLong(part[0]), part[1], part[2]));
					}
				}
				windows = found;
			} catch (IOException e) {
				Voice.status = "Could not list windows";
			} finally {
				loading = false;
			}
		}, "Toolbox window list");
		thread.setDaemon(true);
		thread.start();
	}

	/** Starts the helper. It writes 48 kHz 16-bit stereo to its output until its input closes. */
	static Process start(long pid) throws IOException {
		ProcessBuilder builder = powershell("$ProgressPreference = 'SilentlyContinue';"
				+ "Add-Type -TypeDefinition @'\n" + SOURCE + "\n'@;"
				+ "[ToolboxLoopback]::Run(" + pid + ")");
		builder.redirectError(ProcessBuilder.Redirect.DISCARD);
		return builder.start();
	}

	// C# 5, which is what the PowerShell built into Windows compiles.
	static final String SOURCE = """
			using System;
			using System.IO;
			using System.Runtime.InteropServices;
			using System.Threading;

			[ComImport, Guid("94ea2b94-e9cc-49e0-c0ff-ee64ca8f5b90"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
			public interface IAgileObject { }

			[ComImport, Guid("72A22D78-CDE4-431D-B8CC-843A71199B6D"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
			public interface IActivateOperation {
				void GetActivateResult(out int result, [MarshalAs(UnmanagedType.IUnknown)] out object activated);
			}

			[ComImport, Guid("41D949AB-9862-444A-80F6-C261334DA5EB"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
			public interface IActivateHandler {
				void ActivateCompleted(IActivateOperation operation);
			}

			[ComImport, Guid("1CB9AD4C-DBFA-4c32-B178-C2F568A703B2"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
			public interface IAudioClient {
				[PreserveSig] int Initialize(int mode, uint flags, long duration, long period, IntPtr format, IntPtr session);
				[PreserveSig] int GetBufferSize(out uint frames);
				[PreserveSig] int GetStreamLatency(out long latency);
				[PreserveSig] int GetCurrentPadding(out uint frames);
				[PreserveSig] int IsFormatSupported(int mode, IntPtr format, IntPtr closest);
				[PreserveSig] int GetMixFormat(out IntPtr format);
				[PreserveSig] int GetDevicePeriod(out long normal, out long minimum);
				[PreserveSig] int Start();
				[PreserveSig] int Stop();
				[PreserveSig] int Reset();
				[PreserveSig] int SetEventHandle(IntPtr handle);
				[PreserveSig] int GetService(ref Guid id, [MarshalAs(UnmanagedType.IUnknown)] out object service);
			}

			[ComImport, Guid("C8ADBD64-E71E-48a0-A4DE-185C395CD317"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
			public interface IAudioCaptureClient {
				[PreserveSig] int GetBuffer(out IntPtr data, out uint frames, out uint flags, out long position, out long time);
				[PreserveSig] int ReleaseBuffer(uint frames);
				[PreserveSig] int GetNextPacketSize(out uint frames);
			}

			public class ToolboxHandler : IActivateHandler, IAgileObject {
				public ManualResetEvent Done = new ManualResetEvent(false);
				public void ActivateCompleted(IActivateOperation operation) { Done.Set(); }
			}

			public static class ToolboxLoopback {
				[StructLayout(LayoutKind.Sequential)]
				struct Params { public int Type; public int ProcessId; public int Mode; }

				[StructLayout(LayoutKind.Sequential)]
				struct Blob { public ushort Kind, A, B, C; public int Size; public IntPtr Data; }

				[StructLayout(LayoutKind.Sequential, Pack = 2)]
				struct Format {
					public ushort Tag, Channels;
					public int Rate, BytesPerSecond;
					public ushort Align, Bits, Extra;
				}

				[DllImport("Mmdevapi.dll", PreserveSig = false)]
				static extern void ActivateAudioInterfaceAsync([MarshalAs(UnmanagedType.LPWStr)] string path, ref Guid id,
						IntPtr activation, IActivateHandler handler, out IActivateOperation operation);

				static void Check(int result) { if (result < 0) Marshal.ThrowExceptionForHR(result); }

				public static void Run(int pid) {
					// Ends this helper as soon as Minecraft closes our input, however it closed.
					Thread watch = new Thread(delegate() {
						try { while (Console.OpenStandardInput().ReadByte() >= 0) { } } catch (Exception) { }
						Environment.Exit(0);
					});
					watch.IsBackground = true;
					watch.Start();

					Params p = new Params(); p.Type = 1; p.ProcessId = pid; p.Mode = 0;
					IntPtr pParams = Marshal.AllocHGlobal(Marshal.SizeOf(typeof(Params)));
					Marshal.StructureToPtr(p, pParams, false);
					Blob blob = new Blob(); blob.Kind = 65; blob.Size = Marshal.SizeOf(typeof(Params)); blob.Data = pParams;
					IntPtr pBlob = Marshal.AllocHGlobal(Marshal.SizeOf(typeof(Blob)));
					Marshal.StructureToPtr(blob, pBlob, false);

					ToolboxHandler handler = new ToolboxHandler();
					Guid clientId = typeof(IAudioClient).GUID;
					IActivateOperation operation;
					ActivateAudioInterfaceAsync("VAD\\\\Process_Loopback", ref clientId, pBlob, handler, out operation);
					if (!handler.Done.WaitOne(5000)) throw new Exception("Windows did not answer");
					int status; object activated;
					operation.GetActivateResult(out status, out activated);
					Check(status);
					IAudioClient client = (IAudioClient) activated;

					Format f = new Format();
					f.Tag = 1; f.Channels = 2; f.Rate = 48000; f.Bits = 16; f.Align = 4; f.BytesPerSecond = 192000;
					IntPtr pFormat = Marshal.AllocHGlobal(Marshal.SizeOf(typeof(Format)));
					Marshal.StructureToPtr(f, pFormat, false);
					// loopback, event driven, convert to our format
					Check(client.Initialize(0, 0x00020000u | 0x00040000u | 0x80000000u, 2000000, 0, pFormat, IntPtr.Zero));
					AutoResetEvent ready = new AutoResetEvent(false);
					Check(client.SetEventHandle(ready.SafeWaitHandle.DangerousGetHandle()));
					Guid captureId = typeof(IAudioCaptureClient).GUID;
					object service;
					Check(client.GetService(ref captureId, out service));
					IAudioCaptureClient capture = (IAudioCaptureClient) service;
					Check(client.Start());

					Stream output = Console.OpenStandardOutput();
					byte[] buffer = new byte[0];
					while (true) {
						ready.WaitOne(100);
						uint next;
						Check(capture.GetNextPacketSize(out next));
						while (next > 0) {
							IntPtr data; uint frames, flags; long position, time;
							Check(capture.GetBuffer(out data, out frames, out flags, out position, out time));
							int bytes = (int) frames * 4;
							if (buffer.Length < bytes) buffer = new byte[bytes];
							if ((flags & 2) != 0) Array.Clear(buffer, 0, bytes);
							else Marshal.Copy(data, buffer, 0, bytes);
							Check(capture.ReleaseBuffer(frames));
							output.Write(buffer, 0, bytes);
							output.Flush();
							Check(capture.GetNextPacketSize(out next));
						}
					}
				}
			}
			""";
}
