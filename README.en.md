[Русский](README.md) · **English**

# ChattersVsHorrors 1.0.1

## Quick start

1. Download `ChattersVsHorrors-1.0.1-Windows-x64.zip` from [Releases](https://github.com/AlexeyShary/chatters-vs-horrors/releases). Extract **the entire archive** to a writable folder. Java is included.
2. Run `ChattersVsHorrors.exe`. Press **F2** or click the gear in the bottom left. Select **EN** next to **Язык** to switch to English.
3. Enter your Twitch channel name or paste its URL with **Ctrl+V**. Click **Connect**. Once the status turns green and shows your channel, ask a viewer to send a message. You don’t need to sign in or provide a token.
4. Set the boss timer, auto-join limit and whether to show damage and dodges. Click **Apply**. **Offline** disconnects from chat and disables automatic connection on the next launch. Confirming a hero reset kills every active hero.

**Want to try it without streaming?** Run `Demo15.bat` next to the EXE. Each run starts with 15 heroes and a fresh random seed. Fallen heroes are replaced during peacetime. The demo never connects to Twitch, even if a channel is configured, and leaves your stream’s save file untouched.

Closing the game normally saves surviving heroes to `save/characters.json`. When updating, close the game and copy `config` and `save` into the freshly extracted version.

## How chat plays

A viewer sends a message and a hero walks into camp wearing their name, with a random class and personality. One berserker might hunt ghouls while another spends the evening fishing. The event log on the right tells you who landed a fish, who started a fight and who needs a new hero.

![Viewers hunting, fishing and drinking in the tavern](docs/screenshots/camp-en.png)

### Chat commands

The camp supports **30 living heroes**. The Windows release ships with auto-join set to 30, so any message works while there’s room. Set it to 10 to require a join command starting with the eleventh hero. Set it to 0 to require the command for everyone.

| Message | What happens |
| --- | --- |
| `!cvh_join` | Create a hero if there’s room |
| `!cvh_hunt` | Go hunting in the forest next |
| `!cvh_fish` | Head to the lake next |
| `!cvh_drink` | Visit the tavern next |

Send each command as a separate message. If it created your hero, repeat it to pick an activity. The latest request replaces the previous one and applies once, after your hero finishes their current activity. If the camp is full, try again when a spot opens.

### Seven minutes until the boss

- **6 minutes 45 seconds of peacetime.** Heroes choose activities based on their personalities, earn XP, level up and heal by the fire. They might encounter monsters in the forest, duel in the tavern or die on a fishing trip.
- **15 seconds of alarm.** The party gathers at the cave. New arrivals and chat commands are suspended until the battle ends.
- **The fight takes extra time.** The boss marks danger zones and heroes try to dodge. Boss HP scales with party size and varies between encounters. Victory earns survivors XP and a corruption they don’t already have, until they’ve collected them all. Both levels and penalties carry into the next cycle.

![A red circle warns the party of an incoming boss attack at the cave](docs/screenshots/boss-en.png)

Death is permanent for that hero. The viewer can return with a new level-one character. The engine handles movement, reservations at activity spots, combat and event timing. The same simulation can run in a window or headlessly for balance testing.

## Modding

Back up the `assets` folder next to the EXE before editing. Restart the game and test with `Demo15.bat`. Changes take effect without rebuilding. Saved heroes keep their original class and base stats, so use fresh heroes to test changes to character generation.

### Add an event or change its odds

Open [fishing.csv](assets/data/events/fishing.csv). Keep its header and append this line.

```csv
GOLDEN_BOOT,XP,2,5,,{hero} выловил золотой сапог! +{xp} XP,{hero} reeled in a golden boot! +{xp} XP
```

Your heroes can now reel in a golden boot for 5 XP. The `weight` field controls relative odds. A boot with weight 2 is half as likely as an event with weight 4 in the same pool. Edit an existing row to change its odds, reward or log text. The empty field between commas keeps the default visual effect.

| Table in `assets/data/events/` | Supported types |
| --- | --- |
| [fishing.csv](assets/data/events/fishing.csv) | `XP`, `INSTANT_DEATH` |
| [hunting.csv](assets/data/events/hunting.csv) | `XP`, `PVE`, `INSTANT_DEATH` |
| [drinking.csv](assets/data/events/drinking.csv) | `XP`, `SOCIAL_XP`, `PVP` |

Save CSV files as UTF-8 with comma separators. Give each new event a unique uppercase ID and both Russian and English text. Quote fields containing commas. Use `{hero}` for the initiator, `{other}` for another participant and `{xp}` when the event awards XP. Leave XP blank for `PVE` and `INSTANT_DEATH`. Monster rewards come from `monsters.csv`.

### Replace artwork or add a class

1. Copy the [fighter sprite set](assets/sprites/characters/fighter) to `assets/sprites/characters/knight/`. To reskin an existing class, replace the original PNGs while keeping their dimensions and frame order.
2. Match your PNGs to `animations.json`. The fighter’s `walk.png` uses four 18 × 24 frames in four directions, giving a **72 × 96 pixel** sheet. Frames run left to right. Rows show down, left, right and up, in that order. Use a transparent background and keep the feet anchored at the bottom center of each frame.
3. Update `frameWidth`, `frameHeight`, `frames`, `directions` and `fps` if you change the layout or playback speed. Keep all animation keys.
4. In [classes.csv](assets/data/classes.csv), duplicate the `FIGHTER` row, set its ID to `KNIGHT`, supply both names and set `sprite_set` to `sprites/characters/knight`. Give it a positive `generation_weight` so it can spawn.

Edit `monsters.csv` and `bosses.csv` for enemies and `boss_attacks.csv` for boss attacks. To add an effect, place its sheet in `assets/sprites/effects/`, register it in `effects.csv` and put its ID in the event or attack’s `vfx_id` field. Paths are case-sensitive and relative to `assets/`.

Further reading in Russian — [Data reference](assets/data/README.md) · [Artwork and map](docs/ART_SPEC.md) · [Game rules](docs/GDD.md)

## Technology and development

| Area | Tools and design |
| --- | --- |
| Simulation | Java 21, `core` module, 100 ms ticks, reproducible runs with a fixed seed and command sequence |
| Desktop client | LibGDX 1.14.2, LWJGL 3, Tiled maps (TMX/TSX), PNG, CSV and JSON, Jackson |
| Twitch | Read-only guest IRC connection over WebSocket |
| Testing and distribution | JUnit 5, headless simulations, graphical replay comparisons, Gradle Wrapper, jpackage |

### Specification-driven development (SDD)

**[AlexeyShary](https://github.com/AlexeyShary)** built the game with **OpenAI Codex** using **GitHub Spec Kit**.

The [project constitution](.specify/memory/constitution.md) sets out the development principles. Each stage in the [roadmap](docs/ROADMAP.md) has requirements, a plan, tasks and checks in [specs/](specs/). For example, follow the [Twitch requirements](specs/016-twitch-integration/spec.md) through to the [acceptance scenarios](specs/016-twitch-integration/quickstart.md).

### Build from source

On Windows x64, install a full JDK 21 and run these commands from the repository root in PowerShell.

```powershell
.\gradlew.bat test
.\gradlew.bat :lwjgl3:windowsRelease
```

Set the version in [gradle.properties](gradle.properties) with `projectVersion=1.0.1`. The shareable archive appears at `lwjgl3/build/distributions/ChattersVsHorrors-1.0.1-Windows-x64.zip`. It uses a clean profile from `lwjgl3/release/config/` and excludes the developer’s personal settings and saves.
