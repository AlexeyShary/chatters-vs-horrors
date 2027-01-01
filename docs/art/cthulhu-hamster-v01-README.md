# Dread Hamster v01 — Ктулхомяк

Accepted concept #4 from `cvh-boss-concepts-v01.zip`. Original first frame of all sequences retained byte-for-byte in decoded RGBA.

- Runtime path: `assets/sprites/bosses/cthulhu_hamster/`
- 50×60 px per frame; 3 sheets, 200×60 each; single DOWN direction; 4 frames per sheet.
- FPS idle / attack / death: 3 / 5 / 5.
- Bottom-center anchor, RGBA, nearest-neighbor; no spacing.
- Idle and attack playback follow existing ART_SPEC; damage timing is determined by simulation, not frames. Death is one-shot and last frame is held according to GDD.
- Preview GIF has a longer final death hold for inspection; runtime timing is from JSON.
- [Sheet preview](cthulhu-hamster-v01-preview.png) · [GIF](cthulhu-hamster-v01-animation-preview.gif)

Art production only; no CSV or gameplay changes. Runtime LibGDX verification pending.
