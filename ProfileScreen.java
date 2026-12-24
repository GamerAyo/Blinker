package dev.layerblinker;

import com.google.gson.Gson;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ProfileScreen extends Screen {
	private static final int W = 312;
	private static final Gson GSON = new Gson();

	private final Profiles profiles;
	private final Config config;
	private final Screen parent;

	private int browsing = 0;
	private String name = "My profile";
	private String message = "";
	private String confirm = "";
	private int left;
	private int top;

	public ProfileScreen(Profiles profiles, Config config, Screen parent) {
		super(Component.literal("Profiles"));
		this.profiles = profiles;
		this.config = config;
		this.parent = parent;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void init() {
		left = (width - W) / 2;
		top = Math.max(2, (height - 200) / 2);
		browsing = Math.max(0, Math.min(browsing, config.profiles.size() - 1));

		EditBox box = new EditBox(font, left, top + 16, 208, 18, Component.literal("Profile name"));
		box.setMaxLength(32);
		box.setValue(name);
		box.setResponder(value -> name = value);
		addRenderableWidget(box);
		add("Create new", 212, 16, 100, this::create);

		add("<", 0, 40, 20, () -> browse(-1));
		add(">", 292, 40, 20, () -> browse(1));

		add("Load", 0, 64, 60, this::loadProfile);
		add("Overwrite", 62, 64, 66, this::overwrite);
		add("Rename", 130, 64, 58, this::rename);
		add("Duplicate", 190, 64, 66, this::duplicate);
		add("Delete", 258, 64, 54, this::delete);

		add("Use on this server", 0, 100, 154, this::bind);
		add("Forget this server", 158, 100, 154, this::unbind);

		add("Export", 0, 124, 100, this::exportProfile);
		add("Import", 106, 124, 100, this::importProfile);
		add("Undo load", 212, 124, 100, () -> {
			if (config.previous == null) {
				message = "Nothing to undo";
			} else {
				profiles.undo(minecraft);
				message = "Restored";
			}
		});

		add("Done", 106, 176, 100, this::onClose);
	}

	private void add(String label, int x, int y, int w, Runnable action) {
		addRenderableWidget(Button.builder(Component.literal(label), button -> {
			message = "";
			action.run();
			config.save();
			if (minecraft.gui.screen() == this) rebuildWidgets();
		}).bounds(left + x, top + y, w, 18).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.text(font, "Profiles", left, top, 0xFFFFFFFF, true);
		g.text(font, message, left + 60, top, 0xFFFFD75E, true);
		String shown = config.profiles.isEmpty() ? "No profiles yet" : config.profiles.get(browsing).name;
		g.centeredText(font, shown, left + W / 2, top + 45, 0xFFFFFFFF);
		String bound = config.servers.get(Profiles.serverKey(minecraft));
		String server = minecraft.player == null ? "Join a world to set a server profile"
				: "This server: " + (bound == null ? "no profile" : bound);
		g.centeredText(font, server, left + W / 2, top + 88, 0xFFAAB0BD);
		g.centeredText(font, "Profiles hold layers, timers, steps and style.", left + W / 2, top + 150, 0xFF7C8496);
		g.centeredText(font, "Saved patterns are shared by all of them.", left + W / 2, top + 162, 0xFF7C8496);
	}

	private Config.Profile selected() {
		return config.profiles.isEmpty() ? null : config.profiles.get(browsing);
	}

	private boolean confirmed(String action) {
		if (confirm.equals(action)) {
			confirm = "";
			return true;
		}
		confirm = action;
		message = "Click again to confirm";
		return false;
	}

	private String unusedName(String base) {
		String result = base;
		for (int n = 2; profiles.find(result) != null; n++) result = base + " " + n;
		return result;
	}

	private void select(Config.Profile profile) {
		config.profiles.add(profile);
		browsing = config.profiles.size() - 1;
		name = profile.name;
	}

	private void browse(int change) {
		if (config.profiles.isEmpty()) return;
		browsing = Math.floorMod(browsing + change, config.profiles.size());
		name = config.profiles.get(browsing).name;
		confirm = "";
	}

	private void create() {
		String clean = name.trim();
		if (clean.isEmpty() || profiles.find(clean) != null) {
			message = "Type a new, unused name";
			return;
		}
		select(profiles.capture(minecraft, clean));
		message = "Created";
	}

	private void loadProfile() {
		if (selected() == null) return;
		profiles.load(minecraft, selected());
		message = "Loaded";
	}

	private void overwrite() {
		Config.Profile old = selected();
		if (old == null || !confirmed("overwrite:" + old.name)) return;
		config.profiles.set(browsing, profiles.capture(minecraft, old.name));
		message = "Saved current settings";
	}

	private void rename() {
		Config.Profile profile = selected();
		String clean = name.trim();
		if (profile == null) return;
		if (clean.isEmpty() || profiles.find(clean) != null) {
			message = "Type a new, unused name";
			return;
		}
		config.servers.replaceAll((server, used) -> used.equals(profile.name) ? clean : used);
		profile.name = clean;
		message = "Renamed";
	}

	private void duplicate() {
		Config.Profile profile = selected();
		if (profile == null) return;
		Config.Profile copy = GSON.fromJson(GSON.toJson(profile), Config.Profile.class);
		copy.name = unusedName(profile.name);
		select(copy);
		message = "Duplicated";
	}

	private void delete() {
		Config.Profile profile = selected();
		if (profile == null || !confirmed("delete:" + profile.name)) return;
		config.servers.values().removeIf(profile.name::equals);
		config.profiles.remove(browsing);
		message = "Deleted";
	}

	private void bind() {
		if (selected() == null || minecraft.player == null) return;
		config.servers.put(Profiles.serverKey(minecraft), selected().name);
		message = "Loads when you join";
	}

	private void unbind() {
		if (minecraft.player != null) config.servers.remove(Profiles.serverKey(minecraft));
	}

	private void exportProfile() {
		if (selected() == null) return;
		minecraft.keyboardHandler.setClipboard(GSON.toJson(selected()));
		message = "Copied to clipboard";
	}

	private void importProfile() {
		Config.Profile profile = null;
		try {
			profile = GSON.fromJson(minecraft.keyboardHandler.getClipboard(), Config.Profile.class);
		} catch (RuntimeException e) {
			// Not a profile; handled below.
		}
		if (profile == null || profile.settings == null || profile.layers == null) {
			message = "Clipboard has no profile";
			return;
		}
		String base = profile.name == null || profile.name.isBlank() ? "Imported" : profile.name.trim();
		if (base.length() > 32) base = base.substring(0, 32);
		profile.name = unusedName(base);
		select(profile);
		message = "Imported. Press Load";
	}
}
