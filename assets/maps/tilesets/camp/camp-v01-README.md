# Camp v0.1
Extract at repository root; add the three external TSX files to world.tmx. Existing resources are not replaced.

All objects belong on YSort, with bottom-center alignment, native dimensions, no rotation. Campfire: place only ID 0 (8 frames, 930 ms); tents IDs 0–1; camp_props IDs 0–7 in row-major order: horizontal bench, vertical bench, crate, crate stack, barrel, firewood, bedroll, supply sacks.

Keep enough open ground for exactly 30 reachable REST markers; no collision or activity markers included. Add separate rectangular Collisions later (10 px navigation grid). Local lighting and smoke are not included.
