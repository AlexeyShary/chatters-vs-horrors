# Boss expansion v01

Unpack into repository root. Four new boss sprite sets, each 50×60 px, single direction, 3 sheets × 4 frames. The first idle frame of each is the exact accepted concept. No existing game resource, CSV or main documentation is replaced.

Proposed IDs / sprite_set: HUNGRY_VOID / sprites/bosses/hungry_void; LESHEN / sprites/bosses/leshen; BEER_SAURUS / sprites/bosses/beer_saurus; CTHULHU_HAMSTER / sprites/bosses/cthulhu_hamster. Reconcile with current bosses.csv and boss_attacks.csv at documentation integration; no attack mechanics or balancing are defined here.

Production method: nearest-neighbor local pixel deformation and manual drawing/composition of poses and debris; no generated high-resolution image downsizing. The void intentionally contracts on death; other bosses retain recognizable parts. Concept pixels at the canvas edge are inherited; no padding added to the 50×60 contract.

[All bosses](bosses-v01-overview.png) · [Arena comparison](bosses-v01-map-preview.png) · [Full map example](bosses-v01-full-map.png). These are static composites, not LibGDX output.
