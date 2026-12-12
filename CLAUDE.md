# Vento e Vele — project notes for Claude Code

## How to work with me
- **Always reply to me (Enrico) in Italian.** All text inside the game stays in **English**.
- Keep changes small and focused; after every change run the smoke test (see below).
- I test on an Android phone: haptics (Vibration API) matter, iOS ignores them. Every vibration goes through `buzz()`,
  scaled by the player's **Vibration** slider on the first screen (`#wg-haptics`, 0..1, `TEXT.worldGen.vibration`;
  `haptics`, kept in `localStorage` as `vv.haptics`; first visit `HAPTICS_DEFAULT` = 0, i.e. no vibration until it's
  raised). The API has no strength, so it scales each pulse's length (× 1.6·haptics; under 4 ms dropped).
- Commit after every working change with a short message in English.
- **Push after every commit** to GitHub (`origin` = https://github.com/EnricoLabarile/Sail---Prototype, branch `master`;
  public repo). Enrico reads and edits files there from the browser: if he says he changed something on GitHub, `git pull`
  first. The game is also served by GitHub Pages at https://enricolabarile.github.io/Sail---Prototype/ (from `master`,
  root; `.nojekyll` keeps it served as is), updated by each push. **Don't republish the claude.ai artifact** (it costs Enrico tokens): just commit and push; GitHub Pages is the way he plays it, unless he asks for the artifact.
