package dev.layerblinker;

import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.ClientVoicechatConnectionEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MergeClientSoundEvent;

/** Loaded by Simple Voice Chat itself, and only when it is installed. */
public final class VoicePlugin implements VoicechatPlugin {
	@Override
	public String getPluginId() {
		return "layerblinker";
	}

	@Override
	public void registerEvents(EventRegistration registration) {
		Voice.pluginLoaded = true;
		registration.registerEvent(ClientVoicechatConnectionEvent.class, event -> {
			Voice.connected = event.isConnected();
			if (!event.isConnected()) Voice.silence();
		});
		// Extra audio is mixed into your own transmission, so server voice permissions still apply.
		registration.registerEvent(MergeClientSoundEvent.class, event -> {
			short[] frame = Voice.nextFrame(() -> event.getVoicechat().isPushToTalkKeyPressed(),
					event.getVoicechat().isMuted() || event.getVoicechat().isDisabled());
			if (frame != null) event.mergeAudio(frame);
		});
	}
}
