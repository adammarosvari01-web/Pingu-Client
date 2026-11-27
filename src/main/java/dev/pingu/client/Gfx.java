package dev.pingu.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * Smooth 2D drawing helpers. Shapes are rasterised in PHYSICAL pixels (the pose is temporarily
 * scaled by 1/k) and rounded corners come from a linearly filtered anti-aliased circle texture.
 */
final class Gfx {
	static final String NS = "pinguclient";
	static final Identifier CIRCLE = tex("circle");
	static final Identifier CIRCLE_INV = tex("circle_inv");

	private static final Style STYLE_REG = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath(NS, "ui")));
	private static final Style STYLE_BOLD = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath(NS, "ui_bold")));

	/** Physical pixels per current pose unit. Set by the screen every frame. */
	static float k = 1f;

	static Identifier tex(String name) {
		return Identifier.fromNamespaceAndPath(NS, "textures/gui/" + name + ".png");
	}

	// ---------------------------------------------------------------- shapes

	static void rrect(GuiGraphics g, float x, float y, float w, float h, float r, int argb) {
		int px = Math.round(x * k), py = Math.round(y * k);
		int pw = Math.round((x + w) * k) - px, ph = Math.round((y + h) * k) - py;
		if (pw <= 0 || ph <= 0) return;
		int rp = Math.min(Math.round(r * k), Math.min(pw, ph) / 2);
		g.pose().pushMatrix();
		g.pose().scale(1f / k, 1f / k);
		if (rp <= 0) {
			g.fill(px, py, px + pw, py + ph, argb);
		} else {
			g.fill(px + rp, py, px + pw - rp, py + ph, argb);
			if (ph > 2 * rp) {
				g.fill(px, py + rp, px + rp, py + ph - rp, argb);
				g.fill(px + pw - rp, py + rp, px + pw, py + ph - rp, argb);
			}
			corner(g, CIRCLE, px, py, rp, 0, 0, argb);
			corner(g, CIRCLE, px + pw - rp, py, rp, 64, 0, argb);
			corner(g, CIRCLE, px, py + ph - rp, rp, 0, 64, argb);
			corner(g, CIRCLE, px + pw - rp, py + ph - rp, rp, 64, 64, argb);
		}
		g.pose().popMatrix();
	}

	/** Filled rounded rect with a border drawn as a slightly larger rect underneath (use opaque fills). */
	static void card(GuiGraphics g, float x, float y, float w, float h, float r, float bw, int border, int fill) {
		rrect(g, x, y, w, h, r, border);
		rrect(g, x + bw, y + bw, w - 2 * bw, h - 2 * bw, Math.max(0, r - bw), fill);
	}

	static void circle(GuiGraphics g, float cx, float cy, float r, int argb) {
		rrect(g, cx - r, cy - r, 2 * r, 2 * r, r, argb);
	}

	/** Paints the area OUTSIDE a rounded rect's corners with {@code argb} (to round off images like the face). */
	static void cornerMask(GuiGraphics g, float x, float y, float w, float h, float r, int argb) {
		int px = Math.round(x * k), py = Math.round(y * k);
		int pw = Math.round((x + w) * k) - px, ph = Math.round((y + h) * k) - py;
		int rp = Math.min(Math.round(r * k), Math.min(pw, ph) / 2);
		if (rp <= 0) return;
		g.pose().pushMatrix();
		g.pose().scale(1f / k, 1f / k);
		corner(g, CIRCLE_INV, px, py, rp, 0, 0, argb);
		corner(g, CIRCLE_INV, px + pw - rp, py, rp, 64, 0, argb);
		corner(g, CIRCLE_INV, px, py + ph - rp, rp, 0, 64, argb);
		corner(g, CIRCLE_INV, px + pw - rp, py + ph - rp, rp, 64, 64, argb);
		g.pose().popMatrix();
	}

	private static void corner(GuiGraphics g, Identifier t, int x, int y, int size, int u, int v, int argb) {
		g.blit(RenderPipelines.GUI_TEXTURED, t, x, y, (float) u, (float) v, size, size, 64, 64, 128, 128, argb);
	}

	static void sprite(GuiGraphics g, Identifier t, float x, float y, int w, int h) {
		g.blit(RenderPipelines.GUI_TEXTURED, t, Math.round(x), Math.round(y), 0f, 0f, w, h, w, h);
	}

	// ---------------------------------------------------------------- text

	static Component text(String s, boolean bold) {
		return Component.literal(s).setStyle(bold ? STYLE_BOLD : STYLE_REG);
	}

	/** Text size in layout units: 1.0 == 9 units tall font. Anchored at its top-left. */
	static void text(GuiGraphics g, Font font, String s, float x, float y, float scale, boolean bold, int argb) {
		Component c = text(s, bold);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		g.drawString(font, c, 0, 0, argb, false);
		g.pose().popMatrix();
	}

	static float width(Font font, String s, float scale, boolean bold) {
		return font.width(text(s, bold)) * scale;
	}

	static int alpha(int argb, float a) {
		int al = Math.max(0, Math.min(255, Math.round(((argb >>> 24) & 0xFF) * a)));
		return (al << 24) | (argb & 0xFFFFFF);
	}

	static int mix(int a, int b, float t) {
		t = Math.max(0, Math.min(1, t));
		int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, aa = (a >>> 24) & 255;
		int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255, ba = (b >>> 24) & 255;
		return (Math.round(aa + (ba - aa) * t) << 24) | (Math.round(ar + (br - ar) * t) << 16)
			| (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
	}
}
