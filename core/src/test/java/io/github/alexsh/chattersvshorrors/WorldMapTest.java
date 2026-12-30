package io.github.alexsh.chattersvshorrors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class WorldMapTest {
    private static final Path FILE = Path.of(System.getProperty("assetsDir"), "maps/world.tmx");
    private static final WorldMap MAP = WorldLoader.load(FILE);

    @Test
    void externalMapAndVisualLayersOnly() {
        assertEquals(28, MAP.atlases().size());
        assertEquals(28, MAP.atlases().stream().map(WorldMap.Atlas::image).distinct().count());
        assertEquals(List.of("Ground", "Decoration", "YSort"),
            MAP.placements().stream().map(WorldMap.Placement::layer).distinct().toList());
        assertEquals(3600, MAP.placements().stream().filter(p -> p.layer().equals("Ground")).count());
        assertEquals(255, MAP.placements().stream().filter(p -> p.layer().equals("Decoration")).count());
        var counts = MAP.placements().stream().collect(Collectors.groupingBy(
            p -> p.layer() + "/" + p.tile().atlas().image().getFileName(), Collectors.counting()));
        assertEquals(76L, counts.get("Ground/tavern_walls.png"));
        assertEquals(1L, counts.get("Decoration/cave_entrance.png"));
        assertEquals(39L, counts.get("Decoration/cemetery_fence.png"));
        assertEquals(1L, counts.get("Decoration/cemetery_gate.png"));
        assertEquals(4L, counts.get("YSort/cave_marks.png"));
    }

    @Test
    void bottomCenterAndStableDepth() {
        var items = MAP.placements().stream().filter(p -> p.layer().equals("YSort")).toList();
        assertEquals(313, items.size());
        assertEquals(313, items.stream().map(WorldMap.Placement::id).distinct().count());
        for (int i = 1; i < items.size(); i++) {
            var a = items.get(i - 1);
            var b = items.get(i);
            assertTrue(a.y() > b.y() || (a.y() == b.y() && a.id() < b.id()));
        }
        var barrel = items.stream().filter(p -> p.id() == 272).findFirst().orElseThrow();
        assertEquals(738.758, barrel.x() + barrel.width() / 2, 0.001);
        assertEquals(221.152, barrel.y(), 0.001);
        assertEquals(30, barrel.width());
        assertEquals(27.2727, barrel.height(), 0.0001);
        var earlier = new WorldMap.Placement("YSort", 1, barrel.tile(), 0, barrel.y(), 30, 30);
        assertTrue(WorldMap.Placement.DEPTH.compare(earlier, barrel) < 0);
    }

    @Test
    void everyAnimationRespectsFrameBoundaries() {
        var animated = MAP.placements().stream().map(WorldMap.Placement::tile)
            .filter(t -> t.cycle() > 0).distinct().toList();
        assertTrue(animated.stream().anyMatch(t -> t.atlas().image().endsWith("cave_entrance.png")));
        assertTrue(MAP.placements().stream().anyMatch(p -> p.layer().equals("YSort") && p.tile().cycle() > 0));
        for (var tile : animated) {
            long time = 0;
            for (var frame : tile.frames()) {
                assertEquals(frame.index(), tile.frameAt(time));
                time += frame.duration();
                assertEquals(frame.index(), tile.frameAt(time - 1));
            }
            assertEquals(tile.frameAt(0), tile.frameAt(time));
            assertEquals(tile.frameAt(0), tile.frameAt(2 * time));
        }
    }

    @Test
    void externalFilesAndDiagnostics(@TempDir Path root) throws IOException {
        var file = Main.mapPath(root);
        Files.createDirectories(file.getParent());
        missing(file, "world.tmx");
        String source = Files.readString(FILE);
        Path tsx = file.resolveSibling("tilesets/terrain/terrain.tsx");
        Files.writeString(file, source);
        missing(file, "terrain.tsx");
        Files.createDirectories(tsx.getParent());
        Path terrain = FILE.resolveSibling("tilesets/terrain");
        Files.copy(terrain.resolve("terrain.tsx"), tsx);
        missing(file, "terrain.png");
    }

    private static void missing(Path file, String name) {
        var ex = assertThrows(IllegalArgumentException.class, () -> WorldLoader.load(file));
        assertTrue(ex.getMessage().contains(name), ex.getMessage());
    }

    @Test
    void changedFilesAreReadAndForegroundIsLast(@TempDir Path root) throws IOException {
        Path copy = root.resolve("assets/maps");
        try (var files = Files.walk(FILE.getParent())) {
            for (Path path : files.toList()) {
                Path target = copy.resolve(FILE.getParent().relativize(path));
                if (Files.isDirectory(path)) Files.createDirectories(target);
                else Files.copy(path, target);
            }
        }
        Path file = Main.mapPath(root);
        assertEquals(file, Main.mapPath(root.resolve("assets")));
        String xml = Files.readString(file);
        int start = xml.indexOf("<data", xml.indexOf("name=\"Foreground\""));
        int cell = xml.indexOf("0,", start);
        Files.writeString(file, (xml.substring(0, cell) + "1" + xml.substring(cell + 1))
            .replace("</map>", "<imagelayer name=\"REFERENCE\"/></map>"));
        var changed = WorldLoader.load(file);
        assertEquals(MAP.placements().size() + 1, changed.placements().size());
        assertEquals("Foreground", changed.placements().getLast().layer());
        assertEquals(440, changed.placements().getLast().y());
    }
}
