# Barrel Tyrant v01 — Великий Пивозавр

Accepted concept #2 from `cvh-boss-concepts-v01.zip`. Original first frame of all sequences retained byte-for-byte in decoded RGBA.

- Runtime path: `assets/sprites/bosses/beer_saurus/`
- 50×60 px per frame; 3 sheets, 200×60 each; single DOWN direction; 4 frames per sheet.
- FPS idle / attack / death: 2 / 4 / 4.
- Bottom-center anchor, RGBA, nearest-neighbor; no spacing.
- Idle and attack playback follow existing ART_SPEC; damage timing is determined by simulation, not frames. Death is one-shot and last frame is held according to GDD.
- Preview GIF has a longer final death hold for inspection; runtime timing is from JSON.
- [Sheet preview](beer-saurus-v01-preview.png) · [GIF](beer-saurus-v01-animation-preview.gif)

Art production only; no CSV or gameplay changes. Runtime LibGDX verification pending.
