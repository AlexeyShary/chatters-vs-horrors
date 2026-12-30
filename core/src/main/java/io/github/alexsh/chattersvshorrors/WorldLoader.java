package io.github.alexsh.chattersvshorrors;

import com.badlogic.gdx.utils.XmlReader;
import com.badlogic.gdx.utils.XmlReader.Element;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static io.github.alexsh.chattersvshorrors.WorldMap.*;

final class WorldLoader {
    private final Map<Integer, Tile> tiles = new HashMap<>();
    private final List<Atlas> atlases = new ArrayList<>();
    private final List<Placement> placements = new ArrayList<>();

    static WorldMap load(Path file) {
        try {
            return new WorldLoader().read(file.toAbsolutePath().normalize());
        } catch (Exception e) {
            throw new IllegalArgumentException("Map " + file + ": " + e.getMessage(), e);
        }
    }

    private static Element xml(Path path) throws IOException {
        return new XmlReader().parse(Files.readString(path));
    }

    private WorldMap read(Path path) throws IOException {
        Element map = xml(path);
        if (!"map".equals(map.getName()) || !"orthogonal".equals(map.getAttribute("orientation"))
            || map.getIntAttribute("infinite", 0) != 0 || map.getIntAttribute("width") != 80
            || map.getIntAttribute("height") != 45 || map.getIntAttribute("tilewidth") != 10
            || map.getIntAttribute("tileheight") != 10) {
            throw new IllegalArgumentException("Expected finite orthogonal 80x45 map with 10px tiles");
        }
        for (Element ref : map.getChildrenByName("tileset")) {
            Path tsx = path.resolveSibling(ref.getAttribute("source")).normalize();
            try {
                readAtlas(tsx, ref.getIntAttribute("firstgid"));
            } catch (Exception e) {
                throw new IllegalArgumentException(tsx + ": " + e.getMessage(), e);
            }
        }
        for (String name : List.of("Ground", "Decoration", "YSort", "Foreground")) {
            boolean objects = name.equals("YSort");
            Element layer = null;
            for (Element candidate : map.getChildrenByName(objects ? "objectgroup" : "layer")) {
                if (!name.equals(candidate.getAttribute("name", ""))) continue;
                if (layer != null) throw new IllegalArgumentException("Duplicate layer " + name);
                layer = candidate;
            }
            if (layer == null) throw new IllegalArgumentException("Missing layer " + name);
            try {
                if (objects) readObjects(layer);
                else readGrid(layer, name);
            } catch (RuntimeException e) {
                throw new IllegalArgumentException(name + ": " + e.getMessage(), e);
            }
        }
        return new WorldMap(List.copyOf(atlases), List.copyOf(placements));
    }

    private void readAtlas(Path path, int first) throws IOException {
        Element set = xml(path);
        Element image = Objects.requireNonNull(set.getChildByName("image"), "Missing image");
        Path png = path.resolveSibling(image.getAttribute("source")).normalize();
        if (!Files.isRegularFile(png)) throw new IOException("Missing image " + png);
        Atlas atlas = new Atlas(png, set.getIntAttribute("tilewidth"), set.getIntAttribute("tileheight"),
            set.getIntAttribute("columns"), set.getIntAttribute("tilecount"));
        if (first < 1 || atlas.width() < 1 || atlas.height() < 1 || atlas.columns() < 1
            || atlas.count() < 1 || atlas.columns() * atlas.width() != image.getIntAttribute("width")
            || (long) atlas.count() * atlas.height() > (long) atlas.columns() * image.getIntAttribute("height")) {
            throw new IllegalArgumentException("Invalid atlas grid " + png);
        }
        atlases.add(atlas);
        for (int i = 0; i < atlas.count(); i++) {
            if (tiles.put(first + i, new Tile(atlas, i, List.of(), 0)) != null)
                throw new IllegalArgumentException("Overlapping GID " + (first + i));
        }
        for (Element tile : set.getChildrenByName("tile")) {
            Element animation = tile.getChildByName("animation");
            if (animation == null) continue;
            int id = tile.getIntAttribute("id");
            List<Frame> frames = new ArrayList<>();
            int cycle = 0;
            for (Element f : animation.getChildrenByName("frame")) {
                Frame frame = new Frame(f.getIntAttribute("tileid"), f.getIntAttribute("duration"));
                if (frame.index() < 0 || frame.index() >= atlas.count() || frame.duration() <= 0)
                    throw new IllegalArgumentException("Invalid frame for tile " + id);
                frames.add(frame);
                cycle = Math.addExact(cycle, frame.duration());
            }
            if (id < 0 || id >= atlas.count() || frames.isEmpty())
                throw new IllegalArgumentException("Invalid animation " + id);
            tiles.put(first + id, new Tile(atlas, id, List.copyOf(frames), cycle));
        }
    }

    private Tile tile(int gid) {
        Tile tile = tiles.get(gid);
        if (tile == null) throw new IllegalArgumentException("Unknown GID " + gid);
        return tile;
    }

    private void readGrid(Element layer, String name) {
        Element data = Objects.requireNonNull(layer.getChildByName("data"), "Missing tile data");
        if (!"csv".equals(data.getAttribute("encoding")) || layer.getIntAttribute("width") != 80
            || layer.getIntAttribute("height") != 45) throw new IllegalArgumentException("Expected 80x45 CSV");
        String[] cells = data.getText().trim().split(",");
        if (cells.length != 80 * 45) throw new IllegalArgumentException("Wrong cell count " + cells.length);
        for (int i = 0; i < cells.length; i++) {
            int gid = Integer.parseInt(cells[i].trim());
            if (gid == 0) continue;
            Tile tile = tile(gid);
            // Tiled anchors an oversized layer tile at the bottom left of its cell.
            placements.add(new Placement(name, 0, tile, i % 80 * 10, HEIGHT - (i / 80 + 1) * 10,
                tile.atlas().width(), tile.atlas().height()));
        }
    }

    private void readObjects(Element layer) {
        List<Placement> objects = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        for (Element obj : layer.getChildrenByName("object")) {
            int id = obj.getIntAttribute("id");
            try {
                Tile tile = tile(obj.getIntAttribute("gid"));
                float w = obj.getFloatAttribute("width", tile.atlas().width());
                float h = obj.getFloatAttribute("height", tile.atlas().height());
                float x = obj.getFloatAttribute("x") - w / 2;
                float y = HEIGHT - obj.getFloatAttribute("y");
                if (!ids.add(id) || obj.getFloatAttribute("rotation", 0) != 0 || w <= 0 || h <= 0
                    || !Float.isFinite(x + y + w + h)) throw new IllegalArgumentException("Invalid geometry or duplicate ID");
                objects.add(new Placement("YSort", id, tile, x, y, w, h));
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Object " + id + ": " + e.getMessage(), e);
            }
        }
        objects.sort(Placement.DEPTH);
        placements.addAll(objects);
    }
}
