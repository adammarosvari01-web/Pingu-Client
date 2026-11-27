package dev.pingu.client;

import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.glfw.GLFW;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Tiny properties-file config (config/pinguclient.properties). */
final class Config {
	static int menuKey = GLFW.GLFW_KEY_RIGHT_SHIFT;
	static int theme = 0;
	/** Session-only switch: when true every Pingu feature is off and the menu key does nothing. */
	static boolean ejected = false;

	private Config() {}

	private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("pinguclient.properties"); }

	static void load() {
		Path f = file();
		if (!Files.exists(f)) return;
		Properties p = new Properties();
		try (InputStream in = Files.newInputStream(f)) {
			p.load(in);
		} catch (Exception e) {
			return;
		}
		try { menuKey = Integer.parseInt(p.getProperty("menuKey", String.valueOf(menuKey))); } catch (NumberFormatException ignored) {}
		try { theme = Integer.parseInt(p.getProperty("theme", "0")); } catch (NumberFormatException ignored) {}
		for (String k : p.stringPropertyNames()) {
			String v = p.getProperty(k);
			if (k.startsWith("on.")) Modules.ENABLED.put(k.substring(3), Boolean.parseBoolean(v));
			else if (k.startsWith("bind.")) Modules.BINDS.put(k.substring(5), v);
			else if (k.startsWith("slider.")) {
				try { Modules.SLIDERS.put(k.substring(7), Float.parseFloat(v)); } catch (NumberFormatException ignored) {}
			}
		}
	}

	static void save() {
		Properties p = new Properties();
		p.setProperty("menuKey", String.valueOf(menuKey));
		p.setProperty("theme", String.valueOf(theme));
		Modules.ENABLED.forEach((k, v) -> p.setProperty("on." + k, String.valueOf(v)));
		Modules.BINDS.forEach((k, v) -> p.setProperty("bind." + k, v));
		Modules.SLIDERS.forEach((k, v) -> p.setProperty("slider." + k, String.valueOf(v)));
		try (OutputStream out = Files.newOutputStream(file())) {
			p.store(out, "Pingu Client");
		} catch (Exception ignored) {
		}
	}

	static void reset() {
		Modules.ENABLED.clear();
		Modules.ANIM.clear();
		Modules.BINDS.clear();
		Modules.SLIDERS.clear();
		menuKey = GLFW.GLFW_KEY_RIGHT_SHIFT;
		theme = 0;
		Theme.apply(0);
	}
}
