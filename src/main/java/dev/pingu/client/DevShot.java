package dev.pingu.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.nio.file.Path;

/** Developer only: -Dpinguclient.shot=/path/out.png (optionally -Dpinguclient.world=true) saves one frame and quits. */
final class DevShot {
	private static final String OUT = System.getProperty("pinguclient.shot");
	private static final boolean WORLD = Boolean.getBoolean("pinguclient.world");
	private static final int TAB = Integer.getInteger("pinguclient.tab", 0);
	private static int ticks = 0;
	private static int worldTicks = 0;
	private static boolean taken = false, worldStarted = false;

	private DevShot() {}

	static void tick(Minecraft mc) {
		if (OUT == null) return;
		ticks++;
		if (WORLD) { worldTick(mc); return; }
		if (ticks == 200) {
			PinguScreen s = new PinguScreen(mc.screen);
			s.devSelectTab(TAB);
			s.devEnable(Integer.getInteger("pinguclient.on", 0));
			s.devScroll(Integer.getInteger("pinguclient.scroll", 0));
			if (Boolean.getBoolean("pinguclient.popup")) s.devPopup();
			mc.setScreen(s);
		}
		if (ticks == 300) shot(mc);
	}

	private static void worldTick(Minecraft mc) {
		if (ticks == 2) mc.options.pauseOnLostFocus = false;
		if (!worldStarted && ticks == 60) {
			worldStarted = true;
			Modules.ENABLED.put("Christmas Sky", true);
			Modules.ENABLED.put("Falling Snow", true);
			Modules.ENABLED.put("Holiday Lights", true);
			Modules.ENABLED.put("Snow Overlay", Boolean.getBoolean("pinguclient.overlay"));
			Modules.ENABLED.put("Winter Fog", Boolean.getBoolean("pinguclient.fog"));
			LevelSettings ls = new LevelSettings("PinguTest", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
				new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
			mc.createWorldOpenFlows().createFreshLevel("PinguTest" + System.nanoTime() % 100000, ls, new WorldOptions(1234L, false, false),
				WorldPresets::createNormalWorldDimensions, mc.screen);
		}
		if (mc.player != null && mc.level != null) {
			worldTicks++;
			if (worldTicks == 5) mc.player.setXRot(-12f);
			if (worldTicks == 220 && !taken) shot(mc);
		}
	}

	private static void shot(Minecraft mc) {
		if (taken) return;
		taken = true;
		Screenshot.takeScreenshot(mc.getMainRenderTarget(), img -> {
			try (NativeImage ni = img) {
				ni.writeToFile(Path.of(OUT));
			} catch (Exception e) {
				e.printStackTrace();
			}
			mc.execute(mc::stop);
		});
	}
}
