# Pingu Client

A black and white penguin themed click GUI for Minecraft **1.21.11** (Fabric), with Christmas visuals.
Press **Right Shift** in a world, on a server, or over any menu.

Needs: Fabric Loader + **Fabric API**, Java 21.

## Features
- Animated penguins (waddle, hop, blink, Santa hats), smooth rounded UI drawn at real pixel resolution
- Layered parallax snowfall in the menu
- Themes (Classic, Frost, Candy Cane, Evergreen, Gold, Aurora), settings, save/reset config
- Christmas visuals: aurora sky, winter fog, realistic falling snow, snow / candy / star / holly trails,
  holiday lights, snow overlay, sleigh bells
- Right-click a toggle for its settings popup
- Settings > Eject turns everything off until the game is restarted (the mod stays in the mod list)

The Combat tab only lists module names as toggles. They are UI only and do nothing.

## Build
```
./gradlew build        # jar in build/libs/
./gradlew runClient    # dev client
```
Dev screenshot mode: `-Dpinguclient.shot=/path/out.png [-Dpinguclient.tab=N] [-Dpinguclient.world=true]`.

## License
Public domain (Unlicense, see `LICENSE`). Copy it, change it, rename it, sell it, call it yours: no
permission or credit needed. The bundled Poppins fonts keep their own SIL OFL 1.1 license (`OFL.txt`).

## Missing art
The three penguin sprites (`src/main/resources/assets/pinguclient/textures/gui/penguin_s.png`, `penguin_m.png`,
`penguin_l.png`, 75x80, 151x160, 301x320, transparent PNG, front-facing penguin with a blank face) are not in
this repository because they were made from a stock image. Drop in your own art with those names, or
generate them from your own picture with `scripts/gen_penguin.py <image> <out dir>` (needs numpy, scipy, pillow).
`eye.png` is drawn over the face at the positions in `PenguinArt.java`.
