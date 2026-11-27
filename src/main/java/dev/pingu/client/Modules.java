package dev.pingu.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Static UI data: tabs and their entries. Combat entries are UI only (nothing happens when toggled). */
final class Modules {
	enum Kind { TOGGLE, ACTION, THEME, KEY }

	record Item(String name, Kind kind, boolean marked, String desc) {}

	enum Tab {
		COMBAT("Combat", false), MOVEMENT("Movement", false), VISUALS("Visuals", false),
		SETTINGS("Settings", true), CONFIGS("Configs", true), THEME("Theme", true);

		final String label;
		final boolean general;

		Tab(String label, boolean general) {
			this.label = label;
			this.general = general;
		}
	}

	private static Item m(String n) { return new Item(n, Kind.TOGGLE, false, null); }
	private static Item x(String n) { return new Item(n, Kind.TOGGLE, true, null); }
	private static Item v(String n, String d) { return new Item(n, Kind.TOGGLE, false, d); }
	private static Item a(String n, String d) { return new Item(n, Kind.ACTION, false, d); }

	static final Map<Tab, List<Item>> LISTS = new HashMap<>();

	static {
		LISTS.put(Tab.COMBAT, List.of(
			m("Aim Assist"), m("Anchor Macro"), x("Auto Aggro Pearl"), x("AutoCart"),
			m("AutoClicker"), x("Auto Hit Crystal"), m("Auto Hotbar"), m("Auto Inventory Totem"),
			m("Auto Jump Reset"), m("Auto Shield Disabler"), x("Auto Totem"), x("AutoTrap"),
			m("Auto XP"), x("Criticals"), m("Auto Crystal"), x("Crystal Optimizer"),
			m("Hit Boxes"), m("Hit Select"), m("Hit Swap"), m("Key Pearl"),
			m("Auto Mace"), m("Obsidian Optimizer"), m("Perfect Wind Charge"), m("Reach"),
			m("Safe Anchor"), m("Silent Aim"), m("Trident Assist"), m("Trigger Bot"), m("W Tap")));
		LISTS.put(Tab.VISUALS, List.of(
			v("Christmas Sky", "Aurora night sky with stars"),
			v("Winter Fog", "Icy blue-white fog"),
			v("Falling Snow", "Snow drifts down around you"),
			v("Snow Trail", "Snowflakes follow your steps"),
			v("Candy Trail", "Red and white candy sparkles"),
			v("Star Trail", "Golden stars behind you"),
			v("Holly Trail", "Holly leaves and berries"),
			v("Holiday Lights", "Twinkling garland on screen"),
			v("Snow Overlay", "Snow falls over your screen"),
			v("Sleigh Bells", "Jingle bells as you move")));
		LISTS.put(Tab.SETTINGS, List.of(
			v("Menu Snow", "Falling snow inside the menu"),
			v("Santa Hats", "Penguins wear Santa hats"),
			v("Penguin Parade", "Penguins walk along the bottom"),
			v("Allow Multiplayer", "Combat on servers that allow cheats"),
			new Item("Menu Key", Kind.KEY, false, "Click, then press a key"),
			a("Eject", "Turn off Pingu Client until restart")));
		LISTS.put(Tab.CONFIGS, List.of(
			a("Save Config", "Write your settings to disk"),
			a("Reset Config", "Back to the defaults")));
		LISTS.put(Tab.THEME, List.of(
			new Item("Classic", Kind.THEME, false, "Black and white"),
			new Item("Frost", Kind.THEME, false, "Ice blue"),
			new Item("Candy Cane", Kind.THEME, false, "Festive red"),
			new Item("Evergreen", Kind.THEME, false, "Pine green"),
			new Item("Gold", Kind.THEME, false, "Warm gold"),
			new Item("Aurora", Kind.THEME, false, "Northern lights")));
	}

	private static final Set<String> DEFAULT_ON = Set.of("Menu Snow", "Santa Hats", "Penguin Parade");

	/** Toggle state, kept for the session and saved in the config. */
	static final Map<String, Boolean> ENABLED = new HashMap<>();
	static final Map<String, Float> ANIM = new HashMap<>();
	/** Key bind labels and slider values. */
	static final Map<String, String> BINDS = new HashMap<>();
	static final Map<String, Float> SLIDERS = new HashMap<>();

	record Slider(String name, float max, float def) {}

	private static final Map<String, Slider[]> SLIDER_DEFS = Map.of(
		"Aim Assist", new Slider[] { new Slider("Range", 6f, 4f), new Slider("Smooth", 20f, 8f) },
		"AutoClicker", new Slider[] { new Slider("CPS", 20f, 10f) },
		"Auto Totem", new Slider[] { new Slider("Delay", 10f, 1f) },
		"Hit Boxes", new Slider[] { new Slider("Size", 1f, 0.3f) });

	static Slider[] sliders(String module) {
		if (tabOf(module) == Tab.VISUALS) return new Slider[] { new Slider("Intensity", 10f, 5f) };
		Slider[] d = SLIDER_DEFS.get(module);
		return d != null ? d : new Slider[] { new Slider("Range", 6f, 3f), new Slider("Delay", 20f, 10f) };
	}

	static float slider(String module, int i) {
		return SLIDERS.getOrDefault(module + ":" + i, sliders(module)[i].def());
	}

	static boolean isOn(String name) { return ENABLED.getOrDefault(name, DEFAULT_ON.contains(name)); }

	static Tab tabOf(String itemName) {
		for (Tab t : Tab.values()) {
			List<Item> l = LISTS.get(t);
			if (l != null) for (Item i : l) if (i.name().equals(itemName)) return t;
		}
		return Tab.COMBAT;
	}

	private Modules() {}
}
