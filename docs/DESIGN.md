# Design spec

Shared by the HTML mockup (Phase 1) and the Android app (Phase 2).
The look borrows genre conventions only (beveled gradient windows, a pointing
cursor, menu commands). It copies no specific game's art, fonts, names or sounds.

## Palette

| Token | Hex | Use |
|---|---|---|
| ink | `#080820` | outlines, inset panels, launch screen |
| white | `#F8F8F8` | window border, primary text |
| steel | `#A8B0C8` | inner frames, bar borders |
| mist | `#D0D8F0` | secondary text (passes 4.5:1 on every window color) |
| gold | `#F8D030` | cursor-selected text, labels, XP bar |
| hp-green | `#40C060` | HP bar, level-progress bars |
| hp-red | `#E04040` | HP bar under 20% |
| sky | `#05061A` → `#1A2360` | background gradient |

Window colors (EQUIP), each a top-to-bottom gradient:

| Name | Top | Bottom |
|---|---|---|
| AZURE (default) | `#101850` | `#3048B8` |
| EMBER | `#3A0C12` | `#A8302C` |
| MOSS | `#0C2A16` | `#1F6A38` |
| DUSK | `#1C0C3A` | `#5E34A0` |
| SLATE | `#1A1E2C` | `#4A5470` |
| ROSE | `#3A0C2A` | `#9C2E68` |

Mist and white text reach 4.5:1 on every bottom color (checked by `PaletteTest`).

Sky (EQUIP > SKY > TIME follows the clock; NIGHT keeps a clear night). Each look blends into the
next over the 75 minutes before and after sunrise and sunset; the glow holds for the nearest 25.
Those are 6:30 and 18:30, or the real ones once WEATHER is on:

| Phase | Around | Sky top → mid → bottom | Extras |
|---|---|---|---|
| NIGHT | sunset to sunrise | `#05061A` → `#0B1038` → `#1A2360` | stars twinkle, now and then one falls, the moon in its phase |
| DAWN | sunrise | `#1A2360` → `#6A4A8C` → `#F0905A` | faint stars, low orange sun in a wide glow |
| DAY | sunrise to sunset | `#2C64D8` → `#5C9CF0` → `#A8D8F8` | gold sun with rays, no stars |
| DUSK | sunset | `#140C38` → `#5A2A6A` → `#E0603A` | some stars, low orange sun in a wide glow |

**Sun and moon** (`model/SkyClock.kt`): the sun crosses from the left horizon at sunrise to the
right one at sunset, then the moon does the same until sunrise. The top of the arc fits the
strip of sky between NEXT QUEST and the guide box. The sun is 15 blocks across in three tones, the lightest
in the middle, inside two see-through rings. High up it has eight rays, straight and slanted ones taking turns to be long;
low it is orange, its rings half as big again and its rays gone. Some stars are faintly blue or gold, and the
big ones flare into a cross as they twinkle. On a clear night a star falls once every 28 seconds.

**The moon's shape** (`model/Moon.kt`) is the real one, from the time alone: the angle between moon and sun,
by the largest terms of the moon's motion, good to about half a degree. It is not taken from the Hijri
date, which can be more than two days away from the moon itself. The light comes from 25° below
level, on the right while waxing and on the left while waning, as the northern half of the world
sees it. The dark side is a tenth lighter than the sky and hides the stars. The seas are `#D0C6A4`, the craters
and the shaded limb `#E0D6B4`, on `#F0E8C8`. The two rings of light around it are brighter the fuller it is.

**Clouds** have three tones: lit from above and a little from the left, with a shaded flat bottom. While the sun is
low they turn warm on top and violet below.

**Weather** (EQUIP > WEATHER, `model/Weather.kt`; colors turn grey by the gloom):

| Kind | WMO codes | Gloom | In the sky |
|---|---|---|---|
| CLEAR (also without WEATHER) | 0, 1 | 0% | 4 clouds |
| CLOUDY | 2 | 12% | 7 clouds |
| OVERCAST | 3 | 75% | many clouds |
| FOG | 45, 48 | 60% | three rolling banks among the mountains |
| DRIZZLE | 51–57 | 60% | short, slow rain |
| RAIN | 61–67, 80–82 | 80% | slanted by the wind |
| SNOW | 71–77, 85, 86 | 60% | swaying flakes |
| STORM | 95–99 | 100% | heavy rain; one 16% white flash with a bolt, at least 8 s apart |

