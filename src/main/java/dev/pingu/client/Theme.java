package dev.pingu.client;

/** Colour palettes for the menu. */
final class Theme {
	record Pal(String name, int accent, int panel, int panelBorder, int content, int card, int hover, int border, int line, int footer) {}

	static final Pal[] ALL = {
		new Pal("Classic",     0xFFF2F2F2, 0xFF0A0A0A, 0xFF303030, 0xFF111111, 0xFF151515, 0xFF1E1E1E, 0xFF272727, 0xFF262626, 0xFF191919),
		new Pal("Frost",       0xFF8FD6FF, 0xFF080D12, 0xFF2A3C4D, 0xFF0E141B, 0xFF121A23, 0xFF1A2531, 0xFF233140, 0xFF213140, 0xFF131D27),
		new Pal("Candy Cane",  0xFFFF5560, 0xFF0F0809, 0xFF4A272C, 0xFF160D0F, 0xFF1C1114, 0xFF261619, 0xFF3A2024, 0xFF3A2024, 0xFF211215),
		new Pal("Evergreen",   0xFF63DC8E, 0xFF070D09, 0xFF2A4533, 0xFF0D140F, 0xFF111A14, 0xFF18251C, 0xFF22372A, 0xFF22372A, 0xFF121D16),
		new Pal("Gold",        0xFFFFC95A, 0xFF0E0B06, 0xFF4A3C20, 0xFF15110A, 0xFF1B160D, 0xFF262012, 0xFF3A301A, 0xFF3A301A, 0xFF1E180E),
		new Pal("Aurora",      0xFFB590FF, 0xFF0A0812, 0xFF3A3060, 0xFF100D1A, 0xFF151120, 0xFF1E182C, 0xFF2E2548, 0xFF2E2548, 0xFF18132A),
	};

	static int accent, panel, panelBorder, content, card, hover, border, line, footer, sel, selBorder;

	static { apply(0); }

	static void apply(int i) {
		i = Math.floorMod(i, ALL.length);
		Pal p = ALL[i];
		Config.theme = i;
		accent = p.accent(); panel = p.panel(); panelBorder = p.panelBorder(); content = p.content();
		card = p.card(); hover = p.hover(); border = p.border(); line = p.line(); footer = p.footer();
		sel = Gfx.mix(p.card(), p.accent(), 0.10f);
		selBorder = Gfx.mix(p.border(), p.accent(), 0.45f);
	}
}
