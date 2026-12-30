package io.github.alexsh.chattersvshorrors;

import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

record WorldMap(List<Atlas> atlases, List<Placement> placements) {
    static final int WIDTH = 800, HEIGHT = 450;

    record Atlas(Path image, int width, int height, int columns, int count) {}

    record Frame(int index, int duration) {}

    record Tile(Atlas atlas, int index, List<Frame> frames, int cycle) {
        int frameAt(long millis) {
            if (frames.isEmpty()) return index;
            long time = millis % cycle;
            for (var frame : frames) {
                time -= frame.duration();
                if (time < 0) return frame.index();
            }
            throw new IllegalStateException("Invalid cycle for " + atlas.image());
        }
    }

    record Placement(String layer, int id, Tile tile, float x, float y, float width, float height) {
        static final Comparator<Placement> DEPTH = Comparator.comparingDouble(Placement::y)
            .reversed().thenComparingInt(Placement::id);
    }
}