**Scenes** (EQUIP > SCENE, `ui/components/Lands.kt`). Three layers each, back to front:

| Name | Back (3dp a second) | Middle (8dp) | Front (18dp) |
|---|---|---|---|
| PEAKS (default) | ridge | ridge | ridge with small pines; all three with snow on top and a shaded right side |
| SEA | islands on the horizon | water with the light of the sun or moon on it, a ship | waves with foam, ripples; gulls by day (5dp) |
| DESERT | mesas | dunes, shaded on one side | dunes with cacti, dry grass and pebbles |
| FOREST | hills | small pines | tall pines with lit edges, trunks, moss and ferns; fireflies at night |
| TOWN | hills | roofs that touch, a castle now and then (5dp) | houses, trees, fences, flowers and a cobbled street with lamps that are lit at night |

Shapes come from their column alone, so the land has no end and never flickers. PEAKS uses the colors of the
sky table; the others have colors for noon and lean towards those of PEAKS at night, at dawn and dusk and
under grey skies. In TOWN the windows are lit (`#F8D070`) while it is less than 60% light. The back layer of the newer
lands is never under 58 blocks (174dp) high, so the sun and moon always have something to set behind.

All of it is plain rectangles, because LIVE may have to draw without a graphics chip. Fewer rectangles is what makes a
picture quick, so neighbouring columns of the same height are drawn as one, and the sky's colors are mixed once a minute.

**Lock screen** (EQUIP > LOCK SCREEN, `wallpaper/`): the same scenery with blocks 1.4 times as big (rounded to
whole screen pixels) and the land at its full height, as no windows cover it. No CRT filter. STILL is
one picture for the lock screen only. Its sky is a plain color for each row of blocks, and its land moves by screen pixels instead of dp.
LIVE aims for 20 steps a second while it is visible (10 in battery saver), and keeps its speed on phones that manage fewer; it is redrawn
once a minute with less motion, and rests while the 16-bit home screen hides it, but never on a locked phone.

**Movement** (`ui/components/SkyScene.kt`): about 20 steps a second, everything to the left, as if
travelling past. Parallax: the three layers of land scroll at 3, 8 and 18dp a second, back to front, and small,
middle and big clouds drift at 10, 14 and 18dp, faster in the wind. The sun, moon and stars don't
scroll. Clouds are always there, also with SKY on NIGHT. All of it rests with less motion.

**Windows** (`ui/components/Motion.kt`) move in a few hard steps, never a smooth fade. A menu opens from its middle line in 4
steps (110 ms) and closes in 80 ms; LETTERS unrolls from the top in 7 (180 ms) and rolls up in 120 ms. Taps count
from the first frame of opening; a closing window takes none. While a finger is on a button or a row, it lights up by
14% white and what is on it sinks by 2dp. With less motion windows come and go at once.

Windows keep clear of Android's bars and of the camera cutout on every side (`clearOfEdges()`); the scene goes behind them.

**Bars** have a light top edge and a dark lower one, and step to a new value. HP blinks under 20%, unless the
phone is charging; then it has a bolt.

**Window:** gradient fill, 2px white border, 6px radius, a 2px ink ring outside
and inside the border, and a hard drop shadow offset 4px right and 6px down.

## Type

- **Press Start 2P** (OFL): labels, names, numbers. 9, 10, 11, 14, 16 px.
- **VT323** (OFL): body text, lists, dialogue. 18–26 px.
- Both are bundled in the app (Phase 2); the mockup loads them from Google Fonts.
- **Pocket Naskh** (our own, `tools/font/`): Arabic, in joined Naskh letters. 16 pixels to the em, so beside Press
  Start 2P (8 pixels) it is set at twice the size and the pixels match. Upright strokes are 2 pixels wide and level
  ones 1, as in Press Start 2P. Letters stand on the line that joins them; only a middle ه goes through it. A line whose letters are mostly Arabic is read from the right.

## Home screen (portrait, 390×844 reference)

