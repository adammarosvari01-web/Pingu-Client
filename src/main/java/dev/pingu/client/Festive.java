package dev.pingu.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import org.joml.Vector4f;

import java.util.Random;

/** Runtime for the Christmas visuals (client side only: particles, sky/fog tint, HUD decorations, bells). */
public final class Festive {
	private static final Random RNG = new Random();
	private static final Snow HUD_SNOW = new Snow(120, 99);
	private static double lastX, lastZ;
	private static boolean haveLast;
	private static int bellCooldown;
	private static final long T0 = System.nanoTime();

	private Festive() {}

	static float time() { return (System.nanoTime() - T0) / 1e9f; }

	static boolean on(String name) { return !Config.ejected && Modules.isOn(name); }

	/** Slider 0..10, default 5, as a multiplier 0..2. */
	static float intensity(String name) { return Modules.SLIDERS.getOrDefault(name + ":0", 5f) / 5f; }

	// ------------------------------------------------------------ sky / fog

	private static final int[] AURORA = { 0xFF0B1E4F, 0xFF0D6B66, 0xFF1F8A4A, 0xFF4B2A86, 0xFF8A2748 };

	static float[] skyRgb() {
		float p = (time() / 14f) % AURORA.length;
		int i = (int) p, j = (i + 1) % AURORA.length;
		int c = Gfx.mix(AURORA[i], AURORA[j], p - i);
		return new float[] { ((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f };
	}

	public static int skyColor() {
		float[] c = skyRgb();
		return 0xFF000000 | (Math.round(c[0] * 255) << 16) | (Math.round(c[1] * 255) << 8) | Math.round(c[2] * 255);
	}

	/** Called from the sky mixin. */
	public static boolean skyActive() { return on("Christmas Sky"); }

	/** Called from the fog mixin: tint the fog colour in place. */
	public static void tintFog(Vector4f fog) {
		boolean sky = on("Christmas Sky"), winter = on("Winter Fog");
		if (!sky && !winter) return;
		float r = fog.x, g = fog.y, b = fog.z;
		if (sky) {
			float[] s = skyRgb();
			r = s[0] * 0.9f; g = s[1] * 0.9f; b = s[2] * 0.9f;
		}
		if (winter) {
			r = r * 0.35f + 0.80f * 0.65f; g = g * 0.35f + 0.90f * 0.65f; b = b * 0.35f + 1.00f * 0.65f;
		}
		fog.set(r, g, b, fog.w);
	}

	// ------------------------------------------------------------ particles / sounds

	static void tick(Minecraft mc) {
		if (Config.ejected) return;
		LocalPlayer p = mc.player;
		ClientLevel lv = mc.level;
		if (p == null || lv == null) { haveLast = false; return; }

		double dx = p.getX() - lastX, dz = p.getZ() - lastZ;
		boolean moving = haveLast && dx * dx + dz * dz > 0.0006;
		lastX = p.getX();
		lastZ = p.getZ();
		haveLast = true;

		if (on("Falling Snow")) {
			int n = Math.round(16 * intensity("Falling Snow"));
			double wx = windX(), wz = windZ();
			for (int i = 0; i < n; i++) {
				double x = p.getX() + (RNG.nextDouble() * 2 - 1) * 13;
				double z = p.getZ() + (RNG.nextDouble() * 2 - 1) * 13;
				double y = p.getY() + 2 + RNG.nextDouble() * 8;
				if (!lv.canSeeSky(BlockPos.containing(x, y, z))) continue;
				float size = 0.055f + RNG.nextFloat() * RNG.nextFloat() * 0.12f;
				double fall = -(0.022 + RNG.nextDouble() * 0.03 + size * 0.15);
				flake(mc, x, y, z, size, fall, wx, wz, 200 + RNG.nextInt(90));
			}
		}

		if (moving) {
			double x = p.getX(), y = p.getY() + 0.12, z = p.getZ();
			if (on("Snow Trail")) {
				int n = Math.max(1, Math.round(3 * intensity("Snow Trail")));
				for (int i = 0; i < n; i++) flake(mc, x + (RNG.nextDouble() - 0.5) * 0.35, y + RNG.nextDouble() * 0.5, z + (RNG.nextDouble() - 0.5) * 0.35, 0.03f + RNG.nextFloat() * 0.03f, 0.002 + RNG.nextDouble() * 0.004, (RNG.nextDouble() - 0.5) * 0.01, (RNG.nextDouble() - 0.5) * 0.01, 26 + RNG.nextInt(20));
			}
			if (on("Candy Trail")) {
				int n = Math.max(1, Math.round(2 * intensity("Candy Trail")));
				for (int i = 0; i < n; i++) spawn(lv, new DustParticleOptions(i % 2 == 0 ? 0xE0202A : 0xF4F4F4, 1.1f), x, y + 0.1, z, 0.22, 0.01);
			}
			if (on("Star Trail")) {
				int n = Math.max(1, Math.round(2 * intensity("Star Trail")));
				for (int i = 0; i < n; i++) spawn(lv, i % 3 == 0 ? new DustParticleOptions(0xFFD24A, 1.0f) : ParticleTypes.END_ROD, x, y + 0.3, z, 0.2, 0.012);
			}
			if (on("Holly Trail")) {
				int n = Math.max(1, Math.round(2 * intensity("Holly Trail")));
				for (int i = 0; i < n; i++) spawn(lv, new DustParticleOptions(i % 4 == 0 ? 0xD8212B : 0x1F8A3B, 1.0f), x, y + 0.1, z, 0.25, 0.01);
			}
			if (on("Sleigh Bells") && p.onGround() && --bellCooldown <= 0) {
				bellCooldown = 7 + RNG.nextInt(4);
				mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.5f + RNG.nextFloat() * 0.6f, 0.35f));
			}
		}
	}

