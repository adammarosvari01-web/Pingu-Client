package dev.pingu.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class PinguClient implements ClientModInitializer {
	private static boolean wasDown = false;
	private static boolean mpAsked = false;

	@Override
	public void onInitializeClient() {
		Config.load();
		Theme.apply(Config.theme);
		ClientTickEvents.END_CLIENT_TICK.register(PinguClient::tick);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(Gfx.NS, "festive"), Festive::hud);
	}

	/** Turns everything off until the game is restarted. The mod stays in the mod list. */
	static void eject(Minecraft mc) {
		Config.save();
		Config.ejected = true;
		if (mc.screen instanceof PinguScreen) mc.setScreen(null);
	}

	private static void tick(Minecraft mc) {
		if (mc.getWindow() == null) return;
		mpWarning(mc);
		Festive.tick(mc);
		Combat.tick(mc);
		if (Config.ejected) return;

		// polling works in-world, in multiplayer and over every screen
		boolean down = InputConstants.isKeyDown(mc.getWindow(), Config.menuKey);
		if (down && !wasDown && canOpen(mc.screen)) {
			mc.setScreen(new PinguScreen(mc.screen));
		}
		wasDown = down;

		DevShot.tick(mc);
	}

	/** Shows the HvH warning the first time the Multiplayer screen opens in a session. */
	private static void mpWarning(Minecraft mc) {
		if (mpAsked || Config.ejected || !(mc.screen instanceof JoinMultiplayerScreen mp)) return;
		mpAsked = true;
		mc.setScreen(new ConfirmScreen(
			yes -> {
				Combat.mpAck = yes;
				mc.setScreen(mp);
			},
			Component.literal("Pingu Client: HvH servers only"),
			Component.literal("The combat modules (Aim Assist, Trigger Bot, AutoClicker, Auto Totem, Hit Boxes) are intended for HvH servers "
				+ "and other servers that allow cheating. Do not use them anywhere that forbids it."),
			Component.literal("I understand, enable combat"),
			Component.literal("Keep combat off")));
	}

	private static boolean canOpen(Screen s) {
		if (s instanceof PinguScreen) return false;
		if (s instanceof ChatScreen) return false;
		return !(s != null && s.getFocused() instanceof EditBox eb && eb.isFocused());
	}
}
