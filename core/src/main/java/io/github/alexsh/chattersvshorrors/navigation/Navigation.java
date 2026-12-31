package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.characters.Catalog;
import io.github.alexsh.chattersvshorrors.characters.Csv;
import com.badlogic.gdx.utils.XmlReader;
import com.badlogic.gdx.utils.XmlReader.Element;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

final class Navigation {
    enum Direction { DOWN, LEFT, RIGHT, TOP }
    enum Activity { REST, HUNT, FISH, DRINK }
    record Target(String id, Point point, Activity activity, Direction direction) {}
    final Grid grid = new Grid();
    final List<Target> targets = new ArrayList<>();
    final List<Point> spawns = new ArrayList<>();
    final BitSet arenaCells = new BitSet();
    final BitSet reachable;
    final double speed;
    final Region arena;
    final Point boss;
    private final Set<String> ids = new HashSet<>();
    private final Element map;

    static Navigation load(Path assets) {
        return load(assets,Catalog.load(assets,false));
    }

    static Navigation load(Path assets, Catalog catalog) {
        try {
            return new Navigation(assets,catalog);
        } catch (Exception e) {
            throw new IllegalArgumentException("Navigation " + assets + ": " + e.getMessage(), e);
        }
    }

    private Navigation(Path assets,Catalog catalog) throws IOException {
        var settings = Csv.read(assets.resolve("data/simulation.csv"),"id","value");
        var movement = settings.stream().filter(r -> r.required("id").equals("MOVE_SPEED_PIXELS_PER_SECOND"))
            .findFirst().orElseThrow(() -> settings.getFirst().error("id","missing MOVE_SPEED_PIXELS_PER_SECOND"));
        speed = movement.number("value",true).doubleValue();
        check(Double.isFinite(speed) && speed>0, "Invalid movement speed");
        double range = catalog.jobs().stream().filter(j -> j.id().equals("FIGHTER"))
            .findFirst().map(Catalog.Job::rangePixels).orElseGet(() ->
                catalog.jobs().stream().mapToDouble(Catalog.Job::rangePixels).min().orElseThrow());
        map = new XmlReader().parse(Files.readString(assets.resolve("maps/world.tmx")));
        check(map.getIntAttribute("width")==80 && map.getIntAttribute("height")==45
            && map.getIntAttribute("tilewidth")==10 && map.getIntAttribute("tileheight")==10
            && map.getAttribute("orientation").equals("orthogonal") && map.getIntAttribute("infinite",0)==0,
            "world.tmx expected finite orthogonal 80x45 map");
        var obstacles = new ArrayList<Region>();
        for (var o : objects("Collisions")) {
            Region shape = shape(o);
            obstacles.add(shape);
            grid.block(shape);
        }
        for (var o : objects("ActivityPoints")) {
            String id = id(o);
            try {
                targets.add(new Target(id, point(o), Activity.valueOf(prop(o,"activity")),
                    Direction.valueOf(prop(o,"direction"))));
            } catch (RuntimeException e) {
                throw new IllegalArgumentException(label(o) + " " + id + ": " + e.getMessage(), e);
            }
        }
        var rest = targets.stream().filter(t -> t.activity()==Activity.REST).toList();
        check(rest.size()==30, "ActivityPoints expected 30 REST");
        reachable = grid.reachable(rest.getFirst().point().cell());
        var all = List.copyOf(targets);
        targets.removeIf(t -> !available(t.id(), t.point()));
        check(rest.stream().allMatch(targets::contains), "ActivityPoints unreachable REST");
        check(targets.size()-30 > 30, "ActivityPoints need more than 30 reachable peaceful targets");
        for (var o : objects("SpawnPoints")) {
            String id = id(o);
            check(prop(o,"activity").equals("SPAWN_POINT"), label(o)+" invalid activity");
            Point p = point(o);
            if (available(id,p)) spawns.add(p);
        }
        check(!spawns.isEmpty(), "SpawnPoints no reachable spawn");
        validateTavern(all);
        Region area = null;
        Point spawn = null;
        for (var o : objects("BossArena")) {
            switch (id(o)) {
                case "BOSS_ARENA" -> area = shape(o);
                case "BOSS_SPAWN" -> spawn = point(o);
                default -> throw new IllegalArgumentException(label(o)+" unexpected ID");
            }
        }
        check(area != null && spawn != null && area.contains(spawn) && reachable.get(spawn.cell()),
            "BossArena requires reachable BOSS_SPAWN inside BOSS_ARENA");
        arena = area;
        boss = spawn;
        for (var obstacle : obstacles) check(!arena.overlaps(obstacle), "BossArena overlaps Collisions");
        reachable.stream().filter(c -> arena.contains(Point.center(c))).forEach(arenaCells::set);
        var entry = entrance(rest.getFirst().point());
        check(!entry.isEmpty(), "BossArena unreachable entrance");
        var melee = grid.search(entry.getLast().cell(), -1, c -> Point.center(c).distance(boss) <= range, arena);
        check(!melee.isEmpty(), "BossArena no reachable melee position");
    }

