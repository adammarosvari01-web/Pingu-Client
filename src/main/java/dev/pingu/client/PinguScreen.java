package dev.pingu.client;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import dev.pingu.client.Modules.Item;
import dev.pingu.client.Modules.Kind;
import dev.pingu.client.Modules.Tab;
import dev.pingu.client.PenguinArt.Mood;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.PlayerSkin;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Pingu Client click GUI. Opens with the menu key (Right Shift by default). */
public final class PinguScreen extends Screen {
	// ---- layout (units of the 440x236 design space; the whole thing is scaled to fit the window)
	private static final float W = 440, H = 236, SW = 104;
	private static final float CX0 = SW, CX1 = W - 5, CY0 = 5, CY1 = H - 5, CW = CX1 - CX0;
	private static final float FOOT_Y = H - 31, VIEW_Y0 = 44, VIEW_Y1 = FOOT_Y - 2;
	private static final float CARD_W = 154, CARD_H = 40, CARD_GX = 8, CARD_GY = 6, GRID_X = 112;

	private static final int C_TEXT = 0xFFF2F2F2, C_DIM = 0xFF8C8C8C, C_FAINT = 0xFF5E5E5E;

	private final Minecraft mc = Minecraft.getInstance();
	private final Screen parent;
	private final long start = System.nanoTime();
	private long lastFrame = System.nanoTime();

	private final Supplier<PlayerSkin> skin;
	private final String userName;

	private Tab tab = Tab.COMBAT;
	private String query = "";
	private boolean searchFocus;
	private float scroll, scrollTarget;
	private float tabHighlightY = tabY(Tab.COMBAT);
	private final float[] tabHover = new float[Tab.values().length];
	private boolean armed;
	private float logoHop = -1f;
	private boolean keyBinding;
	private long ejectArmUntil;
	private long flashUntil;
	private String flashText = "";

	// right-click settings popup
	private static final float PW = 172;
	private String popMod = null;
	private boolean popOpen;
	private float popAnim, popFromX, popFromY;
	private boolean binding;
	private int dragSlider = -1;

	// frame transform / mouse in layout units
	private float f = 1f, ox, oy, mx, my;

	private static final class Walker {
		float x, dir, speed, seed, hop = -1f;
		Walker(float x, float dir, float speed, float seed) { this.x = x; this.dir = dir; this.speed = speed; this.seed = seed; }
	}
	private final Walker[] walkers = {
		new Walker(170, 1, 16, 0.0f), new Walker(290, -1, 21, 1.7f), new Walker(380, -1, 13, 3.1f)
	};

	private final Snow snow = new Snow(150, 7);

	public PinguScreen(Screen parent) {
		super(Component.literal("Pingu Client"));
		this.parent = parent;
		GameProfile gp = mc.getGameProfile();
		this.skin = mc.getSkinManager().createLookup(gp, false);
		this.userName = mc.getUser().getName();
	}

	// ---- dev hooks (screenshots)
	void devScroll(float v) { scroll = scrollTarget = v; }

	void devEnable(int n) {
		List<Item> l = Modules.LISTS.get(tab);
		if (l == null) return;
		for (int i = 0; i < Math.min(n, l.size()); i++) { Modules.ENABLED.put(l.get(i).name(), true); Modules.ANIM.put(l.get(i).name(), 1f); }
	}

	void devPopup() {
		List<Item> l = Modules.LISTS.get(tab);
		if (l == null || l.isEmpty()) return;
		popMod = l.get(0).name(); popOpen = true; popAnim = 1f; popFromX = 200; popFromY = 100;
	}

	void devSelectTab(int i) {
		tab = Tab.values()[Math.floorMod(i, Tab.values().length)];
		tabHighlightY = tabY(tab);
	}

	@Override
	public boolean isPauseScreen() { return false; }

	@Override
	public void onClose() {
		Config.save();
		mc.setScreen(parent);
	}

	// ------------------------------------------------------------------ helpers

	// icon ids in drawIcon(): combat, movement, visuals(snowflake), settings, configs, theme
	private static final int[] ICON = { 0, 1, 10, 6, 7, 8 };

	private static float tabY(Tab t) {
		int i = t.ordinal();
		return i < 3 ? 61 + 15 * i : 120 + 15 * (i - 3);
	}

	private float time() { return (System.nanoTime() - start) / 1e9f; }

	private static float clamp01(float v) { return Math.max(0f, Math.min(1f, v)); }

	private static float easeOutBack(float x) {
		float c1 = 1.1f, c3 = c1 + 1f;
		float u = x - 1f;
		return 1f + c3 * u * u * u + c1 * u * u;
	}

	private static boolean in(float px, float py, float x, float y, float w, float h) {
		return px >= x && px < x + w && py >= y && py < y + h;
	}

