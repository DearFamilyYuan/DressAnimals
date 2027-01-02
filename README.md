# Dress Up Animals (给小熊穿衣服)

A dress-up game for kids 3+: a naked little animal stands on the screen
with four pieces of clothing laid out below. Drag each piece onto the
right body part - the hat on the head, the shirt on the body, the pants
on the legs, the shoes on the feet - and it snaps on with a "pop", the
animal wiggles happily and the piece is named aloud ("上衣穿好啦！" /
*"Shirt on!"*). Drop it in the wrong place and it springs back home with
a gentle "try again~" - never a penalty, never a fail state. When all
four pieces are on, the animal spins around, jumps and laughs under a
star rain; after ten animals the big celebration plays.

Pure Kotlin, custom `View` rendering, zero third-party dependencies, no
network access.

## How a session goes

MENU -> 10 rounds -> big celebration -> goodbye screen

Each round shows one animal and its themed four-piece outfit:

| animal | outfit highlights |
| --- | --- |
| 小熊 bear | beret, striped shirt, jeans, sneakers |
| 小兔 bunny | beanie, sweater, **背带裤**, loafers |
| 小猫 kitten | cap, tee, shorts, loafers |
| 小狗 puppy | cap, tee, shorts, sneakers |
| 小鸭 duckling | straw hat, rain coat, shorts, **雨靴** |
| 小猪 piggy | sun hat, striped shirt, overalls, sneakers |
| 小猴 monkey | beanie, sweat shirt, sweat pants, sneakers |
| 小象 elephant | top hat, vest, shorts, sneakers |
| 小狐狸 fox | pointy hat, sweater, jeans, boots |
| 小企鹅 penguin | beanie, **围巾**, warm pants, snow boots |

The play framework is identical for every animal - swapping the animal
swaps the wardrobe (all outfits are data in `Animals.kt`).

## Features

- Pure Android framework APIs + Kotlin stdlib - no Jetpack, no libraries
- Custom `View` game loop driven by `Choreographer`
- Drag-and-drop with an overshooting spring-back on a wrong release;
  the correct slot always wins even where drop zones overlap
- Forgiving by design: huge hit zones (about 1.6x the garment), tap
  fallback under every drag (tap a garment to put it on, tap the animal
  to dress the next piece), no fail state anywhere, no text buttons
  (the big dressed animal IS the start button)
- Every correct snap announces the garment aloud - that is the learning
  moment, keep it
- 10 rounds, one animal each, then the star-rain finale and a goodbye
  screen; tap to play again
- Bilingual (English default + Chinese): UI text via res/values*,
  voice lines via res/raw (en) and res/raw-zh (zh); the system locale
  picks the language automatically
- All speech is pre-synthesized and shipped in the APK - no runtime TTS,
  works fully offline
- 10-minute sessions: a soft countdown chip, top-right during play,
  shows the time remaining; when time is up the game freezes on "Time's
  Up!" and a friendly bilingual voice reminder repeats until the parent
  steps in (same pattern as the sibling games)
- Idle nudge: 6 seconds without a touch during play repeats the round
  prompt voice so a lost child always hears what to do next
- Kid-proof: immersive fullscreen, portrait-only, survives rotation /
  dark-mode / resize without resetting the round; the back key needs a
  3-second long press so a mis-tap can never leave the game
- minSdk 21 / targetSdk 33

## Building

Open the project in Android Studio (Hedgehog or newer) and run, or build
from the command line with the included Gradle wrapper (JDK 17+):

```bash
JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/DressAnimals-debug.apk
```

Release builds sign automatically when `keystore.properties` is present
(see `keystore.properties.example`); without it they are unsigned by
design.

## Asset generators (scripts/)

- `gen_sounds.py` - synthesizes the six sound effects (pure stdlib)
- `gen_voice.py` - synthesizes the bilingual voice lines with MiMo TTS
  (`MIMO_TTS=/path/to/mimo_tts.py python3 scripts/gen_voice.py`).
  **You never need this to build or play the game**: every synthesized
  wav is already committed under `res/raw*/`, so a plain gradle build
  works out of the box. The script is only for regenerating lines after
  editing its `LINES` table, and it needs a TTS service that is NOT
  part of this repository (its CLI path comes from the `MIMO_TTS`
  environment variable - no credentials are stored here). Without a
  TTS, drop any 44.1 kHz mono wav with the same file name into
  `res/raw/` (English) and `res/raw-zh/` (Chinese).

## Sound credits

All audio in `app/src/main/res/raw*/` is synthesized: sound effects by
`scripts/gen_sounds.py` (original waveforms), voice lines by
`scripts/gen_voice.py` (MiMo TTS). No third-party recordings are used.

## License

MIT - see `LICENSE`.