    List<Point> entrance(Point from) {
        return grid.search(from.cell(), -1, arenaCells::get, null);
    }

    List<Point> inside(int from, int to) {
        if (!arenaCells.get(from) || !arenaCells.get(to)) return List.of();
        return grid.search(from, to, c -> c==to, arena);
    }

    private boolean available(String id, Point p) {
        if (reachable.get(p.cell())) return true;
        System.err.println("Excluded unreachable marker " + id);
        return false;
    }

    Region tavern;
    record Arena(String id,Point a,Point b) {}
    final List<Arena> arenas = new ArrayList<>();

    private void validateTavern(List<Target> all) {
        var zones = objects("Zones");
        check(zones.size()==1 && id(zones.getFirst()).equals("TAVERN")
            && zones.getFirst().getChildByName("polygon")==null, "Zones expected TAVERN rectangle");
        tavern = shape(zones.getFirst());
        for (var t : all) if (t.activity()==Activity.DRINK)
            check(tavern.contains(t.point()), "ActivityPoints outside TAVERN " + t.id());
        Map<String, Map<String,Point>> pairs = new TreeMap<>();
        for (var o : objects("PvpPoints")) {
            String id = id(o), group = prop(o,"arena_id"), slot = prop(o,"slot");
            Point p = point(o);
            check(tavern.contains(p) && reachable.get(p.cell()), label(o)+" invalid position "+id);
            check(group.equals(group.toUpperCase(Locale.ROOT)) && Set.of("A","B").contains(slot)
                && pairs.computeIfAbsent(group,k -> new HashMap<>()).put(slot,p)==null, label(o)+" invalid pair");
        }
        check(pairs.size()==2, "PvpPoints expected two pairs");
        pairs.forEach((key,pair) -> check(pair.size()==2 && !pair.get("A").equals(pair.get("B"))
            && grid.clear(pair.get("A"),pair.get("B")), "PvpPoints incomplete or blocked "+key));
        pairs.forEach((key,pair) -> arenas.add(new Arena(key,pair.get("A"),pair.get("B"))));
    }

    private List<Element> objects(String name) {
        List<Element> result = new ArrayList<>();
        boolean found = false;
        for (Element group : map.getChildrenByName("objectgroup")) {
            if (!group.getAttribute("name","").equals(name)) continue;
            check(!found && group.getFloatAttribute("offsetx",0)==0 && group.getFloatAttribute("offsety",0)==0,
                name+" duplicate or offset layer");
            found = true;
            for (Element o : group.getChildrenByName("object")) {
                check(o.getFloatAttribute("rotation",0)==0, label(o)+" rotation unsupported");
                result.add(o);
            }
        }
        check(found,"Missing layer "+name);
        return result;
    }

    private static String label(Element o) {
        return o.getParent().getAttribute("name")+" #"+o.getAttribute("id","?");
    }

    private static String prop(Element o, String name) {
        Element properties = o.getChildByName("properties");
        if (properties != null) for (Element p : properties.getChildrenByName("property")) {
            if (name.equals(p.getAttribute("name","")) && "string".equals(p.getAttribute("type","string"))
                && !p.getAttribute("value","").isBlank()) return p.getAttribute("value");
        }
        throw new IllegalArgumentException(label(o)+" missing string "+name);
    }

    private String id(Element o) {
        String id = prop(o,"id");
        check(id.equals(id.toUpperCase(Locale.ROOT)) && ids.add(id), label(o)+" invalid or duplicate ID "+id);
        return id;
    }

    private static double number(Element o,String key) {
        return Double.parseDouble(o.getAttribute(key));
    }

    private static Point point(Element o) {
        check(o.getChildByName("point")!=null, label(o)+" expected point");
        Point p = new Point(number(o,"x"),450-number(o,"y"));
        check(p.x()>=0 && p.x()<800 && p.y()>0 && p.y()<=450, label(o)+" outside map");
        return p;
    }

    private static Region shape(Element o) {
        try {
            double x = number(o,"x"), y = number(o,"y");
            check(o.getAttribute("gid",null)==null,"Tile object unsupported");
            for (int i=0; i<o.getChildCount(); i++)
                check(Set.of("properties","polygon","ellipse").contains(o.getChild(i).getName()),"Unsupported geometry");
            Element poly = o.getChildByName("polygon");
            if (o.getChildByName("ellipse") != null) {
                check(poly == null && o.getParent().getAttribute("name").equals("Collisions"),"Unexpected ellipse");
                double h = number(o,"height");
                return Region.ellipse(x,450-y-h,number(o,"width"),h);
            }
            if (poly == null) {
                double h = number(o,"height");
                return Region.rectangle(x,450-y-h,number(o,"width"),h);
            }
            var vertices = new ArrayList<Point>();
            for (String pair : poly.getAttribute("points").trim().split("\\s+")) {
                String[] xy = pair.split(",");
                check(xy.length==2,"Invalid vertex");
                vertices.add(new Point(x+Double.parseDouble(xy[0]),450-(y+Double.parseDouble(xy[1]))));
            }
            return new Region(vertices);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException(label(o)+": "+ex.getMessage(),ex);
        }
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }
}
