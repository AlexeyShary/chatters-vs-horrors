# World Props v0.1

Extract into repository root. Add four external TSX files from assets/maps/tilesets/props. Place as native-size tile objects on YSort, bottom-center, no rotations.

wood_fence: ID 0 horizontal rail (use between posts), 1 horizontal rail + post, 2 horizontal rail + rope detail, 3 vertical section, 4 standalone post. Horizontal and vertical spacing 20 px. At corners adjust post and rail ends by a few pixels if needed. Leave walkable gaps.
world_lantern: IDs 0 and 4 (4 frames each); alternate instances. Lantern sprites do not implement environmental illumination.
world_banner: IDs 0 and 6 (6 frames each).
world_props: IDs 0 double sign, 1 single sign, 2 stump, 3 log, 4 mushrooms, 5 rocks.
Collisions are separate rectangles on Collisions; none are embedded. For fences use continuous rectangles except gaps.
