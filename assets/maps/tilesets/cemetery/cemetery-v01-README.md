# Cemetery v0.1

Extract into repository root. Add external TSX files to world.tmx. All assets use bottom-center alignment; place on YSort with Insert Tile (T). Do not resize or rotate.

- grave_props (20x30): IDs 0 round, 1 cross, 2 cracked, 3 monument, 4 broken, 5 wreath.
- cemetery_fence (10x20): 0 horizontal, 1 horizontal post, 2 ornamental post, 3 vertical, 4 vertical end post. Place horizontal modules at equal Y, X step 10; vertical modules at equal X, Y step 10.
- cemetery_gate (30x30): ID 0, decorative open arch. Leave 30 px gap in front fence.
- dead_tree (40x50): ID 0.
- grave_candle (10x20): place only ID 0 (4 animated frames, 640 ms cycle); IDs 1–3 are frame images.

Cemetery is decorative per ART_SPEC 4.2; no activity points. Collisions deferred. Preview is a demonstration, not a map to import.