	private void click(float pitch) {
		mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch));
	}

	private void flash(String s) {
		flashText = s;
		flashUntil = System.nanoTime() + 1_600_000_000L;
	}

	private List<Item> visibleItems() {
		List<Item> out = new ArrayList<>();
		String q = query.trim().toLowerCase();
		if (q.isEmpty()) {
			List<Item> l = Modules.LISTS.get(tab);
			if (l != null) out.addAll(l);
		} else {
			for (Tab t : Tab.values()) {
				if (t.general) continue;
				List<Item> l = Modules.LISTS.get(t);
				if (l == null) continue;
				for (Item m : l) if (m.name().toLowerCase().contains(q)) out.add(m);
			}
		}
		return out;
	}

	private float contentHeight(int n) { return Math.max(0, (n + 1) / 2) * (CARD_H + CARD_GY) - CARD_GY; }

	private float maxScroll() { return Math.max(0f, contentHeight(visibleItems().size()) - (VIEW_Y1 - VIEW_Y0) + 6f); }

	private static float cardX(int i) { return GRID_X + (i % 2) * (CARD_W + CARD_GX); }

	private float cardY(int i) { return VIEW_Y0 + (i / 2) * (CARD_H + CARD_GY) - scroll; }

	// ------------------------------------------------------------------ render

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		if (!InputConstants.isKeyDown(mc.getWindow(), Config.menuKey)) armed = true;

		long now = System.nanoTime();
		float dt = Math.min(0.05f, (now - lastFrame) / 1e9f);
		lastFrame = now;
		float t = time();

		g.fill(0, 0, width, height, Gfx.alpha(0xB0000000, clamp01(t / 0.18f)));
		float open = easeOutBack(clamp01(t / 0.3f));
		float fit = Math.min(1f, Math.min((width - 10f) / W, (height - 10f) / H));
		f = fit * (0.88f + 0.12f * open);
		ox = Math.round((width - W * f) / 2f);
		oy = Math.round((height - H * f) / 2f);
		Gfx.k = mc.getWindow().getGuiScale() * f;
		mx = (mouseX - ox) / f;
		my = (mouseY - oy) / f;

		scrollTarget = Math.max(0, Math.min(maxScroll(), scrollTarget));
		scroll += (scrollTarget - scroll) * Math.min(1f, dt * 14f);
		tabHighlightY += (tabY(tab) - tabHighlightY) * Math.min(1f, dt * 16f);
		for (int i = 0; i < tabHover.length; i++) {
			boolean h = in(mx, my, 6, tabY(Tab.values()[i]), 92, 13);
			tabHover[i] += ((h ? 1f : 0f) - tabHover[i]) * Math.min(1f, dt * 16f);
		}
		updateWalkers(dt);
		if (logoHop >= 0f) { logoHop += dt / 0.65f; if (logoHop >= 1f) logoHop = -1f; }

		Font font = mc.font;
		g.pose().pushMatrix();
		g.pose().translate(ox, oy);
		g.pose().scale(f, f);

		Gfx.rrect(g, -4, -2, W + 8, H + 8, 19, 0x22000000);
		Gfx.rrect(g, -2, 0, W + 4, H + 4, 17, 0x33000000);
		Gfx.card(g, 0, 0, W, H, 14, 1f, Theme.panelBorder, Theme.panel);
		Gfx.rrect(g, CX0, CY0, CW, CY1 - CY0, 10, Theme.content);

		boolean snowOn = Modules.isOn("Menu Snow");
		if (snowOn) snow.draw(g, 4, 4, W - 8, H - 8, t, mx, my, 0, 1, 1f, 1f);

		drawSidebar(g, font, t);
		drawContent(g, font, t, dt);
		drawHeader(g, font);
		drawFooter(g, t);
		if (snowOn) snow.draw(g, 4, 4, W - 8, H - 8, t, mx, my, 2, 2, 0.5f, 1f);
		drawFlash(g, font);
		drawPopup(g, font, dt);

		g.pose().popMatrix();
	}

	// ------------------------------------------------------------------ sidebar

	private void drawSidebar(GuiGraphics g, Font font, float t) {
		if (logoHop >= 0f) PenguinArt.draw(g, 21, 42, 28, Mood.HOP, t, 0, logoHop, false);
		else PenguinArt.draw(g, 21, 42, 28, Mood.IDLE_WAVE, t, 0, 0, false);
		Gfx.text(g, font, "PINGU", 41, 12, 1.0f, true, C_TEXT);
		Gfx.text(g, font, "CLIENT  v1.0", 41, 25, 0.55f, false, C_FAINT);

		Gfx.text(g, font, "MODULES", 12, 49, 0.55f, true, C_FAINT);
		Gfx.text(g, font, "GENERAL", 12, 108, 0.55f, true, C_FAINT);

		Gfx.card(g, 6, tabHighlightY, 92, 13, 4.5f, 0.7f, Theme.selBorder, Theme.sel);

		Tab[] tabs = Tab.values();
		for (int i = 0; i < tabs.length; i++) {
			Tab tb = tabs[i];
			float y = tabY(tb);
			boolean sel = tb == tab && query.isBlank();
			float hv = tabHover[i];
			if (!sel && hv > 0.02f) Gfx.rrect(g, 6, y, 92, 13, 4.5f, Gfx.alpha(Theme.card, hv));
			int col = sel ? Theme.accent : Gfx.mix(C_DIM, 0xFFDCDCDC, hv);
			drawIcon(g, ICON[i], 14f, y + 6.5f, col, sel ? Theme.sel : (hv > 0.5f ? Theme.card : Theme.panel));
			Gfx.text(g, font, tb.label, 26, y + 2.8f, 0.78f, sel, sel ? C_TEXT : col);
		}

		float py = H - 42;
		Gfx.card(g, 6, py, 92, 36, 8, 0.8f, Theme.border, Theme.card);
		PlayerFaceRenderer.draw(g, skin.get(), 12, (int) py + 6, 24);
		Gfx.cornerMask(g, 12, py + 6, 24, 24, 7, Theme.card);
		Gfx.circle(g, 34.5f, py + 28.5f, 4f, Theme.card);
		Gfx.circle(g, 34.5f, py + 28.5f, 2.6f, Theme.accent);
		String nm = userName.length() > 11 ? userName.substring(0, 10) + "…" : userName;
		Gfx.text(g, font, nm, 43, py + 10.5f, 0.78f, true, C_TEXT);
		Gfx.text(g, font, Config.ejected ? "Ejected" : "Online", 43, py + 22, 0.58f, false, C_DIM);
	}

	/** Tiny hand-built pictograms so every tab has an icon without extra textures. */
	private void drawIcon(GuiGraphics g, int i, float cx, float cy, int c, int bg) {
		var ps = g.pose();
		switch (i) {
			case 0 -> {
				for (float a : new float[] { 0.785f, -0.785f }) {
					ps.pushMatrix(); ps.translate(cx, cy); ps.rotate(a);
					Gfx.rrect(g, -0.9f, -5f, 1.8f, 10f, 0.9f, c);
					ps.popMatrix();
				}
				Gfx.circle(g, cx, cy, 1.3f, c);
			}
			case 1 -> {
				Gfx.rrect(g, cx - 5, cy - 0.9f, 7, 1.8f, 0.9f, c);
				ps.pushMatrix(); ps.translate(cx + 2.2f, cy); ps.rotate(0.785f);
				Gfx.rrect(g, -3f, -3f, 3f, 3f, 0.6f, c);
				ps.popMatrix();
			}
			case 6 -> {
				for (int k = 0; k < 4; k++) {
					ps.pushMatrix(); ps.translate(cx, cy); ps.rotate(k * 0.785f);
					Gfx.rrect(g, -0.9f, -5f, 1.8f, 10f, 0.5f, c);
					ps.popMatrix();
				}
				Gfx.circle(g, cx, cy, 3.6f, c);
				Gfx.circle(g, cx, cy, 1.7f, bg);
			}
			case 7 -> {
				Gfx.rrect(g, cx - 5f, cy - 3.6f, 4.5f, 2.6f, 1f, c);
				Gfx.rrect(g, cx - 5f, cy - 2.2f, 10f, 6.6f, 1.5f, c);
			}
			case 8 -> {
				Gfx.circle(g, cx, cy, 4.6f, c);
				Gfx.circle(g, cx + 2.2f, cy - 1.6f, 3.8f, bg);
			}
			default -> { // 10: snowflake
				ps.pushMatrix(); ps.translate(cx, cy);
				for (int k = 0; k < 3; k++) {
					Gfx.rrect(g, -0.7f, -5.2f, 1.4f, 10.4f, 0.7f, c);
					ps.rotate(1.0472f);
				}
				Gfx.circle(g, 0, 0, 1.4f, c);
				ps.popMatrix();
			}
		}
	}

	// ------------------------------------------------------------------ header / footer

	private void drawHeader(GuiGraphics g, Font font) {
		float tx = CX0 + 12;
		Gfx.text(g, font, "Hello,", tx, 17, 0.85f, false, C_DIM);
		float hw = Gfx.width(font, "Hello, ", 0.85f, false);
		String nm = userName.length() > 14 ? userName.substring(0, 13) + "…" : userName;
		Gfx.text(g, font, nm, tx + hw, 17, 0.85f, true, C_TEXT);
		float nw = Gfx.width(font, nm, 0.85f, true);

		String clock = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
		float px = tx + hw + nw + 10;
		float cw = Gfx.width(font, clock, 0.78f, true);
		Gfx.card(g, px, 13, cw + 14, 16, 8, 0.7f, Theme.border, Theme.card);
		Gfx.text(g, font, clock, px + 7, 17.4f, 0.78f, true, C_TEXT);

		float sw = 84, sx = CX1 - 10 - sw, sy = 11;
		boolean hov = in(mx, my, sx, sy, sw, 20);
		Gfx.card(g, sx, sy, sw, 20, 7, 0.8f, searchFocus ? Theme.accent : (hov ? Theme.selBorder : Theme.border), Theme.panel);
		Gfx.circle(g, sx + 10, sy + 9.5f, 3.4f, C_DIM);
		Gfx.circle(g, sx + 10, sy + 9.5f, 2.3f, Theme.panel);
		var ps = g.pose();
		ps.pushMatrix(); ps.translate(sx + 12.6f, sy + 12.4f); ps.rotate(-0.785f);
		Gfx.rrect(g, -0.5f, -0.4f, 1f, 3.6f, 0.45f, C_DIM);
		ps.popMatrix();
		float maxW = sw - 26;
		String shown = query;
		while (shown.length() > 1 && Gfx.width(font, shown, 0.78f, false) > maxW) shown = shown.substring(1);
		if (query.isEmpty() && !searchFocus) {
			Gfx.text(g, font, "Search", sx + 19, sy + 5.6f, 0.78f, false, C_FAINT);
		} else {
			Gfx.text(g, font, shown, sx + 19, sy + 5.6f, 0.78f, false, C_TEXT);
			if (searchFocus && (int) (time() * 2.2f) % 2 == 0) {
				float cxp = sx + 19 + Gfx.width(font, shown, 0.78f, false) + 0.6f;
				Gfx.rrect(g, cxp, sy + 5, 0.9f, 10, 0.45f, C_TEXT);
			}
		}
		Gfx.rrect(g, CX0 + 10, 39, CW - 20, 0.6f, 0.3f, Theme.line);
	}

	private void drawFooter(GuiGraphics g, float t) {
		Gfx.rrect(g, CX0, FOOT_Y, CW, CY1 - FOOT_Y, 10, Theme.footer);
		Gfx.rrect(g, CX0 + 10, FOOT_Y, CW - 20, 0.6f, 0.3f, Theme.line);
		if (!Modules.isOn("Penguin Parade")) return;
		for (Walker w : walkers) {
			if (w.hop >= 0f) PenguinArt.draw(g, w.x, H - 7.5f, 19, Mood.HOP, t, w.seed, w.hop, w.dir < 0);
			else PenguinArt.draw(g, w.x, H - 7.5f, 19, Mood.WALK, t, w.seed, 0, w.dir < 0);
		}
	}

	private void updateWalkers(float dt) {
		for (Walker w : walkers) {
			if (w.hop >= 0f) { w.hop += dt / 0.65f; if (w.hop >= 1f) w.hop = -1f; continue; }
			w.x += w.dir * w.speed * dt;
			if (w.x < CX0 + 18) { w.x = CX0 + 18; w.dir = 1; }
			if (w.x > CX1 - 18) { w.x = CX1 - 18; w.dir = -1; }
		}
	}

	private void drawFlash(GuiGraphics g, Font font) {
		long left = flashUntil - System.nanoTime();
		if (left <= 0) return;
		float a = clamp01(left / 300_000_000f);
		float w = Gfx.width(font, flashText, 0.78f, true) + 18;
		float x = CX0 + CW / 2f - w / 2f, y = 46 + (1f - a) * -4f;
		Gfx.card(g, x, y, w, 15, 7.5f, 0.7f, Gfx.alpha(Theme.accent, a), Gfx.alpha(Theme.card, a));
		Gfx.text(g, font, flashText, x + 9, y + 3.6f, 0.78f, true, Gfx.alpha(C_TEXT, a));
	}

	// ------------------------------------------------------------------ content

	private void drawContent(GuiGraphics g, Font font, float t, float dt) {
		float cx = (CX0 + CX1) / 2f;
		List<Item> items = visibleItems();
		if (items.isEmpty()) {
			float mid = (VIEW_Y0 + VIEW_Y1) / 2f;
			PenguinArt.draw(g, cx, mid + 32, 70, Mood.IDLE_WAVE, t, 0, 0, false);
			String s = query.isBlank() ? "Nothing here yet" : "No modules found";
			Gfx.text(g, font, s, cx - Gfx.width(font, s, 0.85f, true) / 2f, mid + 38, 0.85f, true, C_DIM);
			return;
		}

		g.enableScissor((int) CX0 + 2, (int) VIEW_Y0 - 3, (int) CX1 - 2, (int) VIEW_Y1 + 1);
		boolean mouseInView = popMod == null && in(mx, my, CX0, VIEW_Y0, CW, VIEW_Y1 - VIEW_Y0);
		for (int i = 0; i < items.size(); i++) {
			Item m = items.get(i);
			float x = cardX(i), y = cardY(i);
			if (y > VIEW_Y1 || y + CARD_H < VIEW_Y0) continue;

			boolean hov = mouseInView && in(mx, my, x, y, CARD_W, CARD_H);
			boolean enabled = m.kind() == Kind.TOGGLE && Modules.isOn(m.name());
			boolean chosen = m.kind() == Kind.THEME && Config.theme == i;
			float on = Modules.ANIM.getOrDefault(m.name(), enabled ? 1f : 0f);
			on += ((enabled || chosen ? 1f : 0f) - on) * Math.min(1f, dt * 14f);
			Modules.ANIM.put(m.name(), on);
			float hv = Modules.ANIM.getOrDefault("h:" + m.name(), 0f);
			hv += ((hov ? 1f : 0f) - hv) * Math.min(1f, dt * 16f);
			Modules.ANIM.put("h:" + m.name(), hv);

			int border = Gfx.mix(Gfx.mix(Theme.border, Theme.selBorder, hv), Theme.accent, on * 0.6f);
			Gfx.card(g, x, y, CARD_W, CARD_H, 8, 0.8f, border, Gfx.mix(Theme.card, Theme.hover, hv));
			g.fillGradient((int) (x + 2), (int) (y + 2), (int) (x + CARD_W - 2), (int) (y + 9), Gfx.alpha(0xFFFFFFFF, 0.025f + 0.03f * on), 0x00FFFFFF);

			Gfx.text(g, font, m.name(), x + 11, y + 8, 0.82f, true, C_TEXT);
			if (m.kind() == Kind.TOGGLE) {
				float nw = Gfx.width(font, m.name(), 0.82f, true);
				float ix = x + 11 + nw + 7;
				Gfx.circle(g, ix, y + 12.6f, 3.5f, 0xFF6C6C6C);
				Gfx.text(g, font, "i", ix - 0.9f, y + 9.8f, 0.55f, true, Theme.card);
				if (m.marked()) {
					var ps = g.pose();
					ps.pushMatrix(); ps.translate(ix + 9, y + 12.6f); ps.rotate(0.785f);
					Gfx.rrect(g, -2.1f, -2.1f, 4.2f, 4.2f, 0.7f, Theme.accent);
					ps.popMatrix();
				}
			}
			String sub = m.desc() != null ? m.desc() : "KeyBind: " + Modules.BINDS.getOrDefault(m.name(), "None");
			Gfx.text(g, font, sub, x + 11, y + 23, 0.62f, false, C_DIM);

			float rx = x + CARD_W - 10, cy = y + CARD_H / 2f;
			switch (m.kind()) {
				case TOGGLE -> {
					Gfx.rrect(g, rx - 26, cy - 6.5f, 26, 13, 6.5f, Gfx.mix(0xFF2E2E2E, Theme.accent, on));
					Gfx.circle(g, rx - 26 + 6.5f + 13f * on, cy, 4.6f, Gfx.mix(0xFF9A9A9A, Theme.panel, on));
				}
				case ACTION -> {
					boolean armedEject = m.name().equals("Eject") && System.nanoTime() < ejectArmUntil;
					String bt = armedEject ? "Sure?" : (m.name().equals("Eject") ? "Eject" : "Run");
					float bw = Math.max(34, Gfx.width(font, bt, 0.72f, true) + 14);
					Gfx.card(g, rx - bw, cy - 7, bw, 14, 5, 0.7f, armedEject || hov ? Theme.accent : Theme.border, armedEject ? Theme.sel : Theme.panel);
					Gfx.text(g, font, bt, rx - bw + (bw - Gfx.width(font, bt, 0.72f, true)) / 2f, cy - 4.4f, 0.72f, true, armedEject ? Theme.accent : C_TEXT);
				}
				case KEY -> {
					String bl = keyBinding ? "press a key..." : keyLabel(Config.menuKey, 0);
					float bw = Math.max(40, Gfx.width(font, bl, 0.7f, true) + 14);
					Gfx.card(g, rx - bw, cy - 7, bw, 14, 5, 0.7f, keyBinding ? Theme.accent : Theme.border, Theme.panel);
					Gfx.text(g, font, bl, rx - bw + (bw - Gfx.width(font, bl, 0.7f, true)) / 2f, cy - 4.2f, 0.7f, true, keyBinding ? Theme.accent : C_DIM);
				}
				case THEME -> {
					Theme.Pal p = Theme.ALL[i];
					Gfx.circle(g, rx - 24, cy, 4.4f, p.accent());
					Gfx.circle(g, rx - 12, cy, 4.4f, p.card());
					Gfx.circle(g, rx - 12, cy, 3.4f, Gfx.mix(p.card(), p.accent(), 0.0f));
					Gfx.circle(g, rx - 12, cy, 4.4f, p.border());
					Gfx.circle(g, rx - 12, cy, 3.4f, p.content());
					if (on > 0.05f) {
						Gfx.circle(g, rx - 0.5f, cy - 9.5f, 4.4f * on, p.accent());
						var ps = g.pose();
						ps.pushMatrix(); ps.translate(rx - 0.5f, cy - 9.4f);
						ps.rotate(0.785f);
						Gfx.rrect(g, -1.5f * on, 0.1f, 0.9f, 2.3f * on, 0.4f, p.panel());
						Gfx.rrect(g, -1.5f * on, 1.5f * on, 3.2f * on, 0.9f, 0.4f, p.panel());
						ps.popMatrix();
					}
				}
			}
		}
		g.disableScissor();

		float max = maxScroll();
		if (max > 0.5f) {
			float vh = VIEW_Y1 - VIEW_Y0;
			float th = Math.max(22f, vh * vh / (vh + max));
			float ty = VIEW_Y0 + (scroll / max) * (vh - th);
			Gfx.rrect(g, CX1 - 6, ty, 2.4f, th, 1.2f, Theme.selBorder);
		}
	}

	// ------------------------------------------------------------------ input

	private void activate(Item m, int index) {
		switch (m.kind()) {
			case TOGGLE -> {
				boolean now = !Modules.isOn(m.name());
				Modules.ENABLED.put(m.name(), now);
				click(now ? 1.25f : 0.85f);
			}
			case THEME -> { Theme.apply(index); click(1.2f); flash("Theme: " + m.name()); }
			case KEY -> { keyBinding = !keyBinding; click(1.1f); }
			case ACTION -> {
				switch (m.name()) {
					case "Eject" -> {
						long now = System.nanoTime();
						if (now < ejectArmUntil) { click(0.6f); PinguClient.eject(mc); }
						else { ejectArmUntil = now + 3_000_000_000L; click(0.9f); }
					}
					case "Save Config" -> { Config.save(); flash("Config saved"); click(1.3f); }
					case "Reset Config" -> { Config.reset(); flash("Config reset"); click(0.8f); }
					default -> { }
				}
			}
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent ev, boolean doubleClick) {
		float cx = ((float) ev.x() - ox) / f, cy = ((float) ev.y() - oy) / f;

		if (popMod != null) {
			if (ev.button() == 0 && popOpen && popupClick(cx, cy)) return true;
			closePopup();
			return true;
		}
		if (ev.button() == 1) {
			if (in(cx, cy, CX0, VIEW_Y0, CW, VIEW_Y1 - VIEW_Y0)) {
				List<Item> items = visibleItems();
				for (int i = 0; i < items.size(); i++) {
					float x = cardX(i), y = cardY(i);
					if (items.get(i).kind() == Kind.TOGGLE && in(cx, cy, x, y, CARD_W, CARD_H)) {
						popMod = items.get(i).name();
						popOpen = true;
						popAnim = 0f;
						popFromX = x + CARD_W / 2f;
						popFromY = y + CARD_H / 2f;
						binding = false;
						click(0.7f);
						return true;
					}
				}
			}
			return true;
		}
		if (ev.button() != 0) return true;

		if (!in(cx, cy, 0, 0, W, H)) { onClose(); return true; }

		float sw = 84, sx = CX1 - 10 - sw;
		boolean wasFocus = searchFocus;
		searchFocus = in(cx, cy, sx, 11, sw, 20);
		if (searchFocus) { if (!wasFocus) click(1.4f); return true; }

		if (in(cx, cy, 8, 8, 30, 34)) { logoHop = 0f; click(1.6f); return true; }

		for (Tab tb : Tab.values()) {
			if (in(cx, cy, 6, tabY(tb), 92, 13)) {
				if (tb != tab || !query.isBlank()) click(1.1f);
				tab = tb;
				query = "";
				scrollTarget = 0;
				keyBinding = false;
				return true;
			}
		}

		if (Modules.isOn("Penguin Parade")) {
			for (Walker w : walkers) {
				if (w.hop < 0f && Math.abs(cx - w.x) < 11 && cy > FOOT_Y + 1 && cy < CY1) { w.hop = 0f; click(1.5f + w.seed * 0.1f); return true; }
			}
		}

		if (in(cx, cy, CX0, VIEW_Y0, CW, VIEW_Y1 - VIEW_Y0)) {
			List<Item> items = visibleItems();
			for (int i = 0; i < items.size(); i++) {
				if (in(cx, cy, cardX(i), cardY(i), CARD_W, CARD_H)) {
					activate(items.get(i), i);
					return true;
				}
			}
		}
		return true;
	}

	// ------------------------------------------------------------------ right-click popup

	private void closePopup() { popOpen = false; binding = false; dragSlider = -1; }

	private boolean visualsPopup() { return popMod != null && Modules.tabOf(popMod) == Tab.VISUALS; }

	private String[] sliderNames() { return visualsPopup() ? new String[] { "Intensity" } : new String[] { "Range", "Delay" }; }

	private float[] sliderMax() { return visualsPopup() ? new float[] { 10f } : new float[] { 6f, 20f }; }

	private float popH() { return 64 + 22 * sliderNames().length; }

	private float popX() { return (CX0 + CX1) / 2f - PW / 2f; }

	private float popY() { return (VIEW_Y0 + VIEW_Y1) / 2f - popH() / 2f + 2f; }

	private static String keyLabel(int key, int scan) {
		if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F12) return "F" + (key - GLFW.GLFW_KEY_F1 + 1);
		switch (key) {
			case GLFW.GLFW_KEY_SPACE: return "SPACE";
			case GLFW.GLFW_KEY_ENTER: return "ENTER";
			case GLFW.GLFW_KEY_TAB: return "TAB";
			case GLFW.GLFW_KEY_LEFT_SHIFT: return "L-SHIFT";
			case GLFW.GLFW_KEY_RIGHT_SHIFT: return "R-SHIFT";
			case GLFW.GLFW_KEY_LEFT_CONTROL: return "L-CTRL";
			case GLFW.GLFW_KEY_RIGHT_CONTROL: return "R-CTRL";
			case GLFW.GLFW_KEY_LEFT_ALT: return "L-ALT";
			case GLFW.GLFW_KEY_RIGHT_ALT: return "R-ALT";
			case GLFW.GLFW_KEY_UP: return "UP";
			case GLFW.GLFW_KEY_DOWN: return "DOWN";
			case GLFW.GLFW_KEY_LEFT: return "LEFT";
			case GLFW.GLFW_KEY_RIGHT: return "RIGHT";
			case GLFW.GLFW_KEY_INSERT: return "INSERT";
			case GLFW.GLFW_KEY_HOME: return "HOME";
			default:
		}
		String n = GLFW.glfwGetKeyName(key, scan);
		return n != null ? n.toUpperCase() : "KEY " + key;
	}

	private static final float SL_X = 74, SL_W = 62;

	private float sliderDefault(int i) { return sliderMax()[i] * 0.5f; }

	private float sliderVal(int i) { return Modules.SLIDERS.getOrDefault(popMod + ":" + i, sliderDefault(i)); }

	private float sliderY(int i) { return 74 + i * 22; }

	private boolean popupClick(float cx, float cy) {
		float lx = cx - popX(), ly = cy - popY();
		if (!in(lx, ly, 0, 0, PW, popH())) return false;
		if (in(lx, ly, 8, 28, PW - 16, 18)) {
			boolean now = !Modules.isOn(popMod);
			Modules.ENABLED.put(popMod, now);
			click(now ? 1.25f : 0.85f);
			return true;
		}
		if (in(lx, ly, 8, 50, PW - 16, 18)) { binding = !binding; click(1.1f); return true; }
		for (int i = 0; i < sliderNames().length; i++) {
			if (in(lx, ly, SL_X - 4, sliderY(i) - 5, SL_W + 8, 16)) { dragSlider = i; setSlider(i, lx); return true; }
		}
		return true;
	}

	private void setSlider(int i, float lx) {
		float v = clamp01((lx - SL_X) / SL_W) * sliderMax()[i];
		Modules.SLIDERS.put(popMod + ":" + i, Math.round(v * 10f) / 10f);
	}

	private void drawPopup(GuiGraphics g, Font font, float dt) {
		if (popMod == null) return;
		popAnim += ((popOpen ? 1f : 0f) - popAnim) * Math.min(1f, dt * (popOpen ? 13f : 18f));
		if (!popOpen && popAnim < 0.02f) { popMod = null; return; }
		float a = clamp01(popAnim);
		float e = popOpen ? easeOutBack(a) : a * a;
		float ph = popH();

		Gfx.rrect(g, CX0, CY0, CW, CY1 - CY0, 10, Gfx.alpha(0xCC000000, a));

		float tx = popX() + PW / 2f, ty = popY() + ph / 2f;
		float cxm = popFromX + (tx - popFromX) * Math.min(1f, a * 1.15f);
		float cym = popFromY + (ty - popFromY) * Math.min(1f, a * 1.15f);
		float sc = Math.max(0.02f, e);

		float oldK = Gfx.k;
		Gfx.k = oldK * sc;
		var ps = g.pose();
		ps.pushMatrix();
		ps.translate(cxm, cym);
		ps.scale(sc, sc);
		ps.translate(-PW / 2f, -ph / 2f);

		Gfx.rrect(g, -2, -1, PW + 4, ph + 5, 14, 0x33000000);
		Gfx.card(g, 0, 0, PW, ph, 11, 1f, Theme.selBorder, Theme.panel);
		g.fillGradient(3, 3, (int) PW - 3, 14, 0x0CFFFFFF, 0x00FFFFFF);
		Gfx.text(g, font, popMod, 11, 9, 0.9f, true, C_TEXT);
		Gfx.text(g, font, "settings", PW - 11 - Gfx.width(font, "settings", 0.5f, false), 12, 0.5f, false, C_FAINT);
		Gfx.rrect(g, 8, 24, PW - 16, 0.6f, 0.3f, Theme.line);

		boolean on = Modules.isOn(popMod);
		float onA = Modules.ANIM.getOrDefault("p:" + popMod, on ? 1f : 0f);
		onA += ((on ? 1f : 0f) - onA) * Math.min(1f, dt * 14f);
		Modules.ANIM.put("p:" + popMod, onA);
		Gfx.text(g, font, "Enabled", 11, 33, 0.78f, false, C_TEXT);
		Gfx.rrect(g, PW - 11 - 24, 31, 24, 12, 6, Gfx.mix(0xFF2E2E2E, Theme.accent, onA));
		Gfx.circle(g, PW - 11 - 24 + 6 + 12 * onA, 37, 4.2f, Gfx.mix(0xFF9A9A9A, Theme.panel, onA));

		Gfx.text(g, font, "Keybind", 11, 55, 0.78f, false, C_TEXT);
		String bl = binding ? "press a key..." : Modules.BINDS.getOrDefault(popMod, "None");
		float bw = Math.max(46, Gfx.width(font, bl, 0.7f, true) + 14);
		Gfx.card(g, PW - 11 - bw, 52, bw, 14, 5, 0.7f, binding ? Theme.accent : Theme.border, Theme.card);
		Gfx.text(g, font, bl, PW - 11 - bw + (bw - Gfx.width(font, bl, 0.7f, true)) / 2f, 55, 0.7f, true, binding ? C_TEXT : C_DIM);

		String[] names = sliderNames();
		float[] maxes = sliderMax();
		for (int i = 0; i < names.length; i++) {
			float sy = sliderY(i);
			float v = sliderVal(i) / maxes[i];
			Gfx.text(g, font, names[i], 11, sy - 3.5f, 0.78f, false, C_TEXT);
			Gfx.rrect(g, SL_X, sy - 1.5f, SL_W, 3, 1.5f, Theme.border);
			Gfx.rrect(g, SL_X, sy - 1.5f, Math.max(3, SL_W * v), 3, 1.5f, Theme.accent);
			Gfx.circle(g, SL_X + SL_W * v, sy, dragSlider == i ? 5f : 4f, Theme.accent);
			Gfx.text(g, font, String.valueOf(Math.round(sliderVal(i) * 10f) / 10f), SL_X + SL_W + 9, sy - 3.5f, 0.66f, true, C_DIM);
		}
		ps.popMatrix();
		Gfx.k = oldK;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent ev, double dx, double dy) {
		if (popMod != null && dragSlider >= 0) {
			float cx = ((float) ev.x() - ox) / f;
			setSlider(dragSlider, cx - popX());
			return true;
		}
		return super.mouseDragged(ev, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent ev) {
		dragSlider = -1;
		return super.mouseReleased(ev);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		scrollTarget = Math.max(0, Math.min(maxScroll(), scrollTarget - (float) scrollY * 30f));
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent ev) {
		if (searchFocus && query.length() < 24 && ev.isAllowedChatCharacter()) {
			query += ev.codepointAsString();
			scrollTarget = 0;
			return true;
		}
		return super.charTyped(ev);
	}

	@Override
	public boolean keyPressed(KeyEvent ev) {
		int key = ev.key();
		if (keyBinding) {
			if (key != GLFW.GLFW_KEY_ESCAPE) { Config.menuKey = key; flash("Menu key: " + keyLabel(key, ev.scancode())); click(1.3f); }
			keyBinding = false;
			armed = false;
			return true;
		}
		if (popMod != null) {
			if (binding) {
				if (key == GLFW.GLFW_KEY_ESCAPE) { binding = false; return true; }
				if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) Modules.BINDS.remove(popMod);
				else Modules.BINDS.put(popMod, keyLabel(key, ev.scancode()));
				binding = false;
				click(1.3f);
				return true;
			}
			if (key == GLFW.GLFW_KEY_ESCAPE) { closePopup(); return true; }
			if (key == Config.menuKey && armed) { onClose(); return true; }
			return true;
		}
		if (searchFocus) {
			if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { searchFocus = false; return true; }
			if (key == GLFW.GLFW_KEY_BACKSPACE) {
				if (!query.isEmpty()) query = query.substring(0, query.length() - 1);
				scrollTarget = 0;
				return true;
			}
			if (key == GLFW.GLFW_KEY_V && (ev.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
				String c = mc.keyboardHandler.getClipboard();
				if (c != null) {
					c = c.replaceAll("[\\r\\n]", "");
					query = (query + c).substring(0, Math.min(24, query.length() + c.length()));
				}
				return true;
			}
			return true;
		}
		if (key == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
		if (key == Config.menuKey && armed) { onClose(); return true; }
		if (key == GLFW.GLFW_KEY_K && (ev.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) { searchFocus = true; return true; }
		if (key == Config.menuKey) return true;
		return super.keyPressed(ev);
	}

	@Override
	public boolean keyReleased(KeyEvent ev) {
		if (ev.key() == Config.menuKey) armed = true;
		return super.keyReleased(ev);
	}
}
