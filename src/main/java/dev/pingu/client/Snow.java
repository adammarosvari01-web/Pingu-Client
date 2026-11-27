package dev.pingu.client;

import net.minecraft.client.gui.GuiGraphics;

/** Layered, parallax snowfall: tiny dust, soft glowing flakes and spinning crystals. Optionally pushed away by the cursor. */
final class Snow {
	private final int n;
	private final float[] bx, by, ph, sz, sp, fq, am;
	private final int[] layer;

	Snow(int count, long seed) {
		n = count;
		bx = new float[n]; by = new float[n]; ph = new float[n]; sz = new float[n]; sp = new float[n]; fq = new float[n]; am = new float[n];
		layer = new int[n];
		java.util.Random r = new java.util.Random(seed);
		for (int i = 0; i < n; i++) {
			float q = r.nextFloat();
			int l = q < 0.58f ? 0 : q < 0.9f ? 1 : 2;
			layer[i] = l;
			bx[i] = r.nextFloat();
			by[i] = r.nextFloat();
			ph[i] = r.nextFloat() * 6.2832f;
			fq[i] = 0.4f + r.nextFloat() * 0.8f;
			switch (l) {
				case 0 -> { sz[i] = 0.45f + r.nextFloat() * 0.4f; sp[i] = 5f + r.nextFloat() * 4f; am[i] = 2.5f; }
				case 1 -> { sz[i] = 0.9f + r.nextFloat() * 0.6f; sp[i] = 10f + r.nextFloat() * 6f; am[i] = 5f; }
				default -> { sz[i] = 1.6f + r.nextFloat() * 1.0f; sp[i] = 18f + r.nextFloat() * 8f; am[i] = 8f; }
			}
		}
	}

	/** Draws flakes whose layer is within [minLayer, maxLayer] inside the box; coordinates in the current pose units. */
	void draw(GuiGraphics g, float x0, float y0, float w, float h, float t, float mx, float my, int minLayer, int maxLayer, float alphaMul, float density) {
		int limit = Math.round(n * Math.max(0f, Math.min(1f, density)));
		for (int i = 0; i < limit; i++) {
			int l = layer[i];
			if (l < minLayer || l > maxLayer) continue;
			float y = ((by[i] * h + t * sp[i]) % h + h) % h;
			float x = x0 + bx[i] * w + (float) Math.sin(t * fq[i] + ph[i]) * am[i] + (float) Math.sin(t * 0.23f + y * 0.02f) * 3f * (l + 1);
			float yy = y0 + y;
			if (mx > -900) {
				float dx = x - mx, dy = yy - my;
				float d2 = dx * dx + dy * dy, R = 26f;
				if (d2 < R * R && d2 > 0.01f) {
					float d = (float) Math.sqrt(d2), push = (1f - d / R) * 9f;
					x += dx / d * push;
					yy += dy / d * push;
				}
			}
			float tw = 0.75f + 0.25f * (float) Math.sin(t * 2.3f + ph[i] * 3f);
			float a = alphaMul * tw;
			if (l == 0) {
				Gfx.circle(g, x, yy, sz[i], Gfx.alpha(0xFFFFFFFF, 0.30f * a));
			} else if (l == 1) {
				Gfx.circle(g, x, yy, sz[i] * 2.4f, Gfx.alpha(0xFFDDEEFF, 0.07f * a));
				Gfx.circle(g, x, yy, sz[i], Gfx.alpha(0xFFFFFFFF, 0.55f * a));
			} else {
				var ps = g.pose();
				ps.pushMatrix();
				ps.translate(x, yy);
				ps.rotate(t * 0.5f * (i % 2 == 0 ? 1 : -1) + ph[i]);
				int col = Gfx.alpha(0xFFEFF8FF, 0.8f * a);
				for (int k = 0; k < 3; k++) {
					Gfx.rrect(g, -0.22f, -sz[i] * 1.6f, 0.44f, sz[i] * 3.2f, 0.22f, col);
					ps.rotate(1.0472f);
				}
				ps.popMatrix();
			}
		}
	}
}