1. **Party** (top-left): 4 favorite apps (EQUIP > PARTY SIZE: 6 or 8). Each has a pixel icon portrait, a name, `LV n` and a level-progress bar, and a gold badge with its unread count. Six use short rows; eight (and six on its side) use two columns of tiles.
2. **Commands** (top-right): ITEMS · MAGIC · EQUIP · STATUS · CONFIG · PORTAL.
3. **LETTERS**: unread notification count beside an envelope; tap for the menu of that name. **TIME**: clock and date, and the Hijri date (`model/Hijri.kt`, in Arabic words and digits) when EQUIP > HIJRI DATE is on, for which the label gives way on short screens. It leaves its year out where that would take it under 80% of its size, as in the six months with long names. Without room for the label the lines close up; tap to open the clock app.
4. **HUD**: HP = battery % (tap for the battery page), XP = steps today toward a goal (CONFIG > STEP GOAL).
5. **Next quest**: next calendar event; tap to open the calendar.
6. **Swipe-up hint** for ITEMS, over the sky (night, dawn, day or dusk; see Palette) and pixel mountains.
   **BARD** (the song that is playing, with previous / play / next) joins it here while a player is active; where there is room for only one, BARD takes the hint's place.
7. **Guide dialogue box**: typewriter text that greets, describes the selected app, and reports actions.

Each of 2 to 7 can be hidden (EQUIP > HOME SCREEN, `HomePart`); the party always stays. What is left keeps its place: only the party
grows into an empty column beside it, and commands without LETTERS & TIME stretch to the party's height. The rest of the room
shows the scene. On its side a party without anything beside it still leaves a strip of sky, and on short screens it is 56dp less
high, as holding the sky for 0.4 s is the way to hidden commands. The guide's box takes a held finger then too.

**Commands at the finger** (`ui/home/CommandList.kt`): they open over a half dimmed screen, centered 24dp above the finger, where the hand
doesn't cover them; without room there below it, and on its side beside it, always clear of the screen's edges. The window unrolls from the
edge nearest the finger. A finger that stays down can slide to a command: the hand points at it in gold with a blip, and letting go opens it.
Letting go without sliding, or beside the list, leaves it open for a tap. With TalkBack, and after turning the phone, it opens in the middle.

A guide that is only there WHEN NEEDED rises from below the screen in 5 steps (150 ms) for whatever can't be seen elsewhere: problems, results and
steps to follow. Greetings, descriptions and changes that show by themselves are quiet (`say(quiet = true)`). It stays for 2.5 s
plus 60 ms a letter, longer if Android's accessibility settings ask for more time; steps stay until tapped through.

Command menus open as one large window over the top half; the dialogue box stays visible and describes what is selected.

## Interaction

