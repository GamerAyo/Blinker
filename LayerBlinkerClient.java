package dev.layerblinker;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public final class LayerBlinkerClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		Config config = Config.load();
		Engine engine = new Engine(config);

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("layerblinker", "main"));
		KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.layerblinker.open", InputConstants.Type.KEYBOARD, InputConstants.KEY_K, category));
		KeyMapping play = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.layerblinker.play", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (open.consumeClick()) {
				if (client.player != null) client.gui.setScreen(new BlinkerScreen(engine, config));
			}
			while (play.consumeClick()) {
				if (client.player != null) engine.togglePlay(client);
			}
			engine.tick(client);
		});

		ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> {
			if (!config.resumeTimers) java.util.Arrays.fill(config.intervals, 0);
		});
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(() -> engine.halt(client)));
		ClientLifecycleEvents.CLIENT_STOPPING.register(engine::halt);
	}
}