- **Android APK** (Enrico, Dec 2026): every push to `master` also builds an APK (`.github/workflows/android.yml`) and puts it
  on the pre-release `android-latest` (https://github.com/EnricoLabarile/Sail---Prototype/releases/tag/android-latest,
  `vento_e_vele_proto.apk`, app id `com.enricolabarile.ventoevele.prototype`, so it sits next to the Godot game). The app
  (`android/`, plain Gradle + Java, no dependencies) is one full-screen, portrait, immersive WebView showing a copy of
  `index.html` in its assets (`android/copy_game.py` adds `android/inject.js` after `<head>`: `navigator.vibrate` goes
  through the app's `VVAndroid.vibrate` bridge, and `requestFullscreen` is hidden so no full-screen button shows).
  Debug-signed, the key kept in the Actions cache (lost after 7 days unused → uninstall once).
- **Tuning and Texts sit at the very top of `index.html`**, in their own `<script>` in `<head>` (right after
  `<title>`): first the Tuning block, then `CHANGES` / `BUILD`, then the Texts (and `fmt`). Their top-level `const`s are
  shared with the game script further down (which starts with `applyTexts`). **Keep them there**: new knobs and texts
  go into that first script, the code that uses them after; never let the Tuning block drift down the file again.
  That first script must only hold plain values (it runs before the page's body exists: no DOM, no game functions).
- **Build stamp**: `BUILD` (between the Tuning block and the Texts) is the time of the last commit, Italian time, shown at the
  top of the first screen ("Build 2026-10-05 14:05", `TEXT.worldGen.build`), so Enrico can tell the phone runs the
  latest version. The pre-commit hook `tools/hooks/pre-commit` stamps it on every commit touching `index.html`;
  **enable it once in each fresh clone/session: `git config core.hooksPath tools/hooks`**.
  Under it, **`CHANGES`** (next to `BUILD`): what's new, **a group per build** (`{build, items}`, newest first), shown
  in a dashed box as numbered lists: "New in this build" (`TEXT.worldGen.changes`, the first group), then up to
  three earlier builds, each headed "Earlier: build …" (`TEXT.worldGen.earlier`, a little paler). All lines look
  alike (no bold). **Update it with every commit**: a new build starts a new first group, and the old first group
  gets the `BUILD` time it had; one plain line per change Enrico should look for; drop groups past the fourth.
- **Keep the Texts section up to date.** Every word the player reads lives in `TEXT`, the `// ---------- Texts ----------`
  section at the very top of the script (intro, villages and their dishes/gifts/lines, fish, toasts, popups, tutorial,
  market, logbook, ruins, endings, sinking, HUD). Enrico authors them by hand. New player-facing text goes there, never
  as a literal in the code; parts the game fills in are `{placeholders}` filled with `fmt(text, {…})`. Texts written in
  the HTML (intro card, buttons, labels) are filled from `TEXT` at start (`applyTexts`). Dish and gift icons are keyed
  by a fixed `icon` id in `VILLAGES`, so renaming a dish keeps its icon.
- **Keep the Tuning block up to date.** All the main gameplay knobs live in one place, the `// ---------- Tuning ----------`
  section at the top of the script (boat, hull and dangers, fishing and market, world, ruins' powers, tutorial, look),
  one line of comment each. Enrico edits them by hand. When a feature adds or changes a main knob, declare it there (not
  deep in the code), keep its comment current, and mark with (world) the ones that change world generation.

## What the game is
A top-down sailing game in a single HTML file (`index.html`, no dependencies, canvas 2D + Web Audio).
You run a little restaurant at home: every day brings an order for dinner (fish, and from day 2 village dishes too),
which you must bring home by 19:00; the guests' mood goes up or down with how it went. No ending: the days go on.

- **Bottom gap** (Enrico): every control placed from the bottom edge sits `BOTTOM_PAD` (24 px, Tuning) higher, plus the safe area (CSS `--sb`, set from the knob as `--pad-b` at start), so a thumb near the edge doesn't swipe up the phone's navigation bar.
- **Screen:** made for a phone held upright. On a wide screen (`min-aspect-ratio: 4/5`: a computer, a tablet on its side)
  the game plays in a phone-shaped frame in the middle (`#wrap`, at most 880 px tall, ~0.47 wide), dark around it, so the
  view of the world, the grain and the controls match the phone. `--fw` / `--fh` are the frame size in CSS; in the code
  use `viewW()` / `viewH()` (never `window.innerWidth/innerHeight`) for anything that depends on the view size.
- **Look:** 1-bit. Everything is drawn in greys into a low-res buffer, then ordered-dithered (Bayer 4×4) to two colours
  (`PAPER32` / `INK32`, shifted by the day/night palette). UI colours are `#ebe7dc` / `#1b1a17` tinted halfway toward the
  **Performance:** the dither (and the night darkness) runs on the GPU: a WebGL fragment shader (`glSetup`, `ditherPass`)
  uploads the grey buffer as a texture each frame and draws straight to the screen canvas; the JS pixel loop is only
  a fallback when WebGL is missing (it cost ~10 ms a frame and a 1.2 MB allocation, the cause of the hiccups). The
  WebGL context is rebuilt if the browser drops it. With WebGL the screen canvas is one pixel per game pixel (GW×GH) and CSS
  (`image-rendering: pixelated`) blows it up, so the shader runs once per game pixel (9× less work on a 3× phone screen).
  The fps counter in the logbook says `gl` or `js` (which dither runs), the JS ms per frame and, in brackets, how much of
  it goes on copying the frame to the GPU (`upMs`, `workMs`): Firefox on Android ran at 24 fps with only
  5.6 ms of JS (up 0.4): the time went on the 2D canvas drawn on the graphics card, so the tiny scene buffer is now a
  memory canvas (`SCENE_ON_CPU` in Tuning, `willReadFrequently`); `?scene=gpu` / `?scene=cpu` in the address compares the two. Result on Enrico's phone: Firefox 24 -> 48–60 fps
  (Firefox on Android seems to cap at 60), Opera 120. No gradient is made per frame: the soft round shadows (swell, fish banks) are a
  cached sprite stamped scaled (`softDot`, `stampDot`), lighthouse beams and whirlpools keep their gradients (`.grads`).
  Island land is baked in tiles (`ISL_TILE` = 256 px, `islandTile`; `CACHE_MAX` = 160 tiles kept, least recently seen
  dropped): a tile is baked when it comes into view, or up to 160 px ahead of it at one a frame; while baking, only the
  bushes, tufts, specks, stones, pines, scrub patches and clearings on that tile are drawn (`bakeR`, `inBake`). The
  shallows round each island (the two pale rings and the island's shadow) are baked the same way in their own tiles
  (`islandBox(isl, true)`, `drawIslandWaterStatic`); only the crawling surf line is drawn live, cut into dashes by hand
  and only where it's in sight (`surfDashes`, flat ends: a canvas `setLineDash` ran round the whole of a big island
  every frame). Rocks are painted once each into a little sprite (`rockSprite`, `drawRocks`); their surf rings stay live, one stroke for all. The fog of war is stretched into `fogBig`
  only when the view crosses into another fog cell or a cell is explored (`fogVer`); otherwise it's one plain stamp.
  The sea's flecks and wavelets are stroked in batches, one path per shade (`seaPaths`), not one stroke each. Near the
  world's seam the trembling compass needle is redrawn every other frame. (Measured in headless Chromium: the scene
  without the dither went from ~4.8 / 5.4 / 6.9 ms (open sea / cluster / village at night) to ~2.8 / 3.2 / 4.0 ms; the
  slowest tile bake from ~23 to ~13 ms.) The island layers are drawn on the
  wrapped copies of the world out to `320 + MAX_RMAX` past the edge, so a big island never pops at the seam.
  **Combined static tiles on the drawn map** (`COMBINE_STATIC` in Tuning, `comboTile`, `drawComboTiles`, `clearCombo`):
  the drawn shallows, the islands' shallows, the islands' land and the drawn land are baked together, in that order,
  into one set of world tiles (`ISL_TILE`, LRU `COMBO_MAX` 90; `rebakeHome` clears them), so the frame draws one
  `drawImage` a tile instead of four full-screen passes (~0.85 ms each in headless Chromium); the islands' crawling
  surf (`drawIslandSurf`, never over the drawn land: `drawnDist` < 1 skipped) and the mooring lines go live on top.
  `drawDrawnStatic` writes its pixels through a scratch canvas (`drawnScratch`), since `putImageData` would wipe what's
  under it. `drawDeep` is skipped while there are no big waves (`ROLLER_RATE` and `SURF_WAVE_CHANCE` 0, as on the
  drawn map). `viewW()` / `viewH()` are cached (`measureView` in `resize` and a ResizeObserver): reading `clientWidth`
  every frame after the HUD's style writes forced a layout each time. Measured (headless, home, 393×851 at 2.75×):
  the scene from ~7.8 to ~4.7 ms a frame. To time the scene by section, flush the canvas with `getImageData(0,0,1,1)`
  around each call in `draw()` (see the profiling tip below).
  Every picture drawn into the scene (baked islands, cloud sprites, fog, soft dots) is a memory canvas too (`sceneCtx`):
  a graphics-card canvas drawn into a memory one is read back from the card, which gave 26 ms stalls one frame in 20.
  The frame goes to the GPU with `texSubImage2D` (same texture, written in place). The night light mask is built per
  light (each touches only the cells round it; beams test their cone cheaply), it cost up to 9 ms by a village.
  The UI palette (`uiPalette`) changes at most twice a second (each change restyles the page). Clouds keep their shape: there are only `CLOUD_MODELS` shapes, each
  painted once into a sprite (plus a darker rain version and its shadow) and shared by all the clouds. Profiling tip: a 2D canvas draws lazily, so time a section only after forcing it
  (`getImageData(0,0,1,1)`), or its cost shows up in the upload. Aim: 60 fps on the phone. The wheel and compass are only redrawn
  (and re-dithered) when something on them changes (`wheelKey`, `cmpKey`, `sailKey`; a shut compass lid is a still
  picture; a window resize clears the wheel's canvas, so it also clears `wheelKey` to force a redraw); hidden HUD elements are not updated every frame; the hull meter is written only when it changes.
  day/night palette (`UI_TINT` = 0.5, `uiPalette`): the dithered widgets and the HTML panels (`--paper` / `--ink`) follow the light.
- **World:** `WORLD_SIZE` = 5040 px square torus (wraps on all sides; was 7200, area halved). Distances in Tuning scale with it (× `WORLD_K`) and counts with its area (× `WK2`), so the sea keeps the same density: change one number to resize the world. Home at the centre. Use `wdx/wdy/wdist/wrapX/wrapY` for any distance.
  Regions: `archipelago(x,y)` (new each game, tiles the torus) is a field of six crossing waves (`SEA_WAVES`, `seaField`)
  cut sharply at a level (`SEA_CUT`, found by sampling) so `CLUSTER_SHARE` (0.32) of the sea is **clusters** (~1 there)
  and the rest **open water** (~0): the density changes abruptly. Clusters are packed with small and middling islands
  (radius ×0.35–0.85, tight channels); open water gets only `OPEN_ISLANDS` (6) little ones (×0.22–0.38), and the most
  whirlpools and big waves (up to ~2× as often): room to run free and surf. Villages may land in either. Up to
  `ISLAND_COUNT` (~58) wild islands, the clusters filling up first. It multiplies the older rule that the sea gets
  wilder with distance from home (`danger`).
  **Spiral** (`SPIRAL` in Tuning and in the world generator, world, 0 = off; by default **random each new world**
  between `SPIRAL_MIN` 0.5 and `SPIRAL_MAX` 1, shown in its field; a value set in the generator stays): the field is mixed
  with `spiralField`, `SPIRAL_ARMS` (3) logarithmic arms winding out from home (`SPIRAL_TWIST` 2.4) plus a denser
  heart round it, each fading with distance and summed over home's neighbouring copies on the wrapped map, so the
  arms meet seamlessly at the edges; both fields are scaled to the same spread (`WAVE_SD`, `SPIRAL_SD`) and mixed
  (1 − SPIRAL)·waves + SPIRAL·spiral, so at ~0.6–0.85 the clusters string along the arms like a galaxy and the old
  waves still make them lumpy; `CLUSTER_SHARE` still holds (the cut is sampled from the mixed field).
  **Island size**: `ISLAND_SCALE` (world, 2.5) scales every wild island (atolls too: ring ×scale, islets ×√scale);
  `ISLAND_COUNT` (wild islands only) falls with its square.
  **Island shapes** (`shapeProfile`, `makeIsland(x,y,R,kind)`; still one radius per angle round a centre): round-ish
  blobs, plus shares set in Tuning (world): `ISLAND_L` (two long arms meeting at a corner), `ISLAND_C` (a horseshoe round
  a deep bay), `ISLAND_BIG` (about 1.7× the size), `ISLAND_ATOLL` (`tryAtoll`: a ring of low sandy islets lying along
  it round a lagoon, 2–3 gaps left open to sail in; no rocks round them; an atoll counts as one island). The shaped
  ones are placed first (they need room), then the blobs fill in.
  **L, C and atolls are off for now** (their shares are 0 in Tuning; the code stays): only blobs and big islands.
  **Foliage** is scattered at any angle (`vegPoint`, `sandAt`; the spurge in `scatterMacchia` by uniform tries over the
  island's box), never along the ISL_N spokes, which on big islands showed as lines; the spurge thins out in irregular
  open patches (a smooth noise of four crossing waves, new per island).
- **The drawn map** (`MAP_DRAWN` in Tuning, world, a field in the generator's World; 1 = on, the default): the land is
  the sea map Enrico drew on the Supernote template (`tools/map-template/`: `make_template.py` makes the page (`--no-marks`: the same page without the legend of marks, `supernote_sea_map_9x9_no_marks.png`; the grid in the same place),
  `import_map.py drawing.jpg --write [--frame=x0,y0,x1,y1]` reads it back: the ink lines and the grey shading inside
  the frame (an opening wipes the template's thin grid), the open sea = the biggest stretch of paper left, everything
  else is land; home's own islet and small marks (letters, the house) dropped; filled dots (also drawn as rings) are
  printed with their squares, for `DRAWN_PLACES`; when the shading hides the frame's lines, `--frame` gives it
  (Supernote screenshot 1080 wide: `--frame=85.5,688,1039.5,1642`); it writes `DRAWN_LAND` between the
  `// DRAWN_LAND >>>` markers in index.html: rings of world points, filled evenodd). Sea left open up to the frame is
  carried on to the world's edge (ring points within 2 px of the crop snap to 0 / `WORLD`), so a **gap in the land
  border** is a passage through the wrapped edge: the third drawing (now) has one at H9 lining up with one at H1
  (clearance ≥ ~53 px all the way, x ≈ 4195). Small marks are dropped only if they hold no shading (a small shaded
  island stays). The third drawing (screenshot 1080×1107: `--frame=84.2,77.2,1040.8,1033.8`) is the second plus the
  gap, islands in H1–H2, F7, F7–G8, two small ones in H7–H8, a triangle in G5 (taken as an island, not a temple: it's
  shaded) and a tiny one in G3; the same four dots. **The second drawing**: land
  all round the edge (a tongue down into E1–E2, a peninsula up into E7–E9, a bulge in A4–B6), islands shaded grey: a
  long one bending from C3/D2 down to D5 with an arm west to C5, one in B3–C3, F2–F3, H2, a small one in G3, a C-shape in
  H3–H4 with a little one inside it, the big C-shape in F4–H6, small ones in D6, E6, C7, four close together in
  B7–C8, one in G8. (The first drawing, a ring of land with two islands, is gone.) Section "Drawn map": painted into a grid of `DRAWN_CELL` (4 px), the village and
  temple islands added to it and their harbours dug out (`finishDrawnLand`, a 160 px wide channel from the bay past
  the pier head), then a signed distance to the coast per cell (`drawnSD`, exact EDT `edt2` + a light blur; ~0.25–0.35 s
  at load) read through `drawnDist(x,y)` (+ at sea, − on land, bilinear) and `drawnNormal`: `onLand` checks it first,
  the boat is pushed back out along its slope (collision block), cicadas sing by its coasts. Villages and the temple
  go where `DRAWN_PLACES` (Tuning) says, `{W, E, S, N}` in world px, each slid toward home until its harbour is open
  water (`drawnPlace`: of 32 ways round the dot, the one needing the shortest slide to open water, nearer home's way on
  a tie; it returns the pier's way too, `v.pierDir` / `pierDir`, which `makeVillageIsland` / `makeRuinIsland` use
  instead of facing home): the four unnamed dots of the second drawing, each given the village of its side of home
  (my pick): Nordania E3, Estolia H4, Sudia G8, Westa C5 (Nordania is back on the drawn map: the `EOLUS_ON` filter
  only applies off it); key `temple` for the Temple of Eolus: a place not listed isn't in the world (`VILLAGES`
  filtered by `drawnKey`, the temple left out of `RUINS`, so no fair wind for now). **Only what's drawn**:
  with `MAP_DRAWN` on, the map features of the template's legend default to none (each a knob, so still switchable
  from the first screen): `WHIRL_COUNT`, `BANK_COUNT`, `HOME_BANKS` (but see the banks per square below), `BOTTLE_COUNT` (so no wreck), `OPEN_ROCK_TRIES`,
  `STORM_SHARE`, `WEST_STORM_CLOUDS`, `WEST_WHIRLS` all 0 (whirlpools and the boiling sea only where drawn, see the fourth drawing); no random wild islands (`genIslands` places 0).
  Also off for now, until Enrico decides where they appear: rain clouds (`RAIN_CLOUD_EVERY` 0), traders
  (`TRADERS_HOME`, `TRADERS_VILLAGES` 0) and big waves (`ROLLER_RATE` 0, `SURF_WAVE_CHANCE` 0). Sharks and sea imps
  are on again (`SHARK_ON`, `ZORA_ON` 1) but only east and west of home (`CREATURE_SIDES` ['est', 'ovest'] in Tuning,
  world: a new one turns up only while she is in one of those `sectorAt` sides; [] = anywhere). Still there: gulls and plain clouds (only a look; gulls stay for good). Drawn like an island (`drawnIsl`, baked in `ISL_TILE` tiles over the whole
  world, `drawDrawnStatic`): water tiles pixel by pixel from the distance (two pale rings of shallows, the shadow
  down-right, a static dashed surf line), land tiles (coast in ink, sand with specks, the scrub's inked edge, scrub with
  darker thickets and pale clearings from a smooth noise, `drawnNoise`) then spurge, trees and tufts made per tile-sized
  cell from a seed (`drawnDecor`); all-sea tiles are skipped. The drawn land is drawn after the islands' land and leaves
  a hole inside the village and temple islands' scrub and round the lighthouse (`drawnHole`), so their towns show and
  their edges join the land. The boiling South stops at the map's south edge on the drawn map. `archipelago` is 0
  everywhere on the drawn map (no clusters by chance, no spiral in the preview; the wind is open sea's everywhere).
  **The fourth drawing (now; picture 1080×1448, `--frame=84.2,239.5,1040.8,1196.1`)**: new coasts, the same four dots
  (E3, H4, C5, G8, so `DRAWN_PLACES` barely moved), the gaps at H1 and H9, home's islet in E5 (dropped as always), and
  **new marks**, wiped from the picture before the import by `tools/map-template/map4_prep.py` (they aren't land) and
  placed from Tuning: **driftwood jams** (the hatched bars of the legend, "destructible obstacle": Enrico imagines
  debris, driftwood; **off for now**, `DEBRIS_ON` false: the channels are open; `DRAWN_DEBRIS`, seven, H1, C3, B5, D5, E5, F4, H2, each a line from shore to shore across a channel):
  section "driftwood jams" by the wreck's (`makeDebris` at start and on a new voyage, `debris`): solid through a row of
  hidden rocks (`DEBRIS_W` 80 thick), drawn live in the rocks' layer (`drawDebris`: logs mostly along it, a few planks
  across, shadows, grain, sawn ends, foam caught along both sides); a toast the first time she comes near
  (`TEXT.toasts.debris`); a slingshot stone landing on it (`stoneAtDebris`, once a shot) takes one of `DEBRIS_HP` (3)
  (`TEXT.popups.debrisHit`, it shakes), the last one breaks it: the rocks go, the wood drifts apart and fades over 2.5 s,
  `TEXT.popups.debrisGone`. **Whirlpools** (two spirals, D2 and B3): `DRAWN_WHIRLS` (x, y, the drawn radius), always
  open (`fixed`: no wandering, no creeping after her, not dying down after catching her). **The boiling sea**: the dashed
  line from E7 to the big C-island (F6) and from H6 to the east edge; `DRAWN_BOIL` is that line and everything
  south-east of it, `boilRaw` tests it (`inPoly`) on the drawn map, `BOIL_ON` now on by default (Sudia in G8 keeps its
  cool ring, `BOIL_SAFE`). **"Mare Monstrum"** (written in B6–C7): sharks and sea imps turn up only in `MONSTER_SQUARES`
  (A6–D9; `squareAt`), instead of `CREATURE_SIDES` (still used off the drawn map). "Home sea" and "Boiling sea" are
  labels only. The previous (third) drawing's notes follow.
  **The fifth drawing (now; picture 1080×2340, frame found by itself)**: drawn the other way round: the coasts are
  lines with the **sea inside** them and land outside, open at the map's edges, so `import_map.py` now takes
  `--seeds=x,y;…` (picture px: the sea is the stretches of paper holding them; also fixed: its paper was split with
  8-connectivity, `connectivity=` was passed in the wrong place, so the sea leaked through thin lines diagonally).
  `tools/map-template/map5_prep.py` wipes the dashed lines (the stormy north-west's border A5–C5, the boiling sea's
  E7–I5, the dotted D6–E7 that Enrico said to ignore), the labels, the thick marks (X, storm clouds, sea monsters), and
  seals two breaks in coasts; its docstring has the import line. Home sits on the shore south of "Home sea" (E3–E4),
  its pier north into it (the mark on the coast): home's island is one of `DRAWN_OWN` (villages, temple, home) whose
  harbours `finishDrawnLand` digs and whose ground `drawnHole` / `drawnDecor` leave clear. Gaps through the wrapped
  edge: H1/H9 (the long inlet from the top down to Estolia's dot in H4) and A5/I5 (the passage in row 5; the I5 pocket
  holds a treasure). Two dots: `DRAWN_PLACES` N F3 (Nordania, by Home sea), E H4 (Estolia); Westa and Sudia are out (how
  many villages: still to be decided). `DRAWN_WHIRLS` the ten spirals (A3–C4, outer radius 120), `DRAWN_STORMS` the
  three bolts (B3, C3, E6: storm clouds that hang there, like the stormy West's, `c.west`), `DRAWN_TREASURES` the six X
  (C1, G1, G2, C4, I5, B7), `MONSTER_SQUARES` G4, D6, H9 (zones), `DRAWN_BOIL` the dashed line from the E7 tip to the
  I5 edge and the sea south-east of it (the castaway's island is in it), `DRAWN_DEBRIS` empty. **The castaway**
  (`DRAWN_STRANDED`, the figure on the island in G7; section by the treasure spots; Tuning `STRANDED_REACH` 300,
  `STRANDED_REWARD` 15; texts `TEXT.toasts.castawaySeen/castawayAboard/castawayHome`): drawn waving with a rag on a
  stick in a sandy clearing (`drawCastaway`); a toast within 600 px; anchored within `STRANDED_REACH` they come aboard
  (`updateCastaway`, a second figure forward in the boat); tied up at the village nearest home (`castawayTo`, Nordania)
  the reward; `resetCastaway` on a new voyage. While they wait, the logbook's map has an ink cross on them, like the bottles' (`paintChart`, `pins`; gone once aboard, `chartFog = -1` repaints). The boiling sea leaves cool water within `STRANDED_REACH` + 120 of them (`boilRaw`), so the pick-up doesn't scald.
  **Coastal towers** (Enrico, after the Spanish watchtowers on Apulia's coasts; section by the castaway's, `coastTowers`,
  `placeTowers`, `drawTower`; Tuning `COAST_TOWERS` 24, `COAST_TOWER_GAP` 420, `COAST_TOWER_CLEAR` 450 from home,
  villages and temples, `COAST_TOWER_SIZE` 1): **at random for now** (Enrico will give exact places later: then they
  go in `MAP_LAYOUT`): on land with solid ground 14 px round and sea within 40 px, on any map. A look only: a
  whitewashed square tower on a sloping base ('a scarpa', the east slope in shade), a cordon, a door high up with a
  ladder, two slits, the parapet on corbels and a terrace with a hatch, drawn in the rocks' layer with height shown
  up the screen × `BOAT_TILT`, a patch of bare ground and a shadow down-right.
  **They fire cannonballs** (Enrico; `updateTowers`, `drawCannon`, `resetTowers` on a new voyage; Tuning `TOWER_FIRE`,
  `TOWER_RANGE` 200 (was 300), `TOWER_RELOAD` [4, 6.5] s, `TOWER_FIRST` 1.5 s after she comes within reach, `TOWER_FLIGHT` 1.4 s,
  `TOWER_LEAD` 0.8, `TOWER_SPREAD` 14, `TOWER_HIT_R` 16, `TOWER_DAMAGE` 5 = half a heart; not in home waters, not tied
  up): a flash and smoke at the parapet, `Sfx.cannon` (a crack, a deep boom, a rumble; kind `cannon` in `SOUND_VOL`,
  Audio slider "Cannon"), the ball (`cannonballs`) arcing over to where she'll be while a dashed ring (paper under ink)
  tightens where it will fall; within `TOWER_HIT_R` of her: damage, flash, shake, rock, buzz, popup
  `TEXT.popups.cannonHit`; else a splash (`stoneSplash`) or a puff of dust on land. A toast the first time
  (`TEXT.toasts.towerFire`, once a voyage). **They can be brought down** (Enrico): a slingshot stone landing within
  `TOWER_STONE_R` (24) of one (`stoneAtTower`, checked before the shore's clack; once a shot) takes one of `TOWER_HP` (5),
  it shakes, dust, popup `TEXT.popups.towerHit`; the last brings it down (`o.down`: a crash, a cloud of dust,
  `TEXT.popups.towerDown`), drawn as a stump broken off unevenly with rubble round it, and it fires no more; a new
  voyage stands them up again (`resetTowers`).
  **The map editor** (`editor.html`, next to `index.html`, served by GitHub Pages too; button `#wg-editor` in the first
  screen's World, `TEXT.worldGen.editor`): everything placed on the drawn map lives in **one block in Tuning**,
  `MAP_LAYOUT_FILE` between `// MAP_LAYOUT >>>` and `// <<< MAP_LAYOUT` (villages, whirlpools, storms, treasures,
  castaway, monsterSquares, boil, debris); `DRAWN_PLACES`, `DRAWN_WHIRLS`, `DRAWN_STORMS`, `DRAWN_TREASURES`,
  `DRAWN_STRANDED`, `DRAWN_BOIL`, `DRAWN_DEBRIS`, `MONSTER_SQUARES` just read it (`MAP_LAYOUT`). The editor fetches
  `index.html` (so it needs http: Pages or `python -m http.server`, not file://), evaluates the `DRAWN_LAND` and
  `MAP_LAYOUT_FILE` literals between their markers, and draws the land (evenodd), the 9×9 squares, home and every
  thing as a marker (paper disc, ink drawing; a dashed ring when a treasure, storm or whirlpool sits on land, and "on
  land!" in the status line). Tools: Move (drag things; drag the sea to pan; pinch or wheel to zoom), + Treasure,
  + Whirlpool (a selected one has a square handle for its radius), + Storm, Castaway, Village (a pick of N/E/S/W/temple:
  a key not set isn't in the world), Monster squares (tap to toggle), Boiling sea (drag corners, tap near an edge to add
  one); Delete, Undo (80 steps), Reset (to the file's). Edits are kept in `localStorage` `vv.editorLayout` (dropped if
  the file's layout changes). **Try it in the game** opens `index.html?layout=local`: the game then reads
  `vv.editorLayout` over the file's (`MAP_LAYOUT`). **Copy layout** writes the block in the file's own format, to paste
  between the markers (or to send me). The smoke test serves the folder over http and checks the editor loads and
  writes an untouched layout back identical to the block.
  **Rule for the next drawn maps (Enrico):** put in the world only what he drew or wrote; never add or place things
  of my own (as Sudia and the temple were placed this first time); keep randomness down wherever possible; and wait
  for his go before generating a new map.
- **Villages** (for now three: E, S, W; Nordania's place is the Temple of Eolus' while `EOLUS_ON`) (cardinal, ~1733 px from home: `VILLAGE_DIST`; each game nudged by `placeVillages`: pushed out by up to
  `VILLAGE_OUT_MAX`, slid sideways by up to `VILLAGE_SIDE_MAX`, kept `VILLAGE_EDGE` from the map edge, never closer to
  each other or to the ruins than in the plain cross, measured on the map; across the wrapped edge N–S and E–W do get closer), one course each, two specialties (1 unit each, all at `DISH_PRICE` = 6
  coins) + a gift: Nordania (N) Antipasti: Fiori di Zucca, Mozzarelle, gift Tarallini. Estolia (E) Primi: Orecchiette
  con Cime di Rapa, Lasagne, gift Olio Santo. Sudia (S) Secondi: Zampina, Pesce Arrosto, gift Vino Rosso. Westa (W)
  Dessert: Cartellate, Tiramisu, gift Limoncello. The stall offers both dishes (and the packs of charges and nets) every day, **one of each a day**: bought, it stays
  on the stall greyed out (`.mk-unit.out`, `v.soldDay[stock] = dayNo`, reset on a new voyage) and a tap on it puts
  `TEXT.market.soldOut` ("It's out of stock, come back tomorrow") in bold in the panel's top line; bought dishes wait in the
  hold (`dishHold`, by icon id) until delivered. The gift is never for sale: the merchant adds it, once per voyage, the
  first time both of a village's dishes have been bought (`boughtEver`). The gifts are a surprise: never mention them
  anywhere before one is earned. (The course names in `TEXT.villages` are no longer shown.)
  **Orders: off for now** (`ORDERS_ON` = false: no order in the logbook, no deliveries, no dinner verdict or order
  toasts; the logbook's left page shows the day and the cargo, the right page the **compass**). When on:
  **Orders** (the `// ---------- Orders ----------` section; no endings any more): every day an `order` for the
  restaurant at home. Day 1: `FIRST_ORDER_FISH` (3) fish of any kind. From day 2: `ORDER_FISH_MIN`–`ORDER_FISH_MAX`
  fish of one kind plus one village dish (two from day `ORDER_TWO_DISHES_FROM` = 4), named in the logbook (the player
  finds which village sells it). Tying up at home before dinner delivers whatever of it is aboard (`deliverOrder`:
  fish and dishes leave the hold, popups, a toast); at `DINNER_HOUR` (19, the mark on the watch) dinner is served
  (`serveDinner`): complete → the guests' mood `satisfaction` rises by `SAT_GAIN`, otherwise it falls by `SAT_LOSS` ×
  the share missing. At first light (`dayNo`++) comes a new order (`newOrder`; toast, the logbook shimmers). The mood is
  the bar top right (`#mood`: a plate icon and a bar, no words, starts at `SAT_START`, pulses when it changes); there's
  no game over for it. **The mood is off for now** (`SATISFACTION_ON` = false: no bar, dinners don't move it, so the
  masseria keeps the look of `SAT_START`). The voyage still ends only by sinking (`#gameover`).
  Each has a bay, a wooden pier, a lighthouse with a sweeping beam, a pixel-art town, 17 buoys at ~616 px (`BUOYS_PER_VILLAGE`, `BUOY_R`): **off now** (`BUOY_RINGS` false, Enrico will place buoys by hand; the "You approach / Leaving …" toasts are gone with them; the buoys' drawing, knock and fog window stay for his).
- **Biomes** (Tuning "Biomes", world): the sea is split into regions with their own weather; for now one, the **stormy
  West** (`inWest(x, y)`: more than `WEST_FROM` 800 px west of home, out to the far side of the wrapped world, and within
  `WEST_HALF_H` 1300 px of home's latitude; `westPoint()` picks a spot in it; Westa's village lies in it). It gets
  `WEST_STORM_CLOUDS` (16) storm clouds of its own (`c.west`: placed once in the world, not in the tiled cloud field, so
  they stay there, only swaying 25–60 px round their place, `cloudGround`; kept 300 px apart and 380 px from the
  villages; rain and lightning as any storm) and `WEST_WHIRLS` (40) whirlpools on top of `WHIRL_COUNT` (`w.west`:
  `findWhirlSpot(avoidBoat, true)` places them, and places them again when they reopen, anywhere in the West, not only
  far out in open sea). Both knobs are also on the first screen's World. Measured: within 900 px of a spot in the West
  ~7 storms and ~23 whirlpools, against ~1–2 of each in the east.
- **The boiling South** (section "The boiling South"; Tuning under Biomes): south of home from `SOUTH_FROM` (1900) to
  `SOUTH_TO` (2900, past the map's wrapped edge), within `SOUTH_HALF_W` (1600) of home's longitude, the edge wobbling a
  little (`boilRaw`), the sea boils; villages and temples keep a ring of cool water `BOIL_SAFE` (420; Sudia sits in one).
  Worked out per `DEEP_CELL` like the deep water (`boilGrid`, `boilAt`) and drawn the same way, a darker tint
  (`drawBoilTint`, `BOIL_TINT` 0.42 (was 0.3), heaving a little; over it the **rolling boil**, `drawBoilCells`, `BOIL_TEXTURE`: on a 34 px grid jittered per cell, fixed in the world, a wobbling paper ring swelling and shrinking round an ink dimple), with clusters of bubbles welling up, swelling and popping into rings
  (`boilBubbles`, `drawBoilBubbles`, `BOIL_BUBBLES` 70 clusters a second on a screenful) and puffs of steam rising and
  drifting downwind over everything (`boilFumes`, `drawBoilFumes`, after the boat, `BOIL_FUMES` 12); all in `updateBoil`.
  The boat in it (not moored): a toast once per visit (`TEXT.toasts.boilIn`), small wisps hissing off her waterline, and
  after `BOIL_DELAY` (2.5 s) the hull loses `BOIL_DAMAGE` (4) a second: steam pours off her sides (pushed into `steam`),
  `boat.scald` (0..1, rises at 0.5/s, fades at 0.07/s) darkens her white sides and draws ink scorch marks along the
  gunwale, blistering; each second a blink (`hurtFlash`), the hull bar, a rock, a buzz and `Sfx.sizzle` (bright hiss with
  crackles, kind `crash`); a popup `TEXT.popups.scald` once per visit. `BOIL_ON`, `BOIL_DELAY`, `BOIL_DAMAGE` are knobs
  in the first screen's Dangers.
- **Home: a fortified masseria** (`drawHomeBuildings`, home units ×`HOME_BLD`): a walled court with crenellated white
  walls (north gate to our pier, south gate to the guests'), a square watchtower on the north-east corner, the owner's
  house along the south wall, a well, and five trulli (whitewashed drums under grey stone cones) outside the east wall;
  the drying net on the west beach stays. Its look follows the guests' mood, `homeStage` = round(satisfaction×4), 0..4:
  breaches in the walls with rubble (3 − stage), standing trulli (stage + 1, the rest fallen in), weeds in the court at
  0–1; tables with chairs (2 × stage), a pergola of vines and an awning from 2, a string of lanterns from 3 (and the court
  lit at night), a pennant on the tower and the trulli lit at 4. It's baked into the island's tiles, so `rebakeHome`
  drops them when the stage changes. **Guest pier and clients' boats: off for now** (`GUESTS_ON` = false: no pier, no
  boats; `GUEST_PIER` is null). When on: **Guest pier** (`GUEST_PIER`, south side, solid but the player can't moor there):
  the clients' boats (`guests`, drawn with the player's boat model, `drawBoat(g)`, sail furled when tied up) take up to
  `GUEST_BOATS_MAX` (4) berths, two a side (one alongside, one rafted outside it); round(satisfaction × 4) of them: one
  more sails in from the open sea (`GUEST_IN_T` = 10 s, foam at the bow) or one sails away when the mood changes.
- **Home's three looks** (`baseLevel`, starting at `BASE_LEVEL` = 0, the hut, in Tuning; for now a preview, switched from the
  logbook's third spread): 0 a **fisherman's hut** (`drawHut`: a stone hut under a pitched tiled roof, a fire pit,
  a fenced vegetable patch, crates and oars, the drying net), 1 the **masseria** above (its look still follows
  `homeStage`), 2 a **fortified palace** (the masseria at its best, stage 4, plus a longer house with an arcaded
  loggia, a second tower with a pennant on the south-west corner, a fountain with four paths in the court, and
  outside the walls `drawPalaceGrounds`: a whitewashed chapel with an apse, a bell gable and a cross to the
  north-west, an olive grove in three rows to the south; no drying net). Home's `yard` also clears the palace's
  ground of macchia at every level. Night lights follow the level (court and trulli lit at the palace, plus the chapel).
- **Home waters** (`SAFE_R` ≈ 665 px round home): no whirlpools (pull ring included) and no big waves (any that drift in
  die down harmlessly); a ring of 22 buoys (`HOME_BUOYS`) marked the edge (off now, `BUOY_RINGS`; its toasts gone).
  Inside them, a calm **lagoon** (`LAGOON_R` ≈ 455 px round home): no islands and no rocks, room to learn the controls.
- **Wind:** random from the start (the old guiding wind toward Nordania, `guideWind`, is off), then the normal shifting winds.
  **Fair wind** (a power, an **item in the Cargo**, with the gifts: it takes no slot; `powerHTML`, icon `ITEM_ICONS['Fair wind']`,
  a medallion with a gust; a tap calls it, `usePower`; dashed and pale with the seconds left while it recharges, the
  seconds left and a wiggle while it blows; texts `TEXT.eolus.item/blowing/recharging`; the medallion button `#btn-power` is gone):
  **not there until the Temple of Eolus gives it** (`powerOwned`; the logbook shimmers when it's given);
  `POWER_USES` (1) uses; a spent use comes back `POWER_RECHARGE` (60 s) after it was used (`powerT`, `rechargePower`,
  counted from the moment it's used, so also while it blows; no more refill at the piers); each makes the wind blow
  from astern whichever way she steers for `POWER_WIND_T` (30 s) (the same spell as the ruins' friendly wind:
  `boonWindT`, the badge top left shows the seconds).
- **Temple of Eolus** (`EOLUS_ON` in Tuning, world): it stands in the north, where **Nordania** was, as far out as the
  villages (`VILLAGE_DIST`, not nudged): a ruin island (`makeRuinIsland`, an entry in `RUINS` with `eolus: true`, stone
  pier, temple with columns) whose fog is always clear for `VILLAGE_CLEAR` like a village. Docking there the first time
  its spirit talks to you in the **talk box** (`TEXT.eolus.spirit`, portrait `ghost`, three lines `TEXT.eolus.giftLines`)
  and, once the last line is dismissed, gives the fair wind (bell, buzz, toast `TEXT.eolus.gift`); later visits are one
  line, `TEXT.eolus.again`. She can leave only once the talk is over.
- **Talk box** (section "Talk box", reusable for any character; texts `TEXT.talk`): `openTalk(who, lines, onEnd)`, `who` =
  `{name, portrait}` (name from TEXT, portrait a key of `PORTRAITS`: 80×80 SVG drawings on a dotted ground, `silhouette`
  (a dark bust, the default) and `ghost` for now: add a key per character), `lines` strings or `{text, name?, portrait?}`
  to hand over to another speaker mid-talk, `onEnd` called after the last line. A Stardew-style panel at the bottom
  (`#talk`): the framed portrait on the left, the name and the words typed out (`DLG_CPS`, `Sfx.type`) in the middle,
  and a smaller round button on the right (`.t-btn`: an arrow to go on, a cross on the last line, `TEXT.talk.next/end`;
  pale while typing, nudging once the line is out). A tap on it or the box (or Space/Enter) first shows the whole
  line, then goes on (`talkPress`, a page sound). While it's up the boat's controls are hidden (body class `talking`:
  the wheel, the crank, the dock badge, the logbook) and the anchor can't be weighed (`setAnchor` refuses).
  While it's on, **Nordania is gone**: `VILLAGES` holds only Estolia, Sudia and Westa (its texts stay in `TEXT.villages.nord`,
  unused; sardines still swim in the north). The compass has one dot per village (`DOT_ANG` from each village's
  direction), the trade lanes are home to each village plus each village to the next round (`pairs`, any number), and
  the world generator's preview marks temples with a small diamond.
- **Messages in a bottle** (section "Messages in a bottle"; texts in `TEXT.bottles`): `BOTTLE_COUNT` (6, Tuning, world)
  bottles float about the open sea (`bottles`, `spawnBottle`: not on land, not at a quay, not near home), drifting
  slowly downwind (2.2 px/s) and bobbing; one washed ashore is replaced elsewhere. **One message a voyage**: they are all
  copies of it (`voyageMsg`, drawn from `msgQueue` by `resetBottles`), there only to make it easier to come across; once
  one is fished up the others vanish and none drift in (`bottleFound`), so the player never knows there were others;
  thrown overboard unread, the copies drift in again. Drawn by `drawBottle` (with the
  fish banks' layer): a patch of darker water round it (the fish banks' soft dot), a glass bottle on its side with a rolled note inside, a cork, a ripple ring, `BOTTLE_SIZE` (1.8)
  times true scale so it reads. Fished like a fish bank (stop on it, or drop anchor: `bottleUnderBoat`, within
  `BOTTLE_REACH`; fish banks come first): the net goes over, and after `BOTTLE_TIME` (1.2 s) it's hauled in with the
  bottle ("a message in a bottle!", the logbook shimmers) and the other copies are gone. Aboard it takes a
  hold slot (`bottleHold`, counted in `slotsUsed` and `mkSlotsAfter`; a full hold leaves it in the sea), shown in the
  Cargo after the spare sail as a tappable slot (`bottleSlotHTML`, a dot while unread). A tap reads it (`readBottle`):
  the unrolled message `#letter` over everything (a tap rolls it up), and the first reading puts an ink cross on the
  sea chart (`marks`, at a random spot at sea with room round it: no land within 0.8 × `WRECK_LEN`, away from piers,
  home waters, rocks and other wrecks; drawn by `renderMap` whether that sea is explored or not) with a toast, and
  **a wreck lies there** (`addWreck`, `wrecks`): a modern white cruise ship, `WRECK_LEN` (190 px) long, broken in two
  on a reef, each half turned a little off the line (`sa`, `ba`) and listing (its dark hull side showing), decks with
  rows of windows, lifeboats (some gone), a pool and a funnel aft, the bridge forward, the broken ends gutted and
  jagged, the bow going under, a dark slick with foam and flotsam round it, a shadow down-right (`paintWreck`, a
  sprite painted once; `drawWreck` adds a dashed surf ring, live, in the rocks' layer). It's solid: a row of hidden
  rocks along each half (`hidden`, skipped when drawing) plus four real rocks by the break; the first time she comes
  within 220 px a toast ("The wreck from the message!", `TEXT.bottles.wreck`). A new voyage clears them
  (`clearWrecks`, `rockGrid.remove`). 12 messages (`TEXT.bottles.texts`, each a castaway's note hinting vaguely at the sunken cruise ship), one a voyage, dealt in a shuffled order (`msgQueue`)
  so they don't repeat until all have come up. A new voyage clears them all (`resetBottles`).
- **Treasure spots** (Zelda-chest-like; section "treasure spots" before `resetBottles`; Tuning `TREASURE_COUNT` (12, world),
  `TREASURE_COINS` [1, 3], `TREASURE_TIME` 1.5 s; text `TEXT.popups.treasure`): **they look exactly like a fish bank**
  (Enrico: so they hide among them; `treasureAt`: a bank's radius 36–46 and its five soft blobs of darker water,
  `drawTreasure` with the bank's `softDot`; no rings or bubbles any more), fished from as near as a bank
  (`FISH_REACH` × r); once fished its patch fades over 1.8 s (`goneAt`) and it's dropped; **it gives a heart**
  (Enrico, like Zelda's heart containers: `TREASURE_HEARTS` 1; `maxHealth` += a heart, the new heart full; popup
  `TEXT.popups.treasure`, a bell; it gave coins before; `maxHealth` back to `MAX_HEALTH` on a new voyage);
  on the drawn map where the X are drawn (`DRAWN_TREASURES`), off it at random (`resetTreasures`, at start and on a
  new voyage: open sea, 400 px from home, 60 from land, 150 from piers, 300 apart). Fished at anchor like a bank (`treasureUnderBoat`;
  after a creature, before a bank; no hold room needed).
- **Ruins** on the diagonals (the temples): **off for now** (`RUINS_ON` = false in Tuning: `RUINS` is empty). When on: dock there for
  a random power (friendly wind 60 s, blessed nets ×3, full hull).
- **Fish:** sardines (N), mackerel (E), red mullet (S), sea bream (W). **On the drawn map** (Enrico's rules: fish
  anywhere, no need to draw them): every square of the map (A1…I9) gets `BANKS_PER_TILE` (1; was 2) bank anywhere at
  sea in it (`fillBankTiles`, `spawnBank(away, home, tile)`, `b.tile`; not within 260 px of home or 160 of the boat;
  the kind from `sectorAt` as before); a bank fished (scattered) is gone, not replaced, until the refill at first light
  every `BANK_REGEN_DAYS` (2) days (`(dayNo − 1) % BANK_REGEN_DAYS === 0`, so day 3, 5, …; also at a new voyage); about
  78 banks in 78 squares (at 1). Off it, the old rules below. Banks denser far from home; half the open-sea banks
  (`ROUTE_BANK_SHARE`) lie along the sea roads, home to each village and village to village, within `ROUTE_BANK_SPREAD` of
  the straight line (`routeSpot`), so the fish lead from place to place; home waters have all kinds and plenty of banks (`HOME_BANKS` = 9 in the smaller world, same density as 18 before; refilled as they are fished).
  **No fish drawn** (`BANK_FISH_SHOWN` false in Tuning, Enrico): a bank is only its patch of darker water, like a treasure, **with the treasures' old look** (Enrico: without rings too hard to find, bigger rings too intense): `drawSpot`, the same on banks and treasures, `SPOT_R` 22: a dark soft dot (`softDot('treasure')`, 1.5 × `SPOT_R`), three ink rings welling up (alpha 0.9, 1.6 px), a bubble or two; the bank's `r` (36–46) still sets how near counts. (When shown:) **Every bank looks alike** (`BANK_LOOK` in Tuning: 4–5 big dark fish going round over the darker water, the old sea
  bream's look), so what's in it is only known when the net comes up.
  Fishing: **only at anchor** (`NETS_AT_ANCHOR_ONLY` true in Tuning, `canNet`; bottles too): drop anchor on a bank and the nets go over after 0.25 s (with it off, as before: stopping on a bank for 2 s also does); the net
  hauls in by itself. **The reel** (a Stardew-style minigame, **switched off for now** (Enrico: fishing is automatic): `REEL_ON` false in Tuning forces `reelOn` false, ignores `vv.reel` and hides its Settings row; when on, it's **off by default**: `REEL_DEFAULT` false in Tuning; a
  checkbox "Fishing minigame" in the first screen's Settings, `#wg-reel`, `TEXT.worldGen.reel`, switches it, `reelOn`,
  `setReel`, kept in `localStorage` as `vv.reel`; with it on, a bank is fished only at anchor;
  `updateFishing` phase 'game', `fishing.game`, `updateReel`, `catchFish`): after a bite (`FISH_TIME_MIN–MAX` s, popup
  `TEXT.popups.bite`) a **reel** (`#reel`, an SVG ring round the anchor hub where the wheel was, 200 px, its middle open so
  the hub still weighs anchor; only the ring takes the finger, `.grip`) and a **bar** on the right (`#fishbar`: a dotted
  track, the band `.fb-zone`, the fish `.fb-fish`, the meter `.fb-fill`) appear. Turning the reel clockwise (a ratchet,
  a light click every 1/24 turn; ArrowUp/W held turns it too) lifts the band (`REEL_PULL` × its eased rad/s against
  `REEL_GRAVITY`; a bounce on the floor), let alone it sinks; the fish darts to new depths, wilder per kind
  (`REEL_FISH`: sardines 0.6 … sea bream 1.3, so the fight hints at the kind). Fish in the band (`REEL_ZONE` 0.28 of the
  bar): the meter fills (`REEL_FILL`), out of it drains (`REEL_DRAIN`, a tug buzz as it slips out), starting at
  `REEL_START`; full = the haul (as before), empty = "it got away!" and the bank scatters. Weighing anchor ends it.
  Bottles keep the passive net.
  **Hold: `HOLD_MAX` = 9 slots**, each fish or dish takes one, and the spare sail one (`slotsUsed` = `fishAboard` + `dishesAboard` + `spareSlots`; the gifts
  are kept apart, below the slots, and take none): with a full hold the nets stay aboard (a popup "the hold is full",
  once per bank; the hub doesn't turn into a fish), and a haul brings in only what fits. The Cargo shows the slots as a
  3×3 grid (fish first, then dishes, empty slots dashed) and the count ("n/9", `TEXT.logbook.holdCount`). At the
  market a trade that would leave more than 9 in the hold is refused ("No room in the hold", `TEXT.market.balFull`),
  and dishes aboard can be sold back at any stall for `DISH_RESALE` (3) coins.
  **Throwing things overboard** (to make room): in the Cargo a tap on a fish, a dish or a bottle picks it (`cargoSel`,
  outlined; a tap again lets it go; tapping a bottle also reads it), and a "Throw overboard" button appears under the
  slots (`throwOverboard`: it leaves the hold, a splash, a buzz and a popup "… overboard"). The spare sail can't be
  thrown away (its tap rigs it); gifts take no slot.
  A bank counts a little past its drawn circle (`FISH_REACH` = 1.35 × radius). The net is thrown toward the bank's
  middle (24–46 px from the boat, flying out in a small arc as it opens; `netPos`) and hauled back to the boat.
  **Market = barter table** (left: your hold, every fish and dish a unit; right: the stall: both dishes, every visit; no fish for sale).
  The top of the market panel shows how to trade (`TEXT.market.tip`), not the merchant's flavour line.
  Drag or tap units across; balance = fish sold − goods taken. Fish sell for coins: 4 if from other waters (`COIN_FOREIGN`, was 2, before that 3), 2 if local (`COIN_LOCAL`, was 1) (Enrico: a fish sells for 2 to 4).
  **Sling charges** (`SLING_CHARGES`; texts `TEXT.oars.pack/noCharges/chargesLeft`): every stall also has a pack of
  `CHARGE_PACK` (5) charges for `CHARGE_PRICE` (5) coins (a `kind:'charges'` unit, icon `ITEM_ICONS.Charges`: three stones);
  bought, `charges` += 5. They stack: one hold slot whatever the number (`chargeSlots`, in `slotsUsed` and
  `mkSlotsAfter`), shown in the Cargo after the spare sail with the number on it (`.slot.charges .n`); not sold back, not
  thrown away. A voyage starts with `START_CHARGES` (20). Each shot of the slingshot spends one (`shootStone`); with none
  the sling is greyed (`.nocharge`, its stone gone) and a pull (or Enter) only pops "no charges!" (`noCharge`).
  **Sling nets** (Enrico's idea): a second kind of shot. Every stall also sells a pack of `NET_PACK` (3) for `NET_PRICE`
  (5; was 9) coins (`kind:'nets'`, icon `ITEM_ICONS.Nets`); `nets` stack in one slot like the stones (`chargeSlots` counts both
  stacks). **Which is loaded**: `slingAmmo` 'stone' / 'net', set by tapping its slot in the Cargo (`data-ammo`, the
  loaded one outlined, `.slot.loaded`; a toast `TEXT.oars.loadedStones/loadedNets`); the sling's pouch shows a dotted
  bundle when nets are loaded (`#sling.net`); `ammoLeft` / `noCharge` follow the loaded kind ("no nets!"). A net flies
  like a stone but drawn as an opening mesh; where it lands (`netLands`, within `NET_REACH` 24 px): a **weakened**
  shark or a **dazed** imp is caught (into the hold, `catches.shark/zora`, a slot each, icons `Shark` / `Sea imp`,
  thrown overboard like a fish = let go; no room: "no room in the hold for it"; **sold** at any stall, `SHARK_PRICE` 12 /
  `ZORA_PRICE` 15 coins, as `kind:'catch'` units on the hold's side; **stored** at home like the rest,
  `homeStore.catches`); a strong one: "the net slips off"; **or caught like fish** (Enrico): a weakened shark or a dazed imp within
  `CREATURE_NET_REACH` (80 px) when the anchor is down gets the boat's nets thrown over it, as a fish bank does
  (`creatureUnderBoat`, checked first in `updateFishing`, `fishing.creature`), and after `CREATURE_NET_TIME` (1 s) it's
  hauled in (`takeCreature`, shared with the sling's net) if it's still weak, else "the net slips off"; a
  live fish bank: its fish (`catchFish`, the bank scatters); else "the net sinks empty"; a mesh lies spread on the water
  a moment (`NET_SPLASH`). **Health**: a stone hit (`stoneAtShark`, within 14 + 9 × size; `stoneAtZora`) takes one of
  `SHARK_HP` / `ZORA_HP` (3): the shark turns away for 1.3 s (`recoil`) and comes again, the imp ducks under and pops up
  elsewhere (popup "hit! n more"); the last hit weakens the shark (`mode` 'weak': drifting at 0.22 × speed, no bite) or
  dazes the imp (`phase` 'dazed': up, bobbing, no fireball) for `WEAK_TIME` (8 s), three little stars going round over
  it (`dizzy`), then it recovers and makes off. (The old near-miss scare of the shark, `SLING_SCARE_R`, and the imp
  diving away for good at one stone are gone.) A new voyage: `START_NETS` (20), stones loaded, no catches.
  "Trade" is disabled if the purse can't cover a negative balance; a positive balance goes to the purse.
  **Repairs cost** (Enrico; the free patching at the piers is gone): every stall sells a **repair kit**
  (`REPAIR_KIT_PRICE` 8 coins, `kind:'kit'`, one a day like the rest, `TEXT.oars.kitName`, icon `ITEM_ICONS['Repair kit']`:
  a box with a hammer); `kits` stack in one slot (`chargeSlots`, `mkSlotsAfter`), shown in the Cargo with their number
  (`data-kit`, `TEXT.oars.kits`); a tap mends the hull to `maxHealth` (`useKit`: hammering, popup `TEXT.popups.kitUsed`;
  with the hull whole, `TEXT.popups.hullSound` and none spent). A voyage starts with `START_KITS` (0).
  The market is a centred window over the world (no dark backdrop; a clear `#mk-shade` still catches stray taps); while it's open the compass (with its fish
  counters) and wheel/anchor are hidden. Buttons: Quit (left) and Trade (right); both close it and leave you moored
  with the anchor back, so you can linger. **Nothing opens by itself on docking**: tied up at a village or at home, a
  round badge bobs beside the quay where it leaves the beach, on the far side from the boat (`#dock-btn`, `updateDockBtn`, placed from the camera each frame; coins at
  a village, a crate at home; hidden while the table is open); a tap opens the market (with the purse's jingle, `Sfx.coins`: 4–6 short coins at 1.3–2.1 kHz, quick and quiet), or at home the **storehouse** (a creak of its door
  and a wooden thump, `Sfx.crate`),
  as many times as you like while moored.
  **Home storehouse** (`homeStore` = {fish, dish, bottles}; texts in `TEXT.store`; cleared on a new voyage by
  `resetStore`): the same table (`openStore` → `openMarket(STORE)`, a `store` branch in `stockTable`, `drawTable` and
  the deal): the hold on the left, the store on the right, every fish, dish and bottle a unit, no prices; drag or tap
  them across, "Done" (the only button) moves them (popups "n stored" / "n taken aboard"); taking aboard more than the
  hold's free slots is refused ("No room in the hold"). Sails not rigged sit on the table too (`homeStore.sails`; one left at home
  is not aboard: `sailsInHold` skips it, so it takes no slot); the village markets never show them, so they can't be sold. Goods left at home are meant to count toward the end goal.
- **Room map, simple now** (Enrico; `MAP_SIMPLE` true in Tuning): the chart under the grid is clean paper (no coasts, no edge of what she has seen: `paintChart` skips them), `#rooms-here` ("You are in …") hidden, the dot where she is an ink dot (r 1.6, blinking), and the castaway's ink cross (and any bottle's). Later (Enrico): a quest will mark its square with a symbol. The notes below describe the full chart (`MAP_SIMPLE` false).
- **Room map** (Zelda 1 style; in `#cmp-slot`, the first spread's right page, where the compass was: the compass is
  hidden there for now, `#cmp-slot #compass{display:none}`, its code untouched): the world cut into `ROOM_N` (9, Tuning)
  × `ROOM_N` rooms with home in the middle one (`roomOf`; `rooms`, marked by `markRoom`, is still kept but no longer
  drawn: the ink blocks and doors are gone); **under the grid, the chart of what she has seen** (`#rooms-chart`, a canvas
  inside `#rooms-box` under the SVG, at 8..98% where the squares are; `paintChart(canvas, N)` in the section "Sea chart",
  N = its CSS width × min(2, devicePixelRatio), at most `MAP_RES`: land solid ink (30, like the world generator's
  preview), the water along the shore a dotted edge (150, then 235 a pixel further out), the sea not yet seen (fog of
  war's `explored`) clean paper, no texture (Enrico: a dense grey, then sparse dots, were too much), only the edge of
  what she has seen marked by a dotted line (120), the bottles' crosses; dithered like the widgets; repainted by
  `paintRoomsChart` with the grid, and when `fogVer` has changed, at most twice a second, while the book is open on
  it); a paper dot blinks where she is, to the pixel (`renderRooms` when `roomsVer` changes, `placeRoomDot` every
  frame while the book is open on that spread; an SVG `#rooms`, label `TEXT.logbook.rooms`). (Enrico: this is the map;
  the old sea chart on the second spread is gone.)
  Each square has a **name** like a chess board (`cellName`): a letter for its column (A from the west) and a number for
  its row (1 from the north); the letters run along the top and the numbers down the side, dotted seams between the
  squares (`.seam`), and under the map "You are in E5" (`#rooms-here`, `TEXT.logbook.roomHere`; home is E5). The **sea
  chart** under them has no seams of its own (the grid's are over it). So does the **sea
  itself** (`drawRoomSeams`, right after the boiling South's tint, under the islands: ink dashes 3/7 at `ROOM_SEAMS` 0.3).
- **Compass** (drawn at 95 px, `CMP_PX`; it lived **in the logbook**, moved at start into `#cmp-slot` on the first spread's right page,
  shown up to 150 px wide; no longer on the screen; hidden in the tutorial until its own tutorial step): points home, a dot per village filled once a dish is bought there; drawn like the
  wheel (greys into a low-res canvas, then dithered): brass bezel with rivets, shaded card, wind rose, glass glare.
  The hinged brass **lid** is gone for now (`lidOpen` always true, `lidT` 0; the drawing is still there). A tap
  (or Enter/Space) turns the face over like a card (`watchOn`, `watchT`: squeezed sideways, then the other side opens out) to a
  **24-hour watch** and back: one hand, 0 at the top, 0/6/12/18 numbered, a tick every hour, and a mark on the rim at
  `WATCH_MARK` = 19 (`drawWatchFace`). The time is `watchHour()` = `DAWN_HOUR` (5) + `dayT`×24, so the golden hour
  falls at about 19.
  The old fish counters round it are hidden (`#wood`); the cargo is shown on the logbook's right page.
- **Zoom** (`ZOOM_DEFAULT` 1.2 in Tuning; slider "Zoom" 1–2.5 in the first screen's Settings, `#wg-zoom`, `TEXT.worldGen.zoom`,
  kept as `vv.zoom`, `setZoom` fires a resize): in `resize`, a game pixel is shown at `D` = round(`K` × zoom) device pixels
  (whole pixels, so the grain stays even; the real zoom is D/K, e.g. 5/3 on a 2.625 phone) while it still covers `PX`
  world px, so `GW`/`GH` shrink and the world (and the dither grain) grows; `GW*PX` stays the view in world px and
  `viewW()/(GW*PX)` the world-to-screen scale. The HUD and widgets don't change.
- **Full screen** (`FULLSCREEN_DEFAULT` true in Tuning; switch "Full screen" in the first screen's Settings, `#wg-fs`,
  `TEXT.worldGen.fullscreen`, kept as `vv.fs`, hidden where the browser can't, `fsCan`): `goFull` asks for it on the
  "Set sail" tap (browsers allow it only on a tap; `navigationUI: 'hide'`) and locks portrait where it can; after
  leaving it a little button top right (`#fs-btn`, `updateFsBtn`, `TEXT.hud.fullscreen`) brings it back. iPhones can't
  (only video goes full screen there): for them, and for anyone, **the web app manifest** (`manifest.webmanifest`,
  `display: fullscreen`, portrait, `icon-192.png` / `icon-512.png`: a square sail on a gozzo over three waves, ink on
  paper, made with OpenCV) lets "Add to home screen" open it full screen with its own icon.
- **First screen: the world generator** (the intro card; `worldGen`, `TEXT.worldGen`; the old intro lines in
  `TEXT.intro` aren't shown for now): a 200 px preview of this world (land in ink, the clusters' zones dotted, home a
  square, the villages rings), a field per world knob (named as in Tuning: `ISLAND_SCALE`, `ISLAND_COUNT`,
  `CLUSTER_SHARE`, `SPIRAL`, `SPIRAL_ARMS`, `OPEN_ISLANDS`, `ISLAND_BIG`, `ISLAND_L`, `ISLAND_C`, `ISLAND_ATOLL`, `OPEN_ROCK_TRIES`, `TRADERS_HOME`,
  `TRADERS_VILLAGES`, `ROLLER_RATE`, `CLOUD_COUNT`, `WEST_STORM_CLOUDS`, `WEST_WHIRLS`; a changed field turns dark), **Generate** (reloads the page with the
  changed fields, and those already there, in the address: `?ISLAND_SCALE=1.5&…`; untouched knobs keep their own rule,
  e.g. `ISLAND_COUNT` follows `ISLAND_SCALE`) and **Defaults** (reloads with a bare address). In Tuning those knobs are
  `knob('NAME', value)`: a value in the address wins. Under the build time the card has **folding sections**
  (`<details class="wg-sec">`, a tap on the heading opens or shuts it, a little triangle turns): "What's new"
  (`#wg-sec-changes`, the list of changes, `TEXT.worldGen.changesTitle`), "Settings" (the Vibration slider,
  `TEXT.worldGen.settings`), "Sails" (below), "Audio" (`#wg-sec-audio`, `audioEditor`, texts `TEXT.worldGen.audio*`: a slider 0–2 per kind of sound in `SOUND_VOL` (Tuning: master, sea, rain, cicadas, night, gulls, town, engine, whirl, waves, crash, wheel, clicks, anchor, crank, paddles, oars, nets, bell, buoy, crate, coins, book), live, a sample played on letting go, a line to paste into Tuning, "Reset all sounds"; kept in `localStorage` `vv.audio`, dropped once the Tuning defaults change. In `Sfx` each exported sound has a kind (`KIND`); `routed` points the buses at that kind's gain (`chan`) while it is made, the looping layers made in `init` are routed there, and `setVol` moves the gains), "Dangers" (`#wg-sec-dangers`, `TEXT.worldGen.dangersTitle`: fields like the World's for the sharks' and whirlpools' knobs, `SHARK_ON` 1/0, `SHARK_CHANCE`, `SHARK_COOLDOWN`, `SHARK_SPEED`, `SHARK_DAMAGE`, `WHIRL_FOLLOW`, `WHIRL_FOLLOW_SPEED`, all `knob(...)` in Tuning; its Apply, like Generate, reloads with the changed fields of both sections in the address) and "World" (the preview, the knobs and Generate / Defaults; `TEXT.worldGen.title`), **all
  shut at first**;
  **Sails** (`#wg-sec-sails`, `sailEditor`, texts `TEXT.worldGen.sails*`, between Settings and World): per sail its
  polar (`polarPath`, the same drawing as the wind card; the other sail dashed) redrawn live, a slider per angle of its
  `SAIL_POLAR_*` (0–1.5) and for its `RIG_*` values (and the square's run bonus, `squareRunBonus`, which
  `downwindBonus` reads instead of `SQUARE_RUN_BONUS`); they change the Tuning arrays/objects in place, so the game
  uses them at once. A changed row is bold; under each sail a selectable line of the values to paste into Tuning and
  "Reset this sail". Kept in `localStorage` `vv.sails` with the Tuning defaults they were made from: once the
  defaults in Tuning change, the stored values are dropped.
  "Set sail" stays outside them, always in reach. The card is an **open scroll**: a roll at the top and one at
  the bottom (`.card-roll`, the look of the scroll it rolls into on setting sail), the sheet between them scrolls
  (`.scroll-body`, no scrollbar) and each row near a roll fades out as if the paper curved away into it, staying
  straight (`curlScroll`, `CURL_BAND` 42 px, opacity down to 0.15; no distortion: Enrico's choice), with a dotted shade on the paper by each roll (`.curl-shade`). Then "Set sail": the card rolls up into a scroll that is tossed into the list button (skipped with reduced motion).

- **Tutorial**: **off for now** (`TUTORIAL_ON` = false: `tutSet` goes straight to 'done', every control shows at once).
  When on (first voyage, `tut` in the Tutorial section): controls appear one at a time, hidden and disabled
  (keys too) until their step: logbook shimmers (open and close it; an open made while the intro scroll is still
  flying in counts, and if the book is already open when the step starts, closing it is enough) -> the compass appears and
  shimmers with its bubble ("tap to open it"); opening the lid ends the step, else after `TUT_COMPASS_T` = 4.5 s it moves on
  -> the anchor hub appears with pulsing rings (weigh anchor) -> two curved arrows on the wheel for ~4.5 s (or until
  you steer) -> 3 s later (`TUT_DROP_WAIT`) the hub pulses again with "Hold here to drop anchor and stop." (optional:
  gone after `TUT_DROP_T` = 3 s, or as soon as the anchor goes down) -> free. The smoke test skips it with `tutSet("done")`. At each step a speech bubble (`#tut-tip`,
  `TUT_TIPS`, `placeTip`) sits by the control with its tail pointing at it and says in a few words what it does. When a step is done its highlight
  goes at once and the next step comes after a pause (`TUT_PAUSE` = 1.5 s, `tutNext`).
- **Controls:** wheel (drag in a circle; half a turn = full lock; its sounds, the spokes' knocks (off now: `WHEEL_KNOCKS` false, Enrico), the thump at full lock and the rub, × `WHEEL_VOL` 2 in Tuning). Inside the rim a dark backing (a radial grey 70→44, dithered to a deep dotted texture) fills the gaps between the spokes, so the light wood reads clearly; the wood
  is a mid grey (`WOOD`, `WOOD_SH`, `WOOD_RIM` in drawWheel) so it stands out from the pale sea.
  Layout (no panel behind the controls: a wooden dashboard was tried and dropped, it hid too much sea): compass over
  logbook bottom left (compass at the top centre), wheel bottom centre; the crank bottom right, mirroring the logbook (hidden at anchor).
  (An anchor button of its own and three buttons swapping the wheel for a crank, a windlass or a halyard winch were
  tried and dropped: back to the anchor on the hub and the crank always in sight.)
  **The sail button** (Enrico; `#sail-btn`, left, mirroring the sling: 64 px, `bottom` 108 px; `updateSailBtn`, called from
  `updateSling`): a paper disc with an ink square sail on its mast (furled: only the yard with the cloth rolled on it,
  class `down`; pale with no sail rigged, `norig`); **a tap sets or furls the sail** (`toggleSail`: `boat.sailFurled`, popups
  `TEXT.popups.sailSet/sailFurled`, `noSail` with no sail rigged; Enter/Space on it too). **The anchor is back on the
  wheel's hub**: held `HUB_HOLD` (330 ms; was 660) it drops or weighs it (`hubHold`, a ring filling round the hub, then a shake);
  Space anywhere works the anchor too. (For a while the anchor was on this left button, a long press; a short press the
  sail.) **No control is hidden or disabled at anchor** (Enrico): the wheel stays (`wheelVis` stays 1), the crank stays
  in sight and can be wound (the paddles only drive once she's under way), the sling and the sail button too. **But the wheel doesn't steer at anchor** (Enrico: `helmFree` in `update` and the wheel's pointermove). **The anchor is a pivot** (Enrico; `anchorPt`, set in `setAnchor` at the bow, `ANCHOR_BOW` 18 px ahead of her pivot, and never moved after; cleared when weighed; set again where the bow is if she's carried more than 4 × `ANCHOR_RODE` off; Tuning `ANCHOR_RODE` 30): the current still carries her at anchor (also with the nets out) while the line is slack; once the bow is `ANCHOR_RODE` from the anchor the line holds the bow there (a hard constraint, after the movement in `update`) and the hull trails from it the way it's pushed, so she swings round the anchor, stern downstream, bow to the anchor, her way taken off. `drawBoat` draws the line from the bow to the anchor's spot (sagging while slack, straight when taut) and a ring on the water there; it no longer moves with her.
  **Tied up at a pier (`moor`) only the anchor stays** (Enrico): body class `docked` (set in `updateSailBtn`) hides the
  crank, the sling, the sail button and the hull bar; the wheel fades out to its hub (`wheelVis` → 0, only the hub
  takes a finger), which weighs anchor to cast off. The quay badge and the logbook stay (trading, rigging a sail).
  Hub of the wheel = anchor only:
  No rudder gauge above the wheel (removed): the wheel's turn and the rudder on the boat show the helm.
  **long press 0.16 s = anchor** (the anchor comes up in `WEIGH_TIME` 0.45 s, it stops her at `ANCHOR_BITE` 8, both halved/doubled from 0.9 and 4) (weighing it: `Sfx.anchor(false)`, the chain's links an octave lower than at first and louder, ×2.4, over a low rumble of chain running in) (`HUB_HOLD`, was 0.32, before that 0.5). At anchor the wheel fades out and only the hub (dark) remains. The hub is always drawn big (`hubScale` = 2, the
  size it once grew to only at anchor); while sailing its grip is just the hub (`HUB_SAIL_R`), so the spokes still steer. The hub is
  drawn like the compass, in greys then dithered: a light brass bezel (lit top left) with four rivets round a shaded
  face with a glint; sailing, a light face with an ink anchor; at anchor, a dark face, one light rim and a paper anchor (same size both ways). Over a fish bank (not fishing, not
  at anchor) the anchor on the hub turns into a **question mark** (was a little fish; Enrico: more generic, a bank and a treasure look alike), with a dashed ring turning round the hub.
  **The long bow and the cannon** (Enrico): **now 0: the original gozzo, the cannon kept** (Enrico; 10 and 5 were tried). The bow can reach `BOW_EXT` px further forward than the old gozzo's
  (`BX` = 21 + `BOW_EXT`, the fore half of `hullPath` stretched by `FX`), the pivot (boat.x/y) where it was, so she turns
  as before; the foredeck, stem post, bow foam, spray and anchor rode moved with it; on the foredeck a **cannon**
  (drawn in `drawBoat`, the player's boat only: a dark carriage on two wheels, the barrel from x 14 − 0.3·(10 − `BOW_EXT`) (11 now) to `BX` − 2.5, a
  knob at the breech, a ring at the muzzle); the slingshot's shots leave from its muzzle (`slingPoint`, 16 + `BOW_EXT`).
  Collisions are still a circle round the pivot (`hullR`) plus, on the drawn map, a point near the stem kept 4 px off
  the coast. **The boat is a gozzo** (`hullPath`: beamy, pointed at both ends, no transom; white sides with a dark band along the top, the open hull inside a shade darker with a little planked deck at the bow and one at the stern, two thwarts, the tall stem post, the 'capone', rising over the bow and a short stern post carrying the rudder and tiller). **The boat in 3D** (`drawBoat`): she is a small 3D model projected each frame: a point (x, y, z) of hers (bow +x,
  starboard +y, up +z) is rolled (`B.roll`, + lifts starboard) and pitched (`B.pitch`, + lifts the bow), then seen from
  above with the view tilted toward the south (`BOAT_TILT` 0.45 in Tuning: height shows as a shift up the screen, like
  the trees); `P(x,y,z)` projects a point, `L(z)` sets the canvas to draw flat on the plane at height z. The hull is a
  few slices from the waterline up to the gunwale (freeboard `FB` 3, dark: her side shows where she dips or the view
  looks at it), then the deck at the gunwale; the helmsman's shoulders and head sit higher; the mast is a line from the
  deck to `MAST_H` (26); the square sail is a curtain from the yard near the masthead down to its foot (slices of its
  curve, the two leeches, the foot drawn up to the yard when furled); the lateen's yard climbs from the tack (low by the
  bow) to the peak (`MAST_H`), the cloth's corners each at their own height. Roll and pitch are damped springs
  (updated in `drawBoat`, per boat, guests too) pulled toward the swell (× `BOAT_SEA_MOTION`), a heel to leeward with
  the sail drawing (`BOAT_HEEL` 0.3 rad at full drive with the wind on the beam), a lean out of a turn, the bow lifting
  as she gathers way and dipping as she slows or surfs; knocks (`B.rock`) shake her. (The old look was a flat 2D drawing
  squeezed and skewed by the swell.)
  **The helmsman**: a black silhouette seen from above (shoulders and head) sits aft on the starboard side of the
  tiller, his arm on its end, so he follows the helm (drawn in `drawBoat`, on every boat).
  **Bow foam**: a small cushion of ragged white lumps at the stem that boil and flicker (in `drawBoat`, under the hull),
  and spray (`bowSpray`, updated with the wake, drawn in its layer): white bits of random size peel off both sides of
  the stem, flung outward, more and bigger with speed; the water stays put, so they fall astern as she sails on, grow,
  then break into a few specks and fade (none below ~6% of top speed, none when moored).
  The boat's square sail is drawn `SAIL_SIZE` (1.3) times the old size, its cloth a dotted grey `SAIL_TONE` (0.72; 1 =
  paper), darker when slack or reefed. At anchor (and moored) the cloth is drawn gathered up to the yard (`boat.furl`,
  eased; a look only: the sail stays set as far as the physics goes), and it spreads again as the anchor comes up.
  **Two sails** (`SPARE_SAIL` in Tuning): **she sets out with the Marconi sail rigged** (`START_RIG` 'marconi'; the square and the lateen in the storehouse, `START_STORED_SAILS` ['square', 'lateen']; before that the square; for a while she set out with none, `START_RIG` null; with
  null, `boat.rig` null: the wind gives her nothing, `speedFactor` is 0, no mast is drawn either; she goes on the
  oars) and **the other sail waits in the home storehouse** (`START_STORED_SAILS` ['lateen'] in Tuning: `homeStore.sails` at the start and at `resetStore`; it takes no slot until it's taken aboard there; with [] it rides in the hold as before): every sail not rigged takes one of the `HOLD_MAX` slots (`sailsInHold`, `spareSlots`, counted in
  `slotsUsed` and at the market in `mkSlotsAfter`), first in the Cargo grid, a tappable slot with its own icon in
  `ITEM_ICONS` (`spareHTML(rig)`); a tap on one rigs it (`swapSail(rig)`: toast "… rigged", a thunk and a buzz, the
  new sail bent on furled and spreading) and the one she carried (if any) goes into the hold in its place. Each sail has its own speed curve, in Tuning
  (`SAIL_POLAR_SQUARE`, `SAIL_POLAR_LATEEN`: [degrees off the wind, share of top speed]; `POLARS` picks by `boat.rig`):
  **(Enrico: all three curves were then raised ×1.3 at 20–50° off the wind and ×1.5 at 70–110°; the numbers below are
  from before that, see Tuning for the current ones; the wind card and the Sails editor now draw top speed as a ring of
  radius 30 instead of 40, so curves up to ~1.8× fit, and the editor's sliders go to 2.)** **(Then: wind from astern as good as on the beam: every curve flat at its best beam value from 90° to 180°, square 1.575, lateen 1.65, Marconi 1.74; `SQUARE_RUN_BONUS` 0.)** **(Then (Enrico: nothing over 100%): every curve divided by the best, 1.74, so the Marconi tops out at exactly 1 from 90° to 180° (square 0.905, lateen 0.948), `WIND_BOOST` × 1.74 so the speeds are unchanged; `speedFactor` clamps at 1; the diagrams draw 100% at radius 40 again, the editor's sliders go to 1.)** **(Then the Marconi's curve: 100% everywhere but within 15° of the wind, `[[0,0],[5,0.4],[10,0.8],[15,1],[180,1]]`, so she can sail close to it.)**
  made **starker than real life** so each sail forces its own way of sailing: the **square** one is for the open sea
  with the wind aft of the beam, and since Enrico asked **good on the beam too** (70° 0.6, 90° 0.95, 110° 1.05; was 0.12 / 0.55 / 0.97; 130° 1.12, 150° 1.13, 170° 1.04, 180° 1.03, plus `SQUARE_RUN_BONUS` 0.25 running downwind: `downwindBonus` is the square
  sail's only) and nearly dead on the wind (35° 0.02, 50° 0.15); the **lateen**
  is for the wind on the beam (50° 0.90, 70° 1.06, beam 1.10, 110° 1.02) and can point up (35° 0.60, 20° 0.22); a
  rounder curve aft of the beam, falling off gently to 0.55 dead downwind (130° 0.88, 150° 0.72, 170° 0.60): pick the sail by the course to the next port. The wind card
  draws the curves with the square's run bonus (radius 40, room for 1.25×).
  **Beyond the curves** (Tuning, each `{square, lateen}`, 1 with no sail; `rigK(tbl)`): the square is the open sea's sail,
  the lateen the islands'. (1) **The wind where she is** (`updateLocalWind`, every frame: `boat.windMul`, `boat.windOff`,
  used for her angle off the wind and the drive as `localWind` / `localStrength`): on open sea steady and
  `OPEN_WIND_BONUS` (0.12) fresher; among the islands (`archipelago`) gusts and lulls every `GUST_EVERY` (3.5 s ±40%,
  +`GUST_RISE` 0.3 / −`GUST_DROP` 0.45) and veering ±`GUST_SHIFT` (35°); in the lee of land within `LEE_DIST` (140 px)
  upwind it dropped by up to `LEE_DROP` (now 0, Enrico: off; was 0.6). (2) **Retrim** (`boat.trimA` follows her angle off the wind at
  `RIG_RETRIM` 0.4 / 3.5 a second; the drive × max(`RETRIM_FLOOR` 0.3, 1 − mis-trim/`RETRIM_SPAN` 60°·0.7)): after a 60°
  shift the square needs ~5 s to be back to 90%, the lateen ~0.5 s; sharp turns cost the square too. (3) **The
  lateen's tack**: while its yard swings across (`boat.swingAcross`) the drive is × `LATEEN_TACK_DRIVE` (0.35), and on its
  bad tack (wind from port, `sailSide` < 0, 'a la mala') × `LATEEN_MALA` (0.85). (4) **Handling**: turning × `RIG_TURN`
  (1.3 / 1.25; the square's was 0.8), gathering way × `RIG_ACCEL` (0.7 / 1.4). **The current** (`CURRENT_DRIFT` 18 px/s (was 7; about a third of her top speed) × the local breeze, `boat.dfx/dfy`, added to her
  motion like the leeway): the wind carries her downwind whatever the sail does, so she must steer to make up for it; eased
  in and out (`boat.driftK`), none for `CURRENT_CALM_T` (5 s, Enrico) after casting off from a pier (`boat.calmT`), none moored, in a whirlpool, while fishing under way (at anchor it acts, held by the line) or within `CURRENT_SHORE` of any land (`onLand`; now 1, Enrico: it carries her right up to the shore; was 90 px, then 0). **Made visible** by the sea's wavelets (`drawSea`): they drift downwind at max(14, 1.1 × `CURRENT_DRIFT`) × the breeze, darker (`WAVELET_BOLD` 1.5) and thicker (1.7). (Foam bits with dotted trails, `CURRENT_FLECKS`, were tried and dropped: they read as arrows.) (5) **Leeway** (`boat.lwx/lwy`, added to her motion): to
  leeward, × `RIG_LEEWAY` (0.35 / 0.08) × her speed, full close-hauled (≤50° off), none from 130°. (6) **Big waves**:
  surfing push and length × `RIG_SURF` (1.35 / 0.7, `boat.surfK`), damage × `RIG_WAVE_HIT` (0.6 / 1.4), the slew round
  × `RIG_BROACH` (0.6 / 2.2). Measured (sail-only target): open sea, square at 150° ~51 px/s, lateen at 70° ~55; among
  the islands both drop (gusts, lulls, lee) and the square most. The lateen is drawn by
  `drawLateenSail` (`LATEEN_SIZE` 0.6 in Tuning, on top of `SAIL_SIZE`): a long slanted yard on a short mast near the bow, the triangle of cloth trailing aft, eased out
  to leeward about half the wind's angle off the bow (`boat.boomSigned`), bellied to leeward, a sheet to the stern
  quarter; it furls along the yard at anchor.
  **The Marconi sail** (Enrico; a third rig, `'marconi'`, `TEXT.sails.marconi`, icon `ITEM_ICONS['Marconi sail']`; it waits
  in the home storehouse with the others, `START_STORED_SAILS`): the modern Bermuda rig, a tall triangle up the mast
  (`MAST_H` × 1.15 × `MARCONI_SIZE`) with its foot on a boom (18 px × `SAIL_SIZE` × `MARCONI_SIZE`; `MARCONI_SIZE` 1.2, was 1), drawn by `drawMarconiSail` (the
  leech and foot bellied to leeward, two battens; a version drawn as a solid surface of bellied strips was tried and undone by Enrico; a mainsheet to the stern; furled, the head comes down to the boom).
  Its curve `SAIL_POLAR_MARCONI` (Enrico, after Wind Waker's sail): the best with the wind on the beam (70° 1.10, 90° 1.16, 110° 1.12), still decent running (150° 0.94, 180° 0.86), close-hauled 35° 0.82, 50° 0.98 (before: best close-hauled, 180° 0.5); each `RIG_*` has a `marconi` value (turn 1.35, accel 1.2, retrim 2.5, leeway
  0.05, surf 0.8, wave hit 1.1, broach 1.4). The boom is eased out with the wind (`faceTarget`: 0.12 rad close-hauled up to 90°, square across her, running; the cloth's belly is pushed across the boom, so forward when squared out),
  but it has no bad tack and no slow swing across (`LATEEN_MALA`, `LATEEN_TACK_DRIVE`, `LATEEN_SWING` are the
  lateen's only). The Sails editor on the first screen lists every rig in `POLARS` (the others' curves dashed).
  **The yard only sways a little** (`SAIL_SWING_MAX` 0.35 rad, Tuning): the square sail's yard is braced at most that far off
  square, the lateen's eased out at most 0.12 + that past its rest, plus a faint flutter; it doesn't follow the wind round
  (a look only: the drive is the polar's), so the player turns the boat to the wind.
  (Wind lines on the sail were tried several ways, fixed streamlines, faint squiggles, short curls along both faces after a sketch, and dropped: they didn't work.) The sail (yard and belly, `boomSigned`, `sailPower`) follows a change of wind or course over `SAIL_TRIM_TIME` (2 s, Tuning; a look only, the drive's own retrim is `RIG_RETRIM`). **The cloth swells much more near its best** (`SAIL_INFLATE` per sail, Tuning: 1 for all three (Enrico; it was 1.2 / 3, then halved); each sail's belly × up to 1 + that, eased in from `SAIL_INFLATE_FROM` 0.55 of top drive to full; `sailInflate(p, rig)`). Changing tack, the heavy yard swings across slowly (`LATEEN_SWING` in
  Tuning, 0.9 against the usual trim rate of 3; `boat.swingAcross` until it's settled on the new side). A new voyage
  starts with `START_RIG` again.
  **Wind card** (the logbook's second spread, right page, facing the chart; `windHTML`, texts in `TEXT.sails`): a polar diagram in ink,
  the wind blowing down from the top (an arrow): the filled curve is the share of top speed the sail she carries gives
  on each heading (its `SAIL_POLAR_*`; none with no sail rigged: "No sail: the oars"), a dashed curve for each sail in the hold, a little boat in the middle (paper hull, two thwarts, mast;
  rotated to her heading) with a dotted line on from her bow to a dot where her heading meets the curve; under it "Square sail: 47%" (that share, `speedFactor` at her angle off the wind) and the breeze
  (`windStrength`). It follows her heading live while the book is open on it (`windCardKey`, refreshed in
  `refreshList`, only when the rounded angle, the sail or the breeze changes).
  (Oar handles on the screen's sides, dragged down in time, were tried after a sketch and dropped: they didn't work
  well; the round button below is back.)
  **The crank drives the wheels directly** (Enrico; `CRANK_DIRECT` true in Tuning, `updateCrankDirect`; texts
  `TEXT.oars.crankDirect`): no spring to charge, no lock, no spring-back, no charge bar (`#sp-meter` hidden): while the
  crank is turned clockwise the paddle wheels push her, `oarSpin` easing (`CRANK_EASE` 3.75, was 2.5) toward the cranking speed
  over `CRANK_FULL_RATE` (5 rad/s; a turn a second is 6.3) and `boat.rowV` = `SPRING_SPEED` × `oarSpin`; her speed catches up with it at `CRANK_BITE` (5.25, was the oars' 3.5) (Enrico: crank +50% and top speed reached 50% sooner); stop cranking
  and they let go; not at anchor, moored or in a whirlpool; the gear still ticks and grinds; the ring on the plate shows
  the push; Enter/Space on the crank drives them a second. With `CRANK_DIRECT` false the wound spring below is back.
  **Its size and touch zone** (Enrico: more room): `#crank` is now a touch zone in the bottom right corner (130 × 100 px,
  more if the crank is bigger) and the SVG inside it is the crank, sized by `layoutCrank` (on showing, on resize and once
  a second while shown): as big as the corner allows without its circle reaching the wheel's grip (84 × `WH_S` round
  the wheel's middle, + 6 px), from 84 px (its old size, never smaller) up to `CRANK_MAX` (124; ~84 on a 360 px wide
  phone, ~98 at 412); the sling moves up above it if needed. A touch in the zone that falls on the wheel's grip is handed
  to the wheel (`inWheelGrip`, `wheelDown`, the wheel's pointerdown handler); `crankAngle` measures from the SVG's middle.
  **The spring and the crank** (`SPRING_PADDLES` in Tuning, on; false = the old rhythmic oar button below): the
  paddle wheels run off a wound spring (`spring` 0..1). The crank (`#crank`, 84 px (was 132; viewBox ±36 now that the hint arrow above it is gone), in the bottom right corner mirroring the logbook bottom left (same centre, z-index over the wheel's canvas), shown while playing (at anchor too: it can be wound there; not while tied up at a pier), hidden at the market and while someone talks; a winding in progress is let go and springs back: a toothed gear
  (16 teeth, a dotted pattern fill `#crank-dots`) turning with the arm, a hatched plate with three rivets, an arm with a
  big knob that turns by as much as the finger turns round the centre (it doesn't jump to where the finger lands; `crankA`, 0 = pointing up, reset to 0 when wound full and when it has sprung back), and, inside the plate under the arm, a dotted track and a ring (r 19.5 in the viewBox, between the turning gear
  group and the turning arm group, both `.rot`, so it stays still) that fills with the charge (it used to run all round
  the crank, r 42); the plate inked when full, the ring then in paper): a finger on it turned **clockwise** winds the spring (`windSpring`:
  `SPRING_TURNS` 1 full turn in one go fills it (`windProg`, shown on the ring while winding; it only counts once complete: let go before and the arm springs back anticlockwise like an alarm clock's key (`crankBack`, at `CRANK_BACK_SPEED` 12 rad/s, quicker the more it was wound, a light ratchet tick a tooth and a heavier clack when home, both pitched down to `CRANK_BACK_PITCH` 0.6 so they're less tinny), the ring emptying with it; grabbing it on the way catches it where it is; nothing charged or locked; Enter/Space winds a whole turn at once); turning back does nothing, a ratchet; the gears rattle, `Sfx.ratchet` (one `chainLink`
  at the anchor chain's original pitch, loudness `CRANK_VOL`; queued at least `CRANK_TICK_GAP` (22 ms) apart so a finger's uneven jumps come out as an even run; winding by hand adds weight under each click, `CRANK_WEIGHT`: a low sine thud 165→100 Hz (120→70 on the quarter step) and a low-passed knock, pitched up to ×1.4 as the spring tightens (`windProg`); the spring-back keeps the bare click; the first click comes ~3° after the finger starts (`crankTick` starts a tooth less 0.06 rad), and under the clicks a continuous **grind** of the gears while it's turned by hand (`Sfx.grind`, made in `init`: looped noise low-passed twice at 420 Hz and band-passed at 140–250 Hz, swelling with a triangle at the teeth's rate (5–18 Hz) and wobbling at 2.7 Hz like an uneven gear; a square flutter at 30–100 Hz over brighter noise was tried first and sounded like a chainsaw; level from the crank's speed `crankSpeed`, eased from `crankMove`, attack 12 ms, a little higher the faster and the tighter the spring; loudness `CRANK_GRIND` 0.5; silent when the hand stops, lets go, or the crank is locked); the anchor chain itself now plays an octave lower), once a tooth, with a heavier, lower step and a buzz every
  quarter turn; `Sfx.oarHit` and a buzz when it's full, and then the crank **locks** (`crankLocked`, class `locked`: arm and gear faded, no input, no sound) until the spring has run right down to 0, a cooldown). While it holds a charge
  and she isn't at anchor, moored or in a whirlpool, and the sail alone gives her less than `SPRING_SPEED` (58.8 px/s; was 39.2, before that 19.6, 14),
  the wheels drive her on their own: `oarSpin` eases to 1, `boat.rowV` = `SPRING_SPEED` × `oarSpin` (a steady push, no
  surges or kicks), and the spring runs down over `SPRING_TIME` (15 s; was 30) of driving; otherwise it rests. `updateSpring`
  (called by `updateOarCtl`) also turns the wheels (`oarRate`, 1.4 × `OAR_RATE` × `SPRING_SPEED`/14); the steady churn (`Sfx.rowBed`) is
  silent in this mode: instead `drawBoat` plays `Sfx.paddle` (a low lowpassed splash and a 105→62 Hz thud, loudness
  `PADDLE_VOL` 2.03 × `oarSpin` (was 1.56, 1.3, 1.8, 3.6); made softer and lower: attacks 35 / 25 ms, the splash low-passed 340→120 Hz, the thud 75→48 Hz) every other paddle that comes round (four a turn of `B.wheelA`; it was eight), so the sound follows the wheels; freewheeling under sail (no spring drive, her speed > 3 px/s, and not while the crank is being turned, so its clicks always sound the same) the same splash plays at half the volume, same pitch (`PADDLE_FREE_VOL` 0.5 × `PADDLE_VOL`, `PADDLE_FREE_PITCH` 1, Tuning; it was 0.22 × a fade-in with her speed and 0.7 pitch, too faint to hear);
  **A steady churn was tried instead** (`PADDLE_BED`, now **false**: Enrico wanted the pat-pat back, the wash sounded like waves; the 'weird tocs' he meant were probably the steering wheel's): `Sfx.paddleBed(level, sf)`, a looped pink-noise layer band-passed ~420–800 Hz (`padL`, kind `paddles`), wired straight to the master (through the ambience bus, × `AMB_LEVEL` 0.1, it couldn't be heard), its level set every frame from `drawBoat` (`oarSpin` while cranked, × `PADDLE_FREE_VOL` freewheeling, 0 moored), no beat in it; loudness `PADDLE_BED_VOL` (2; was 1). The crank's sounds are quietened through `SOUND_VOL.crank` 0.12 (Enrico; was 1, then 0.5, 0.25).
  when the spring runs down `Sfx.springOff` (the gear's last links slowing, a slack clunk). A new voyage starts with it empty.
  **The slingshot is an item in the Cargo** (Enrico; `SLING_ITEM`, `SLING_START_EQUIPPED` in Tuning, `slingEquipped`, texts `TEXT.oars.slingItem/slingOn/slingOff`, icon `ITEM_ICONS.Slingshot`: a Y fork): one slot (in `slotsUsed` and `mkSlotsAfter`), right after the sails, outlined while equipped; a tap (`data-sling`) equips or stows it with a toast. Stowed, `#sling` is hidden and the bow cannon isn't drawn. A new voyage equips it again.
  **The slingshot** (`SLING_ON`, `#sling`, section in the code before `updateSpring`; text `TEXT.oars.sling`): a wooden
  Y fork on the right, above the crank (64×80, `bottom` 100 px; it was 150 tall), its bands (ink over a paper edge, so they read over the
  wood) from the prongs' tips to a dotted pouch with a stone; dragging the pouch down stretches them (`slingPull` 0..1 over
  `SLING_MAX` 48 drawing units; a tick and a buzz each quarter); **once the pull reaches `SLING_FIRE_PULL` (0.7) it shoots by itself** (let go before and the pouch springs back, nothing shot; Enter/Space shoots at once); the pull no longer sets the distance. **A shot is a cone** (Enrico): `shootStone` throws `SLING_PELLETS` (3; was 6 scattered at random) smaller stones (3.4 px) into a cone ahead of the bow, `SLING_CONE_DEG` (50°) wide: one straight ahead, one left and one right, the side ones at `SLING_SIDE` (0.8) of the half-cone, so inside it (evenly fanned for other counts), all at `SLING_DIST` (60 px) from the muzzle (it was a random distance each, which made the fan look random), each landing point carried on by the boat's own way × the flight time (`carry`), so a shot doesn't seem to veer behind her (`slingPoint(off, d)`; the preview is a band ±10 px round `SLING_DIST`), one charge a shot; a shot hits a creature at most once (`shot.zora` / `shot.shark`), one splash sound, a smaller splash each (`sp.s` 0.6); a net is one throw to the cone's middle, `SLING_NET_DIST` (55 px). **While pulling** the cone (or the net's ring, `NET_REACH`) shows on the sea, filled faintly and dashed (paper under ink), firmer as the pull nears the shot (drawn in `drawStones`). (Before: one stone straight ahead, as far as the pull, with a dashed ring at its landing spot; a sideways aim, thumb left/right ±10°, was tried and dropped); **impact**: where a stone hits the water, a burst of twelve paper-and-ink streaks and a flash of foam (first 0.4 s) and a wide dashed ring of churned foam spreading out, on top of the old splash (`stoneSplash`, in `drawStones`), flying 0.45–0.95 s in an
  arc (`stones`, drawn by `drawStones` with a shadow on the water), a thunk and a buzz; it lands with a big splash, a crown of paper lumps thrown up, ten drops arcing out and
  falling back, two wide rings, 1.3 s (`stoneSplash`, `Sfx.splash` + a thunk) or a clack on a shore; one within `SLING_SCARE_R` (60) of the shark sends it off
  (`mode` 'flee', popup `TEXT.popups.sharkScared`). The pouch is empty for `SLING_RELOAD` (0.9 s). Hidden at the market,
  while someone talks and while the fishing bar is up.
  **Steam** (`STEAM_ON`, see-through at `STEAM_ALPHA` 0.45, puffs living `STEAM_LIFE` 0.55 × as long, so a shorter plume, `STEAM_RATE` 9 puffs/s × `oarSpin` while the spring drives, `STEAM_IDLE` 0.18 of that and
  `STEAM_LIGHT` 0.45 the size/whiteness while she moves (> 3 px/s) with the wheels only freewheeling; none moored or
  still): a short dark funnel amidships (x −4, `FB` to `FB`+7, in `drawBoat`, every boat) and puffs from its top
  (`steam`, updated with the bow spray, drawn by `drawSteam` right after the boat): each rises (`z`, shown as a shift up
  the screen × `BOAT_TILT`), swells (×4.5) and streams off downwind (`STEAM_WIND` 40 px/s at full breeze, was 14; taking
  the wind more as it rises clear, 0.35 → 1 over its first ~0.4 s); the air stays put, so she leaves them astern. Drawn as
  cartoon clouds: the young puffs all stroked in ink then filled with paper, so they merge into one outlined plume (soft
  greys vanished in the dither); old ones break into dotted grey wisps.
  **Paddle wheels, not oars** (pedalò style; in `drawBoat`, every boat): two upright wheels, one a side amidships
  (axle across her at the gunwale, `R` 7, eight flat paddles drawn as quads through `P`, only what's above the water,
  both rims and the hub), turned by the pedalling (`oarRate` × 2π: one turn a stroke of the oar button) or, under sail, freewheeling with the water going by (her speed / R × 0.9), whichever is quicker (`B.wheelA`); turning, each wheel also turns with its side's water (`B.spinA` from `B.turnRate` × half her beam, + on one side, − on the other), so spun on the spot they turn opposite ways;
  while pedalling a little foam churns astern of each wheel. The oars are no longer drawn; the rowing logic, sounds and
  the button are unchanged (their names still say 'oar').
  **Oars: rowed by hand, in rhythm** (like grinding berries in Pokémon Emerald; `MANUAL_OARS` in Tuning; false brings
  back the old automatic oars below): a round **oar button** on the right (`#oar-ctl`, above the fair-wind medallion;
  hidden when moored or at the market): a paper disc with a pointer (a triangle on a dashed ring) that turns once a
  stroke, under a **fixed mark** (an ink triangle above it). The first press sets her rowing slowly (power `oarSpin` =
  `OAR_START` 0.2, an ordinary stroke sound) and the pointer sets off from the mark; it goes round at one **steady beat**, `OAR_RATE`
  0.624 turns a second (20% quicker than the old 0.52) whatever the power (`oarCycle`, `oarRate`; calm, so there's time to look at the sea too), easing
  in as she starts rowing and winding down to a halt when she stops (`OAR_RATE_EASE`). Each time it comes back up to the mark is the moment to press: the disc **swells** as it nears (`OAR_WARN` =
  0.2 of a turn, class `ready`) and **goes ink for the whole window** to press (class `now`, pressed or not: a cue to
  catch from the corner of the eye), and at that same instant a dry wooden **clunk** of the oar in its thole sounds
  (`Sfx.oarCue`: noise only, a band at 520 Hz and a click at 2200 Hz, no pitch that moves; loudness `OAR_CUE_VOL` in Tuning), so it can be rowed by ear: hear the clunk, press. A press **on time** (within `OAR_WINDOW` = 0.13 of a turn either side) adds
  `OAR_GOOD` (0.22, less near full), a little pop (class `hit`), a **kick** of extra way (`oarKick` = `OAR_KICK` 20 px/s, half of it added to her speed at once, a
  jolt, the rest carried by the oars and fading at `OAR_KICK_FADE` 1.3 a second: a long glide), a **hard catch** of the blade (`Sfx.oarHit`: a short splash of noise 1400→600 Hz and a dull
  thump low-passed at 260 Hz; loudness × `OAR_HIT_VOL`; the pitched tocks and blips before it sounded like drops), a firm buzz and a **powerful stroke** sound
  (`Sfx.oar(k, true)`: a fuller, brighter swish); **too early or too late** only `OAR_MISS` (0.04), a light
  buzz and an **ordinary stroke** (softer, never a "wrong" sound); one press a turn counts (`oarPressedTurn`). A mark
  passed with no press keeps only `OAR_SKIP` (0.65) of the power (`oarSkipped`; no sound); below 0.06 she stops; plus
  a slow steady drain (`OAR_SPIN_FADE` = 0.05 a second). In rhythm the power climbs to full in ~8 strokes (peaks of
  ~15 px/s); off rhythm she crawls at ~2. Her way is `OAR_MAX` (14 px/s) × power on average (+ the kick), `boat.rowV`, **in
  surges**: the pull, the first half of each turn as the blades sweep aft, drives her on and the recovery lets her
  coast: × (1 − `OAR_SURGE` + `OAR_SURGE`·π·max(0, sin 2π·phase)), `OAR_SURGE` = 0.5; the oars bite quickly (rate
  3.5); wherever she points, even head to wind; it counts only when it's more than the sail gives (`targetSpeed` =
  max(sail, `rowV`)); at anchor or moored the power is 0. `Sfx.oar`: no gloop (the falling sine was dropped as too liquid): a short, dry
  swish of band-passed noise sweeping down (1100→550 Hz; 1500→700 and a little louder for a powerful stroke). **Under the strokes** a steady, low churn of water while the oars are out
  (`Sfx.rowBed`, on the ambience bus, `rowL`): **pink** noise band-passed ~480 Hz (Q 0.9), the 'pad' that sounds like water rushing past the blades;
  quiet on the recovery and swelling on each pull (the first half of the turn), brighter as she picks up way (a brown
  low-passed churn was tried in its place and lost the water; drips as the blades came out were tried
  and dropped: they sounded like a bird); loudness `OAR_BED_VOL` in Tuning, × the oars out (`boat.oarK`) × (0.4 + 0.6 × power). Enter/Space on the button press it too. On the boat the oars come out while
  there's power, the blades sweep with the cycle (`oarPh`: forward at the catch, aft at the finish) with a splash
  ring mid-pull (rowing, the stroke never flips as the helm crosses the middle). The stroke never jumps or freezes: when
  she stops rowing the beat winds down to a halt as the oars come in, and a press while they're
  still out carries on from where the blades are (no reset to the mark). **No rowing when the sail drives her
  fast**: once the sail alone would give her more than `OAR_LOCK_SPEED` (16 px/s, `boat.sailV`; free again below 0.8 ×)
  the oars are shipped (power 0, they come in) and the button is greyed and dashed, untouchable (class `locked`,
  label `TEXT.oars.locked`); rowing is for slow going, e.g. close to the wind. Turning is `ROW_TURN_MULT` × quicker while rowing (`boat.rowing`). With manual oars the sail is never
  brailed up.
  **No sail badge** (removed: the sail is always set; sails are swapped from the Cargo; `boat.sailFurled` stays false).
  **Sail: automatic** (no button; the old switch `#sail` / `drawSail` is hidden and unused, the halyard rope before it is
  gone). The sail is up by default. When she's slower than `ROW_ENTER` and the wind can't drive her past it either
  (head to wind, or nearly), after `ROW_DELAY` the sail is brailed up and the oars come out (`sailLevel` = `SAIL_MIN`:
  rowing pace `ROW_SPEED`, turning `ROW_TURN_MULT` × quicker); once the sail could give more than `ROW_EXIT` it's set
  again and the oars come in. Never because of the anchor: while it's down (or going down) the sail stays up and the oars
  in; weighing it head to wind, the oars take her. Turning is easier in general (`TURN_RATE` = 1.2; was 0.6, doubled by Enrico); on the paddles × `ROW_TURN_MULT` (1.5; was 2, too fast after the doubling). To stop on a fish
  bank, drop anchor (the nets go over after 0.25 s; their animation: `NET_DROP` 0.9 s, `NET_HAUL` 0.6 s in Tuning, half a second quicker than 1.4 / 1.1).
  The boat gathers way (`BOAT_ACCEL` = 1.05/1.2 now, Enrico: +50% from 0.7/1.2; once 0.4/1.2: the speed approaches its target at that rate, so it was divided by 1.2 when the top speed went up 20%, keeping the same push in px/s²; slowing down unchanged).
  Top speed is kept modest (`WIND_BOOST` = 0.768, cut to 80% of 0.96 by Enrico, ~42 px/s dead downwind in full wind; running dead downwind adds only up to +10%, `downwindBonus`).
  Oars never come out because of the anchor (nor while getting under way after weighing it).
  The **logbook** button (bottom left corner, under the compass) is just the book, no round knob: a 76 px icon
  (`LOG_PX`) drawn like the wheel (greys, then dithered: dark leather, spine bands, metal corners, strap; drawn in 56
  units and scaled; `drawLogbookIcon`) with a thin paper halo; the cover is plain (no emblem). Its cover swings open to an open-book icon.
  When a course is first crossed off (its first dish bought), the book shimmers (a glint across the cover and a
  wiggle, class `news`) until the logbook is opened; there the new line is drawn across live (`freshCourses`). Its panel is an open book
  that arrives in two steps: the shut book slides down centred (cover up), then the front cover swings open on the
  spine (`.leaf`, its inside is the left page) as the book re-centres; closing reverses it (`toggleList`). The book: stitched leather cover with metal corners (`#book-corner`), the
  day's **order** on the left page ("Tonight's order", the day, one line per item, crossed off once delivered, with
  "got/n" while partly delivered, and a note: due by 19:00 / all delivered / dinner served; `freshLines` animates a line
  crossed off since the book was last opened), a crease, and the **Cargo** on the
  right page (`holdHTML`: purse, every fish as a small icon, then every dish aboard and gift as an icon only, name on
  hover; the book grows to fit). Each dish and gift has its own 24×24 ink icon (`ITEM_ICONS`, `itemIcon(name)`), used at the market stall too.
  **The book's size is fixed** (Enrico): `#shoplist` `height:min(390px, calc(var(--fh) − 96px))` (was 480, then
  lowered; it may cover the boat); the crease is 10 px with faint dots and a 45% hairline, and on the map's spread only 4 px
  with a 25% hairline and no padding beside it (the middle squares show); the page turn's spine follows its width, the pages fill it (`.pages` flex 1, `.page` overflow hidden). **Four spreads** now
  (`elList.dataset.spread` = `logSpread`, CSS `#shoplist[data-spread="n"]`; the old `on-map` / `on-base` classes are
  gone): **0, pages 1–2: the map** (the room map with its chart), one square drawing across both pages, its left half on
  the left page and its right half on the right one either side of the crease (`.map-half` > `.map-full` 200% wide; the
  right page holds a copy, `#rooms-r` / `#rooms-chart-r`, kept in step by `syncRoomsCopy`, `paintRoomsChart` and
  `placeRoomDot`), as big as the pages allow (`layoutMap`: the half is min(page width, (page height − 26)/2)),
  "You are in …" under it (`MAP_RES` 480 now); **1, pages 3–4: the cargo** (page 3 `#shoplist-body`: the day, the Cargo
  with bigger slots, `repeat(3, minmax(0, 1fr))` up to 180 px; page 4 `#hold-page`: the keepsakes, `holdGoodsHTML`,
  heading `TEXT.logbook.keepsakes`, nothing until there's a gift or the fair wind; its own click handler for the fair
  wind); **2: the wind card** (right page); **3: home's look**. The compass's `#cmp-slot` stays, hidden. The smoke
  test turns to the cargo with `__d.toSpread(1)`. (Older notes below describe three spreads.)
  **Three spreads** (before): a sideways swipe across the open book turns the page (left = forward: the list and cargo, the
  **sea chart**, then **home's look**; right = back; `turnPage`, `logSpread` 0..2): a sheet swings over on the spine (copies of the pages, `snapPage`), with
  `Sfx.pageTurn()` and a buzz; the book remembers the spread it was left on and opens there. The second spread is the
  **wind card** alone on its right page (`renderMap` now only fills it; its left page is empty: the sea chart that was
  there is gone, the chart is under the map of squares on the first spread).
  **Home's look** (third spread, class `on-base`; `renderBase`, texts in `TEXT.base`): the left page has a title, a
  hint and three buttons, each a little ink drawing (`BASE_ICONS`: hut, walled court with a tower, palace with two
  towers and a flag) and its name, the chosen one inked solid; the right page a preview of home as it would look
  (`drawBasePreview`: home's water and land drawn into a 150 px canvas, then dithered like the widgets) with its
  name. A tap switches home itself (`baseLevel`, `rebakeHome`), with a thunk and a buzz.
  Opening/closing it plays `Sfx.book(open)`: paper flutter, and the cover's thump on closing. The list also shows the day of the voyage
  (`dayNo`, +1 at each dawn). A tiny faint frame-rate counter (`#fps`, refreshed twice a second while the logbook is open) sits on the
  paper, in the bottom right corner of the right page. Keyboard: arrows, Space = anchor.
- **Hearts** (Enrico, like Zelda's): `MAX_HEALTH` 30 hull points (was 100) = 3 hearts of `HEART` 10; `#hearts` in
  `#hp-meter` (`renderHearts`: an SVG heart each, full, half (its left half drawn as a path of its own: a clip-path half showed as full on Enrico's phone) or empty, in currentColor; they blink on the last
  heart, class `low`); popups show hearts (`heartsText`: "½♥", "1♥", "1½♥", ♥ forced to text). Damages in hull points
  (Tuning): `HIT_DAMAGE` 5 (any knock on a shore, rock or solid thing, whatever the speed; was up to 25 of 100),
  `SHARK_DAMAGE` 5, `ZORA_DAMAGE` 10, boiling water `BOIL_DAMAGE` 5 every `BOIL_EVERY` 3 s (was 4 a second; ticks
  after `BOIL_DELAY`), `STORM_DAMAGE` 20, `WHIRL_DAMAGE` 30 (a whirlpool sinks a full hull), big waves in half hearts;
  repairs `FISH_HEAL` 5 a patch. **Drawn whirlpools orbit** a little circle about their place (`WHIRL_ORBIT_R` 40 px,
  `WHIRL_ORBIT_T` 22 s a round, random way and phase; `cx`/`cy` the drawn place) on top of their swirl.
- **Hull bar** (now the hearts above) (`#status`, `#hp-meter`): always shown top left while she sails (hidden at the market and in a talk); under it the **paddles' charge** (`#sp-meter`, `TEXT.hud.spring`, the crank's `spring` 0..100, written only when it changes, `lastSp`);
  it was shown only for a few seconds after damage. The fair-wind badge `#boon` sits under it.
- **Hazards:** rocks (the faraglioni, tall rock columns off the cliffs, were removed; **spacing**, Tuning, world: two rocks, or a rock and the shore, either touch or have at
  least `ROCK_GAP` 64 px of water between them, about twice the boat's length, so she never gets stuck in a slot:
  `tooTight`, `shoreTight` in `tryRock`; this left ~555
  rocks instead of ~760 and no tight pairs instead of ~930. **Sizes** vary: `rockSize`, a share `ROCK_BIG` 0.4 drawn
  bigger, up to `ROCK_BIG_MAX` 2.2 ×), whirlpools (pull toward the eye `WHIRL_PULL` 44 px/s at the core's edge, doubled from 22; appear/disappear/wander; outer ring 120–155 px × `WHIRL_OUTER` (2: doubled), the core 30–40; from day 1, `WHIRL_FROM_DAY` = 1; **they creep after her** while she's within `WHIRL_FOLLOW` (2) × their radius, at `WHIRL_FOLLOW_SPEED` (7 px/s), never out of open water (`whirlWaterOK`); **once one catches her** in its core it's set to fade out (`phase` 'out', held until she's flung); drawn as flowing water (`drawWhirlpool`): `WP_ARMS` broad pale arms winding in and curved foam streaks along a tighter spiral (C 1.6), each a smooth curve in three segments swelling in the middle, wobbling a little; **slingshot**:
  running round a whirlpool's outer ring with its swirl, heading within ~37° of the way it turns (`WHIRL_FLING_COS`),
  she gains speed, `WHIRL_FLING` px/s² × how well she follows it × how deep in she is (0.35 at the rim → 1 at the core),
  up to `WHIRL_FLING_MAX` above her normal speed, fading once she's out; once a pass a whoosh, a buzz and a "flung!"
  popup (`boat.flingW`); the swirl's way round in the physics (`tx`, `ty`, and the drift) matches the drawn foam
  spiralling in (it was flipped: the fling worked going against the drawn swirl); the pull toward the eye still works, so going deeper is a gamble), rollers (big waves: within ~66° of their travel = surf boost (`SURF_COS`), otherwise they hurt). How often: every
  ~2–6 s (`ROLLER_RATE` = 2, twice the old pace; a little rarer near home and among islands, most in open water), at
  most 12 about in open water (8 elsewhere); quieter while the nets are out. **Deep water** (section "Deep water",
  Tuning: `DEEP_SHORE` 70 px from any land, `DEEP_PIER` 280 px from any pier, and out of home waters, `SAFE_R` + 120):
  the only sea where they rise (`rollerAt`: the spot and 120 px ahead of it must be deep) and run (on leaving it,
  40 px ahead, a wave jumps to the last quarter of its life and dies down). It's worked out per `DEEP_CELL` (24 px)
  cell the first time a cell is needed (`deepGrid`, `deepCell`, `deepAt`) and **drawn as a darker sea**
  (`drawDeep`, right after `drawSea`: ink at `DEEP_TINT` 0.13, a pixel a cell stretched smoothly like the fog, redone
  only when the view crosses into another cell), so the player sees where the big waves can come. A quiet hand on
  the waves near the boat (`rollerPace`, eased): one coming up astern (within 220 px, full effect within 140) while she
  runs with it hurries to her pace + `ROLLER_CATCH` (25 px/s, at most 3× its own) and lives a little longer, so it
  catches her and she surfs; one about to hit her badly slows to `ROLLER_SPARE` (0.55) of its pace, time to turn away.
  **Surf waves** (`surfWaves`, `rollerAt`): after `SURF_WAVE_AFTER` (3 s) running downwind (wind at least `DOWNWIND_DEG`
  = 120° round from her bow, the same angle from which `downwindBonus` starts adding speed; moving, not at anchor or
  fishing), each second there's a `SURF_WAVE_CHANCE` (0.3) of a wave of her own: it rises `SURF_WAVE_BACK` (100 px)
  astern, up to `SURF_WAVE_SIDE` (45 px) off to either side (so catching it takes a touch of the helm), already at her
  pace + `ROLLER_CATCH`, living 5.5–6.5 s; one at a time. `rollerPace` then does the rest (it hurries only while she's
  in line with its crest).
- **Storms** (section "Storms"; Tuning `STORM_ON`, `STORM_SHARE` 0.5 of the rain clouds (world), `STORM_EVERY` [6, 14] s,
  `STORM_WARN` 1.2 s, `STORM_AIM` 0.4, `STORM_HIT_R` 26 px, `STORM_DAMAGE` 15, all but `STORM_EVERY` also in the first
  screen's Dangers; text `TEXT.popups.lightning`): a storm cloud (`c.storm`) is darker (its own sprite `spS`, denser:
  core opacity 1) with heavier rain (1.5× drops, a darker shower). `updateStorms` (from `updateAmbientLife`), only for
  storms within ~1100 px: every 6–14 s a bolt is chosen under the shower (kept as an offset from the storm's shadow, so
  it drifts with it), aimed right at her (± 8 px) with `STORM_AIM` if she's under it; for `STORM_WARN` a dashed ring
  (paper in ink) flickers there, tightening; then the bolt (`drawStorms`, after `drawRain`: a jagged paper line in ink
  from under the cloud to the spot, two forks, a splash ring, ~0.5 s), a flash over the screen (`flashT`, paper over
  everything; only when the bolt's spot or its cloud is in view, else the storm is only heard) and `Sfx.thunder(vol, near)` (a crack of high-passed noise when close, then a low rumble in uneven swells
  over ~3 s; kind `thunder` in `SOUND_VOL`, Audio slider "Thunder"), delayed by the distance (d × 1.4 ms, at most
  1.6 s). Within `STORM_HIT_R` of the bolt (not moored) she's hit: damage, flash, shake, rock, buzz, `Sfx.crash`, popup.
- **Creature areas** (Enrico; Tuning `CREATURE_WARN` 3 s, `CREATURE_AREA` 0.2, `CREATURE_AGAIN` 8 s): a shark or a sea
  imp belongs to an **area**, the map square (A1…I9, as in the logbook) she was in when it turned up, grown by
  `CREATURE_AREA` of a square on each side (`creatureArea`, `inArea`, `creatureSpot`: a spot of open water in it at a
  distance from her). Before it shows, the water **ripples for `CREATURE_WARN` s** where it will come up
  (`warnRipples`: three rings spreading, stronger as it nears; the shark's mode 'warn', the imp's phase 'rise'; stones
  pass through ripples). It **never gives up**: it keeps coming as long as she's in its area, and leaves only when she
  sails out of it (or into home waters, or ties up). The last area is remembered (`sharkArea`, `zoraArea`): while she's
  still in it the next one comes for sure (no chance roll) once the cooldown is over (`CREATURE_AGAIN` after one is
  caught in a net). New ones still need `CREATURE_SIDES` and the chance per minute.
- **Sharks** (section "Sharks"; Tuning `SHARK_ON`, `SHARK_CHANCE` 0.6 an encounter per minute at sea out of home
  waters (was 0.25), `SHARK_COOLDOWN` 45 s between encounters (was 90), `SHARK_SPEED` 26 px/s (was 38), `SHARK_DAMAGE` 8,
  `SHARK_BITE_BACK` 2.5 s; texts `TEXT.popups.sharkSeen` / `sharkBite`): one at a time (`shark`, `updateShark`,
  `drawShark`, cleared by `resetShark` on a new voyage). It comes up 140–220 px from her after the ripples, aiming a
  little ahead of her and weaving in long S-curves, a bit quicker once close; a popup "a fin!" when it comes within
  230 px; at the hull it bites (damage, flash, shake, rock, buzz, `Sfx.crash`), swims off for `SHARK_BITE_BACK` s
  (`recoil`) and comes again. Weakened, once it recovers it hunts again with its health back. When she leaves its area
  it makes off at ~1.9× speed, gone once 420 px away (mode 'flee'); it swerves off land. Drawn
  under the water as a dark torpedo with pectoral fins and a beating tail (faster when it flees), the dorsal fin in
  ink above the surface with a pale rim and a curl of foam at its front.
- **Sea imps** (like Zelda's Zora; section "Sea imps"; Tuning `ZORA_ON`, `ZORA_CHANCE` 0.5 a minute at sea out of home
  waters, `ZORA_COOLDOWN` 40 s, `ZORA_DIST` [80, 150] px, `ZORA_BALL_SPEED` 75 px/s, `ZORA_DAMAGE` 6,
  `ZORA_SIZE` 1.7; the three knobs also in the first screen's Dangers; texts `TEXT.popups.zoraSeen/zoraHit/zoraGone`):
  one at a time (`zora`, `updateZora`, `drawZora`, `resetZora` on a new voyage). Each pop (`creatureSpot` in its area,
  80–150 px from her): ripples warn of it ('rise', `CREATURE_WARN` s), it comes up out of the water ('aim': a dark round head with a
  crest fin, big paper eyes, shoulders and webbed hands, a foam collar where the water meets it; the water line clips
  it), rears back and spits a **fireball** at where she'll be in half a second (`fireballs`: an ink ball with a
  flickering paper core and a short trail, 3 s; a thunk and a sizzle), ducks under ('sink' 0.5 s), stays under 1.2–2.4 s
  ('gone') and pops up elsewhere, with no limit, until she leaves its area. A fireball within 13 px of
  the boat: damage, flash, shake, rock, buzz, `Sfx.crash` + `Sfx.sizzle`, popup. Stones hit it (`ZORA_HP`); dazed, it
  recovers after `WEAK_TIME` with its health back.
- **Atmosphere:** macchia (tree-spurge domes + trees: **olive trees** after Enrico's sketch, `TREE_KIND` 'olive' in Tuning ('pine' brings back the old stone pines, `makePine` / `drawStonePine`); `makeOlive` / `drawOlive`: a short, thick, twisted paper trunk outlined in ink with bark marks, flaring onto a little mound with roots and pebbles, forking into 3–4 outlined branches in a V, a wide flattish crown lifted above the fork: a solid ink mass (a dot per spray) edged with sprays of narrow pointed leaves fanned outward (spiky at the rim, drooping underneath), a few pale veins, a paper halo; a low branch or two with its own spray; `PINE_MODELS` = 4 tree shapes made each game, each maybe mirrored, stored in `isl.umbrellas`), clouds with parallax and shadows (`CLOUD_MODELS` = 4 shapes, made each game, still: they only drift), gulls, wind streaks (`updateStreaks` / `drawStreaks`: following the wind where she is, gusts included, `boat.windOff`, and more often in a gust; `WIND_STREAK_RATE` 2, `_WIDTH` 1.8, `_ALPHA` 0.85, `_LEN` 1.5 in Tuning),
  traders (motor boats on A* lanes: `TRADERS_HOME` = 2 on the four home-to-village lanes, two of them picked at random,
  and `TRADERS_VILLAGES` = 4 between neighbouring villages, one a lane; they don't avoid the player, a collision just shoves them aside
  with no damage, then they drift back to their lane; they hail with a speech bubble), fog of war (buoys and a
  340 px radius round each village always show through), clouds see-through at the rim and denser in the middle, each with its shadow at a fixed offset down-right,
  a third of them rain clouds (darker; rain falls from the cloud onto its shadow on the sea, with a rain sound when you're near: a broad soft wash (between a hiss and a murmur) in gusts plus a patter of soft noise ticks (no watery bubble 'plips': tried and dropped as too intense), sparse at the edge, thick beneath; `rain()` and `rainDrop()` in Sound),
  day/night palette cycle (`DAY_LEN` = 720 s = 12 min a day, was 6), afternoon cicada chorus (kept low; only within ~220 px of a wild island's shore, never at home or on village islands,
  from early afternoon to before the golden hour: 3 Cicada orni + 1 Lyristes plebejus,
  pulsed ~5–8 times a second around 4–5 kHz, in bouts with rests; see `cicadas()` in Sound) with dark nights lit by lanterns, lighthouses and windows.

## Map of index.html (search for these section headers: `// ---------- Name ----------`)
Texts · Tuning · World setup · Islands · Home island · Piers · Villages · Orders · Ruins · Rocks · Whirlpools · Fish banks · Boat ·
Trade routes · Wind · Input · Haptics · Sound · Ship's wheel · Sail switch (unused) · Intro · Tutorial · UI refs · Dialog · Fishing · Fog of war ·
Rollers · Powers from the ruins · Village market · Cicadas · Night sounds · Town sounds · Wind streaks · Shopping list · Sea chart · Turning the logbook's pages ·
Buoys · Traders · Update · 1-bit rendering · Day and night · Draw · Villages (pixel art) · Ruins (pixel art) ·
Cloud shadows (clouds) · Ambient life: gulls

## Good first tasks in Claude Code
1. Split `index.html` into modules (e.g. `src/world.js`, `src/boat.js`, `src/audio.js`, `src/ui.js`, `src/render.js`)
   with a tiny build (or plain ES modules + a local dev server). Keep a one-file build for sharing.
2. Grow `tests/` from the smoke test: docking, fishing, market purchase, banquet ending.

## Testing
```
pip install playwright && playwright install chromium
python tests/smoke.py
```
The smoke test checks there are no JS errors (it switches the fishing minigame on for one step, only when `REEL_ON`: a catch and a fish
that gets away, then off again; skipped when the world has no fish banks, as on the drawn map now; the temple and
bottle steps are skipped likewise when there are none) (the market and the storehouse are opened from the quay badge,
`press_dock`). With the orders off (now): the fair wind locked, a visit to the Temple of
Eolus (its spirit's talk tapped through) that gives it, then a trip to a village to buy a dish with foreign
fish (three foreign ones; then the sling's charges: none at first, a pack bought there, then greyed out on the stall with the out-of-stock note, a shot spends one; then a sea imp: 3 s of ripples, it comes up, the hull bar shows, and it leaves once she is out of its area; then a dazed imp by the anchored boat is netted) (after fishing up a message in a bottle, the other copies gone, reading it: a cross on the chart, and throwing it overboard), back home
(a fish left in the storehouse), a new day, the
logbook shows it, and a tap on the spare sail rigs it (the lateen, taken aboard from the storehouse first). With `ORDERS_ON`: two days of orders (day 1: 3 fish home before
dinner; day 2: the ordered dish bought at its village, everything brought home and delivered).
For quick manual testing on the phone: `python -m http.server 8000` and open `http://<pc-ip>:8000` on the same Wi-Fi.