- Tap moves the cursor (blip). Tapping the selected app launches it (boot jingle + wipe to a "NOW LOADING" screen). CONFIG can switch to single-tap launch.
- ITEMS: search ("FIND ITEM": name starts first, then later words, then initials, then anywhere; Arabic without its ال counts as a start, and ى/ي, ة/ه and both kinds of digits as the same; the keyboard's Go key uses the top match; an X in the box clears it and keeps the keyboard); select an app, then USE / EQUIP (join party, replacing the selected slot when full) / HIDE or SHOW / INFO (Android app details) / DROP (uninstall request). A `HID n` button lists hidden apps, dimmed.
- POUCHES: a row above the ITEMS list (beside the title when on its side): ALL, each pouch, + NEW, and EDIT for the open one. The row steps aside while searching.
- **Buttons in line** (`ui/components/Rows.kt`): the rows of ITEMS stand on one grid of five equal columns with 4dp between them, all 44dp
  high, so + NEW and EDIT are right above INFO and DROP. The pouches share the columns left of them, or scroll, with a small gold arrow where there
  are more; the open one is always in view. A letter's buttons fill each line from edge to edge: the room left over is shared out evenly.
- BACK closes a menu (cancel sound). Swipe up from home opens ITEMS; swipe down opens LETTERS, or Android's notification shade while LETTERS is off or CONFIG > SWIPE DOWN is ANDROID. Swipes count as soon as the finger has gone far enough, without waiting for it to lift.
- LETTERS (not in the command list): one inset panel per notification with the app's icon (a sealed envelope for senders outside ITEMS), its name in gold, age, title and two lines of text, in Android's order, then ONGOING. Tap unfolds (gold frame, full text, OPEN / REPLY / the notification's own buttons / DISMISS), a second tap opens; a sideways swipe dismisses. The letter follows the finger over a slot that says DISMISS, gold once letting go will do it: past 35% of the width, or with a quick flick. It is dismissed only after it has slid out; otherwise it goes back. DISMISS slides it out too, and DISMISS ALL one after the other, only the letters listed at that moment. Swiping up on the title closes LETTERS. DISMISS ALL and ANDROID (the real shade) sit on top, or beside the title on its side. REPLY puts a text box on top, clear of the keyboard; BACK leaves the reply first.
- Double tap on the sky (not on a window) locks the phone, if CONFIG > DOUBLE TAP LOCK is on and the lock accessibility service is on.
- Long-press any app for a small window with USE / EQUIP (or REMOVE for party members) / HIDE or SHOW / INFO / DROP, and POUCH. It opens at the bottom, right above the guide, with what is behind it half dimmed (on its side nothing is covered, so nothing dims). A tap beside it closes it, and it closes the keyboard of ITEMS, which would cover it. The next tap on a party member is a first tap again.
- Swipe left, or the PORTAL command, opens PORTAL; swipe right, Back or Home returns.

## Consent

Before Android is asked for any access (notifications, accessibility, location, activity, calendar), and before the keyboard is added, a window over the dimmed screen
says what it is for and where it goes (`model/Consent.kt`). NOT NOW and AGREE are equally wide; only AGREE is gold and only it
is a yes. Back and Home mean no, and touches beside the window do nothing. The text scrolls on small screens, the buttons don't.

## Settings

EQUIP is what the player sees (WINDOW COLOR, SCENE, SKY, LOCK SCREEN, SCREEN, HOME SCREEN); CONFIG is how the launcher
behaves (TOUCH, FEEL, GOALS, ABOUT). A new setting goes where its effect shows, under one of those headings.

- On or off: a pixel switch (gold when on), and the whole row flips it. Named choices: buttons of
  equal width, gold frame on the chosen one. Numbers: - and +.
- Choices and numbers go below the label where they would squeeze it (large text, narrow screens).
- While Pocket Quest is not the home app, a gold SET AS HOME APP button leads CONFIG; after that, ABOUT has it.
- A gold arrow shows while a menu has more to scroll to: on the window's frame for below, in the gap
  under the title for above. ITEMS has its A–Z strip instead.

- The rows of a KEYBOARD section, apart from the one that sets it up, only show once the keyboard is added.

## Keyboard

`keyboard/`, an Android input method. Four rows of ink keys in steel frames, each on a darker edge that it sinks into while pressed,
gold then. Keys that type nothing are a shade lighter in a slate frame; Enter is gold. A frame like a window's runs along the top.

- **Rows** are 6.2% of the screen's height, 42 to 54dp, and on their side 36 to 42dp. Above them is a strip of 42dp (12dp on its side), free
  for the bubble of the first row. The keys are never wider than 640dp together.
- **Letters**: Press Start 2P at 14sp, or less where that wouldn't fit. Arabic letters get as big as lets the widest (17 pixels) and
  the deepest (19 rows) fit. The small sign in the corner of a key is its digit, which holding types.
- **Pages**: QWERTY in 10 columns, Arabic in 11 (لا has a key, ؤ أ إ آ ئ are behind و ا ي), two of symbols, and pads for numbers, phone
  numbers and dates. The keys are in the same places on a phone set to Arabic. Brackets type what they look like in Arabic text.
- **Emoji** (`Emoji.kt`, `pixel/EmojiArt.kt`): sheets of 8 by 3, 13 in all, in seven groups. Only emoji of Unicode 10, which Android 8.0
  has. The keys show the phone's own, put through the same pixels and palette as app icons, in whole screen pixels, with a rim in a darker
  shade of their own color; what is nearly black gets a light one. The tabs of the groups are in the strip, the open one in gold. On its side there are only the arrows.
  There is no row of recent ones, because the keyboard would have to keep what is typed.
- **PASTE** is 64dp wide at the right of the strip, or beside the first row on its side. The strip's keys end 6dp above the rows, for
  fingers that land high on the first one.
- **Touch** (`BoardTouch.kt`): the board is one surface without gaps. A key types when the finger lifts, or at once when the next
  finger lands. A finger that slips slides over to the next letter; sliding off another key takes it back. Holding opens the choices
  after 350 ms, the first one above the finger, the rest towards the middle of the board, in two rows from seven on. Delete repeats 20
  times a second after 400 ms.
- **Backdrop** (EQUIP): the scene as it is now, still, in blocks of whole screen pixels, so big that the hills and the sun or moon
  clear the first row. Or the window color.
- **Passwords** get no bubble, no automatic capitals and no full stop from two spaces.

## PORTAL

The one place that is not 16-bit: real widgets on the phone's wallpaper, in the system font
and (Android 12+) the phone's own colors. Only the 16-BIT button keeps the retro look, as the
way back. No blips in there; the warp sound plays on the way in and out.

- Grid: 4 columns (8 when 600dp or wider), rows of 84dp, gaps of 8dp. Widgets fill it in order,
  each in the first place it fits.
- Transition (`pixel/Mosaic.kt`), 11 steps of 55 ms: the 16-bit screen in blocks of 4, 8, 16 and
  32dp; the 32dp blocks turn over to the new screen in 4 scattered steps; then 16, 8 and 4dp.
  The new screen's 32 and 16dp blocks use the icon palette, the smaller ones their real colors.
  Reversed on the way back. Less motion swaps at once.

## Cursor and logo

The cursor is a white glove with a red cuff, 13×11 pixels of 2dp, that bobs by one of its pixels.
The logo is a potion on a 36×36 grid of 3dp blocks (the 108dp icon canvas), inside the 66dp circle
every launcher shows, over a night sky with mountains. `Sprites.potion` is the same potion at 16×16.

## Sprites

Hand-drawn in `pixel/Sprites.kt`, a letter for each pixel, with light from the top left. Spells are 20×20 like the app
icons, at 40dp on a tile of their own color: LIGHT gold, ALARM red, SNAP blue, SCRY violet, SUMMON green. LIGHT has a
second picture, with a beam, for while the flashlight is on. The small ones (lute, calendar, letter,
scroll) are 16×16. An empty mailbox and an empty bag have a drawing too.

## Pixel icons

Mockup: hand-drawn 16×16 sprites with up to 5 colors each.
App (`pixel/PixelArt.kt`): render each real app icon at 108×108, snap it to a shared 32-color palette, and give each of
18×18 pixels the color that most of its square has. Nothing is averaged, so no color appears that isn't in the picture. A dark
color wins from about half a square on (55%) if it is much darker than what is around it, so eyes and mouths survive. Then the edge is tidied: a pixel on it
that matches none of its neighbors takes their color, and small bumps go. Pad to 20×20 and outline: icons in ink, emoji in a
darker shade of the color beside it, as ink can't be seen on ink keys. Drawn with nearest-neighbor scaling; cached as PNG per app version.

**Emoji in text** (`ui/components/PixelText.kt`): the real character stays in the text but is drawn transparent, with its picture
over it, so copying, TalkBack and the cursor work as ever. The phone's own shows until the picture is ready.

## Spells

`ui/menus/SpellEffects.kt`: 8 hard steps of 50 ms in blocks of 2dp, over the tile and along its row, behind the words. The app opens after them.

| Spell | Effect |
|---|---|
| LIGHT | the tile flares up and rays fly out; going out, they are drawn back in |
| ALARM | the clock shakes, arcs ring off its bells and on both sides |
| SNAP | the shutter shuts, a white flash along the row, then corner marks close in |
| SCRY | three rings ripple out, five motes circle the ball |
| SUMMON | the handset jumps off at both rings, with arcs off its ends; the call runs along the row as a wave with a fading tail and bursts into sparks at the end |

What travels goes on in each step where the last one ended; with gaps between them, shapes seem to blink in place.
On a phone that reads from the right the row is mirrored, and its effect too.

With less motion there is no effect and no wait.

## Sound

Generated square-wave sequences, no audio files:

| Name | Notes (Hz, seconds) |
|---|---|
| blip | 880 for 0.04 |
| select | 660 for 0.06, 990 for 0.09 |
| cancel | 520 for 0.06, 330 for 0.09 |
| cast | 784, 988, 1319 for 0.05 each, 1568 for 0.1 |
| light | on: 784 for 0.06, 1568 for 0.16; off: 784, 392 |
| alarm | 1319 and 1047 by turns, 8 of 0.045 |
| snap | 1976 for 0.018, a rest of 0.06, 988 for 0.03 |
| scry | 311, 370, 440, 523, 622 for 0.07 each, 740 for 0.16 |
| summon | two rings: 880 and 1109 by turns, 8 of 0.02, with a rest of 0.07 between |
| boot | 523, 659, 784 for 0.08 each, 1047 for 0.18 |
| key | 740 for 0.025; space 494, delete 392 for 0.03; Enter 659 for 0.03, 988 for 0.05. All at two fifths of the loudness |
| warp | 262 up to 1568 in 9 steps of 0.055, 2093 for 0.2 |
| unwarp | 1568 down to 330 in 8 steps of 0.055, 262 for 0.16 |

## CRT filter

Toggleable overlay: 1dp dark scanline every 3dp at 22% black, plus a radial
vignette to 50% black at the corners. The app draws it with a Compose Canvas on
every Android version (no shader needed).
