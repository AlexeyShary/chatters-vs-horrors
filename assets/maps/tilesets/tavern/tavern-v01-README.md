# Tavern v0.1
Extract at repository root; add all five external TSX files. Existing assets unchanged.

- `tavern_walls` (10×30): IDs 0 back wall, 1 window, 2 post, 3 low front wall, 4 low front post, 5 left side, 6 right side. Place in YSort with bottom-center alignment; repeat every 10 px horizontally (back/front) or vertically (sides). Side sprites overlap upward by 10 px; preview uses Y-sort by bottom anchor. Leave a front entrance of 20–30 px or more.
- `tavern_tables` (40×40): IDs 0 rectangular and 4 round, both with animated candle and built-in stools. Other IDs are frames only.
- `tavern_props` (30×30): IDs 0 stool, 1 chair, 2–4 bar left/mid/right (step 30 px), 5 shelf, 6 barrel, 7 keg rack.
- `tavern_sconce` (10×20): ID 0 animated candle; IDs 1–3 frames only.
- All above: YSort, T tool, no scaling or rotation.
- `tavern_pvp_floor`: 6×4 map tiles, 10×10 each. Select whole 6×4 stamp in Decoration using B; disable random/terrain mode. Place twice. Graphic only, no game markers.
- Keep paths, seating approaches and two PvP strips open. Add Collisions, TAVERN zone, DRINK and two PvpPoints pairs later. No local illumination or game markers included.