	// ------------------------------------------------------------ realistic snow

	private static final String[] FLAKE_TEX = { "soft_snow_0", "soft_snow_1", "soft_snow_2" };

	/** Slowly changing wind (blocks per tick). */
	static double windX() { float t = time(); return 0.010 + 0.009 * Math.sin(t * 0.05) + 0.006 * Math.sin(t * 0.31); }

	static double windZ() { float t = time(); return 0.004 * Math.sin(t * 0.07 + 1.3) + 0.003 * Math.cos(t * 0.23); }

	static TextureAtlasSprite flakeSprite(Minecraft mc, int i) {
		return mc.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(Identifier.fromNamespaceAndPath(Gfx.NS, FLAKE_TEX[i % FLAKE_TEX.length]));
	}

	private static void flake(Minecraft mc, double x, double y, double z, float size, double fall, double wx, double wz, int life) {
		mc.particleEngine.add(new SoftSnowParticle(mc.level, x, y, z, flakeSprite(mc, RNG.nextInt(3)), size, fall, wx, wz, life));
	}

	private static void spawn(ClientLevel lv, ParticleOptions o, double x, double y, double z, double spread, double up) {
		lv.addParticle(o, x + (RNG.nextDouble() - 0.5) * spread, y + RNG.nextDouble() * 0.15, z + (RNG.nextDouble() - 0.5) * spread,
			(RNG.nextDouble() - 0.5) * 0.02, up, (RNG.nextDouble() - 0.5) * 0.02);
	}

	// ------------------------------------------------------------ HUD

	private static final int[] BULBS = { 0xFFFF3B3B, 0xFF3BFF6A, 0xFFFFD84A, 0xFF4AA8FF };

	static void hud(GuiGraphics g, DeltaTracker dt) {
		if (Config.ejected) return;
		boolean lights = on("Holiday Lights"), snow = on("Snow Overlay");
		if (!lights && !snow) return;
		Minecraft mc = Minecraft.getInstance();
		Gfx.k = mc.getWindow().getGuiScale();
		float t = time();
		int w = g.guiWidth(), h = g.guiHeight();

		if (snow) {
			float d = Math.min(1f, 0.25f + 0.375f * intensity("Snow Overlay"));
			HUD_SNOW.draw(g, 0, 0, w, h, t, -1000, -1000, 0, 2, 0.8f, d);
		}
		if (lights) {
			// swagged wire with twinkling bulbs along the top edge
			int seg = 56;
			for (int x = 0; x < w; x += 1) {
				float f = (x % seg) / (float) seg;
				int y = 1 + Math.round(6f * (float) Math.sin(Math.PI * f));
				g.fill(x, y, x + 1, y + 1, 0xFF1B1B1B);
			}
			for (int i = 0; i * 14 + 7 < w; i++) {
				int x = i * 14 + 7;
				float f = (x % seg) / (float) seg;
				float y = 2.5f + 6f * (float) Math.sin(Math.PI * f);
				float tw = 0.55f + 0.45f * (float) Math.sin(t * 3f + i * 1.7f);
				int c = BULBS[i % BULBS.length];
				Gfx.circle(g, x, y + 2.5f, 5f, Gfx.alpha(c, 0.13f * tw));
				Gfx.circle(g, x, y + 2.5f, 2.2f, Gfx.alpha(c, 0.55f + 0.45f * tw));
			}
		}
	}
}
