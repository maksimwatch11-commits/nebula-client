# Nebula Client (Fabric, Minecraft 1.21.11)

Визуальный клиент-мод: сглаженный ClickGUI, HUD-виджеты, косметика, режим Realistic.
Только клиентские функции, без читов.

## Сборка
GitHub Actions (вкладка Actions → Artifacts → nebula-client-jar) или локально `gradle build`.
Нужны Fabric Loader 0.18.4+ и Fabric API для 1.21.11.

## Управление
- **Right Shift**: ClickGUI. **J**: сразу вкладка Cosmetics. **C** (удерживать): зум
- ЛКМ по карточке: включить, ПКМ или «···»: настройки. Слайдеры тянутся мышью
- Строка Keybind в настройках: клик, затем клавиша (Backspace/Delete/ПКМ сбрасывает)
- В левом нижнем углу окна: быстрый выбор цветовой темы

## Модули
Visual: Realistic (лучи солнца, bloom, lens flare, цветокоррекция по времени суток, виньетка,
капли дождя на линзе), Crosshair, Compass, Health Glow, Edge Glow, Fullbright, Zoom
HUD: Watermark, FPS, FPS Graph, Ping, CPS, Coordinates, Speed, Clock, Session, Memory, Combo, Reach,
Keystrokes, Armor Status, Potion HUD, Inventory
Cosmetics: Particle Aura (Wings, Halo, Spiral, Rain, Trail, 8 типов частиц), Custom Hotbar, Status Bars,
Target HUD, Cosmetics Menu (клавиша J)
Movement: Toggle Sprint. Misc: Auto Respawn. Client: Interface (темы, скругление, свечение, затемнение)

Настройки хранятся в `config/nebula.json`.

## Шрифты
Poppins и Fira Sans (Google Fonts, лицензия SIL OFL 1.1) лежат в `assets/nebula/font`.


## v3 changes
- ClickGUI now renders in a fixed 760x480 virtual space and scales to any GUI scale (no more overlapping).
- New PvP tab: Target ESP, Block Overlay, Damage Numbers, Custom World (clear weather), Item Counter, Player State.
- Optimization (Misc): Balanced / Performance / Extreme / Custom presets, restores your options when turned off.
- Emotes (Cosmetics, key G): particle emotes + chat shortcuts like :heart: :star: :skull:.
- Realistic v3: sun rays (4 qualities), bloom, horizon haze, color-grade presets, adaptive quality.
- Interface: GUI Quality, HUD Scale, Reset everything.
- Not included: aspect ratio (needs a renderer mixin), world-time changer; no through-wall ESP by design.


## v4 changes
- **Particle Aura (3D cosmetics)**: Angel / Dragon / Butterfly wings, Halo, Crown, Orbitals, Helix, flowing Cape, Trail, Rain.
  Colored dust follows the client theme (or Rainbow / Custom hue / Fire / Ice / Gold), Size and Flap Speed sliders,
  wings fold when sneaking and flap faster the faster you move. They are real world-space particles (visible in 3rd person).
- **Optimization v2**: Adaptive Distance (keeps your Target FPS by tuning view distance on the fly), reduces particles,
  disables clouds, limits FPS to 20 while the window is in the background, Lite Client Effects (the client's own overlays get
  cheaper when FPS is low). All original options are restored when the module is turned off.
- **Realistic v4**: 5-ray sun occlusion (rays fade behind mountains/trees), Eye Adaptation (dark veil / bright flash when light
  changes), Underwater Look, Lens Dispersion, Ambient Life (dust motes by day, fireflies at night).
- 6 new themes (Sunset, Mint, Ice, Crimson, Sakura, Gold) in two rows in the ClickGUI. New HUD widget: Module List.
- All version-sensitive particle constructors live in `util/Fx.java`.


## v5 changes
- **Target ESP rewritten** (PvP tab): Ring (scanning circle with trail), Ghosts (3 glowing orbs with tails), **Cards**
  (playing cards orbiting the target, flipping in perspective), Marker (rotating brackets), Box, Ring + Box.
  Visible targets only (never through walls). Speeds up when you hit the target.
- **Cards get sliced**: when you kill the target in Cards mode every card is cut into four pieces that fall apart.
- **Kill Effect** (PvP tab): Lightning (bolt + flash + sparks), Ascend (soul rises on a light beam), Soul Burst
  (shockwave ring + particles), Totem Pop, Combo. Triggers only when you kill something you attacked.
- **Menu Wallpaper** (Client tab): animated main menu replacing the vanilla title screen - Sunset Lake, Sakura Dusk,
  Aurora Night, Synthwave or Auto cycling. Clock + date, glass buttons, mouse parallax, falling petals / motes / stars.
  Switch scene with the pill in the bottom-right corner; "Классическое меню" returns to the vanilla screen.
- World projection helpers now expose `Project.pxPerBlock`; kill detection lives in `util/Tracker.java`.


## v6 changes
- **Top Bar**: "NEBULA VISUAL" pill at the top center with FPS and the current track.
- **Music** (HUD): playlist widget with equalizer, progress, shuffle/repeat, volume, Prev/Play/Next buttons in its settings.
  Put .ogg or .wav files into `.minecraft/nebula/music` (mp3 is not supported - convert to ogg).
- **Capes** (Cosmetics): 11 designs, shown on your own character (small mixin on the skin getter).
- **Texture Pack Creator**: button at the top right of the main menu (also Interface settings). 16x16 pixel editor with
  pencil, eraser, fill, picker, mirror, HSV color picker, 25 block/item textures, live preview. "Export ZIP" writes
  `resourcepacks/NebulaPack.zip` (enable it in Options > Resource Packs).
- **Target ESP: Steam** style (glowing orbs spiralling around the target with fading tails).
- **Realistic: Sky Style** (Purple Nebula, Pink Sunset, Golden Hour, Aurora, Storm) with drifting cloud wisps.
