# HORROR — The Hollow One v01

Approved visual concept #03 from Horror Concepts v01. Full animation set accepted by the owner on 30.12.2026. Technical ID `HORROR`, sprite_set `sprites/bosses/horror` retained; localized names Безликий / The Hollow One now in bosses.csv. Native frame 50×60, one direction DOWN, bottom-center at (25,60) relative to top-left. RGBA with binary alpha, no padding, no gaps; nearest filtering. Three 200×60 sheets, 12 frames total. First frame of each sheet equals approved concept pixel-for-pixel.

| Animation | Frames | FPS | Cycle / duration |
|---|---:|---:|---:|
| idle | 4 | 2 | 2 s |
| attack | 4 | 3 | 1.333 s |
| death | 4 | 4 | 1 s |

Idle: shifting drapery. Attack: skeletal hands rise to invoke a spell, then lower. Death: robe slumps downward, then remains an empty spread mantle with fallen antlers and bones. Death plays once and holds its final frame. Attack starts with telegraph; animation timing must not govern damage, warning times or gameplay. Attack/idle are cyclic under existing ART_SPEC; state entry starts at first frame. No walk or directional variants. No embedded effects or telegraph graphics.

Final integration: GDD, ART_SPEC, ROADMAP and CSV updated; runtime PNG/manifest unchanged. Preview PNG/GIF and map composite are review assets only. Map preview uses accepted static map at 2× and BOSS_SPAWN (451,69.6667), rounded to y=70 for the composite; not a LibGDX render. GIF approximates frame timing for review. PNG dimensions, alpha, unique frames per animation, exact concept match, and manifest verified; LibGDX rendering and crowded arena acceptance not performed. FPS, arm poses and exact collapse staging selected for review. GDD/ART_SPEC/ROADMAP finalized; runtime validation remains pending.
