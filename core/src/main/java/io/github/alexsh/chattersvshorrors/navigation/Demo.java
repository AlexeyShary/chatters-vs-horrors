package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.characters.Catalog;
import io.github.alexsh.chattersvshorrors.characters.Progression;
import java.nio.file.Path;
import java.util.*;

import static io.github.alexsh.chattersvshorrors.navigation.Navigation.*;

public final class Demo {
    public record Options(int count, long seed) {
        public static Options parse(String[] args) {
            if (args.length > 3) throw new IllegalArgumentException("Usage: --demo [count [seed]]");
            int count = args.length >= 2 ? Integer.parseInt(args[1]) : 10;
            if (count < 1 || count > 30) throw new IllegalArgumentException("Demo requires 1 to 30 heroes");
            return new Options(count, args.length > 2 ? Long.parseLong(args[2]) : 42);
        }
    }

    public record Actor(int id, Point feet, int direction, boolean walking, long since,
                        String target, String spriteSet, List<Point> trace) {
        public Point position(double fraction) {
            double length = 0;
            for (int i=1;i<trace.size();i++) length += trace.get(i-1).distance(trace.get(i));
            double left = length * fraction;
            for (int i=1;i<trace.size();i++) {
                Point a = trace.get(i-1), b = trace.get(i);
                if (left <= a.distance(b)) return a.towards(b,left);
                left -= a.distance(b);
            }
            return feet;
        }
    }

    public record Frame(long tick, long published, List<Actor> actors) {}

    static final class Hero {
        final int id;
        Point feet;
        Direction facing = Direction.DOWN;
        final Deque<Point> path = new ArrayDeque<>();
        Target goal;
        boolean returning;
        long release, since;
        int visits;
        boolean walking;

        final Progression character;

        Hero(int id, Point feet, Progression character) {
            this.character = character;
            this.id = id;
            this.feet = feet;
        }

        List<Point> move(double budget) {
            var trace = new ArrayList<Point>();
            trace.add(feet);
            while (!path.isEmpty() && budget > 0) {
                Point next = path.getFirst();
                double length = feet.distance(next);
                if (length > 0) {
                    double dx = next.x()-feet.x(), dy = next.y()-feet.y();
                    facing = Math.abs(dx)>Math.abs(dy) ? (dx>0 ? Direction.RIGHT : Direction.LEFT)
                        : (dy>0 ? Direction.TOP : Direction.DOWN);
                    feet = feet.towards(next,budget);
                    trace.add(feet);
                }
                if (length <= budget) path.removeFirst();
                budget -= length;
            }
            return List.copyOf(trace);
        }
    }

    final Navigation nav;
    final List<Hero> heroes = new ArrayList<>();
    final Map<String,Integer> owners = new HashMap<>();
    private final SplittableRandom random;
    private volatile Frame frame;

    public Demo(Path assets, String[] args) {
        this(assets,args,Catalog.load(assets,false));
    }

    public Demo(Path assets, String[] args, Catalog catalog) {
        Options options = Options.parse(args);
        nav = Navigation.load(assets,catalog);
        random = new SplittableRandom(options.seed());
        System.out.println("Demo heroes="+options.count()+" seed="+options.seed());
        for (int i=1;i<=options.count();i++) {
            var profile = catalog.generate(random);
            heroes.add(new Hero(i,nav.spawns.get(random.nextInt(nav.spawns.size())),profile));
            var personality = profile.snapshot().personality();
            System.out.println("HERO id="+i+" class="+profile.snapshot().job().id()+" personality="+personality.id()
                +" level="+profile.level()+" xp="+profile.xp()+" hp="+profile.hp()+" "+profile.stats()
                +" weights(HUNT,FISH,DRINK)="+personality.weight("HUNT")+","+personality.weight("FISH")
                +","+personality.weight("DRINK"));
        }
        frame = new Frame(0,System.nanoTime(),heroes.stream().map(h -> actor(h,List.of(h.feet))).toList());
    }

    public Frame frame() { return frame; }

    private static Actor actor(Hero h,List<Point> trace) {
        return new Actor(h.id,h.feet,h.facing.ordinal(),h.walking,h.since,
            h.goal==null ? "-" : h.goal.id(),h.character.snapshot().job().spriteSet(),trace);
    }

    boolean reserve(Hero h, Target target) {
        if (h.goal!=null || owners.containsKey(target.id())) return false;
        var path = nav.grid.route(h.feet,target.point());
        if (path.isEmpty()) return false;
        owners.put(target.id(), h.id);
        h.goal = target;
        h.path.addAll(path);
        return true;
    }

    void cancel(Hero h) {
        if (h.goal!=null) owners.remove(h.goal.id(),h.id);
        h.goal = null;
        h.path.clear();
        h.release = 0;
    }

    void remove(Hero h) {
        cancel(h);
        heroes.remove(h);
    }

    private void choose(Hero h) {
        var free = new EnumMap<Activity,List<Target>>(Activity.class);
        for (Target t : nav.targets) {
            if ((t.activity()==Activity.REST)==h.returning && !owners.containsKey(t.id()))
                free.computeIfAbsent(t.activity(),ignored -> new ArrayList<>()).add(t);
        }
        if (free.isEmpty()) return;
        var personality = h.character.snapshot().personality();
        Activity activity = h.returning ? Activity.REST : Catalog.pick(List.copyOf(free.keySet()),
            type -> personality.weight(type.name()),random.nextDouble()).orElse(null);
        if (activity==null) return;
        var places = free.get(activity);
        reserve(h,places.get(random.nextInt(places.size())));
    }

    // Only the simulation thread changes paths or reservations.
    public void tick(long tick) {
        var actors = new ArrayList<Actor>();
        for (var h : heroes) {
            if (h.release!=0 && tick>=h.release) {
                cancel(h);
                h.returning = !h.returning;
            }
            if (h.goal==null) choose(h);
            var trace = h.move(nav.speed/10);
            if (h.goal!=null && h.path.isEmpty() && h.release==0) {
                h.facing = h.goal.direction();
                h.release = tick+10;
                h.visits++;
            }
            if (h.walking != !h.path.isEmpty()) {
                h.walking = !h.path.isEmpty();
                h.since = tick;
            }
            actors.add(actor(h,trace));
        }
        frame = new Frame(tick,System.nanoTime(),List.copyOf(actors));
        if (tick==1 || tick==100 || tick==300 || tick==600)
            System.out.println("DEMO tick="+tick+" actors="+actors);
    }
}
