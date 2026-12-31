package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.characters.Catalog;
import io.github.alexsh.chattersvshorrors.characters.Progression;
import io.github.alexsh.chattersvshorrors.events.Attempt;
import io.github.alexsh.chattersvshorrors.events.EventData;
import io.github.alexsh.chattersvshorrors.events.Rest;
import io.github.alexsh.chattersvshorrors.events.Combat;
import io.github.alexsh.chattersvshorrors.events.BossData;
import java.nio.file.Path;
import java.util.*;

import static io.github.alexsh.chattersvshorrors.navigation.Navigation.*;

public final class Demo {
    public record Options(int count, long seed, Integer timer) {
        public static Options parse(String[] args) {
            var positional = new ArrayList<String>();
            Integer timer = null;
            for (int i=1;i<args.length;i++) {
                if (args[i].equals("--timer") && args[0].equals("--demo")) {
                    if (timer!=null || ++i==args.length)
                        throw new IllegalArgumentException("Specify --timer once with seconds or mm:ss");
                    timer = HorrorCycle.parseTimer(args[i]);
                } else positional.add(args[i]);
            }
            if (positional.size()>2) throw new IllegalArgumentException("Usage: "+args[0]+" [count [seed]]");
            int count = positional.isEmpty() ? 10 : Integer.parseInt(positional.getFirst());
            if (count < 1 || count > 30) throw new IllegalArgumentException("Demo requires 1 to 30 heroes");
            return new Options(count,positional.size()==2 ? Long.parseLong(positional.getLast()) : 42,timer);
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

    public record Label(String nick,String description,long level,boolean corrupted,
                        long hp,long maxHp,long xp,Attempt.State state) {}
    public record Enemy(int id,Point feet,int direction,boolean walking,long since,String sprites,long hp) {}
    public record Hit(Point feet,long damage,long tick,int attacker) {}
    public record CombatFrame(List<Enemy> enemies,List<Hit> hits) {
        public static final CombatFrame EMPTY = new CombatFrame(List.of(),List.of());
    }
    public record Flash(EventData.Effect effect, Point anchor, long tick) {
        public double left(int width) { return anchor.x()+effect.dx()-width/2d; }
        public double bottom() { return anchor.y()+effect.dy(); }
    }
    public record Corpse(int id, Point feet, String spriteSet, long since) {}
    public record Frame(long tick, long published, List<Actor> actors, Map<Integer,Label> labels,
                        List<String> messages, List<Flash> flashes, List<Corpse> corpses,CombatFrame combat,
                        HorrorCycle.Snapshot cycle) {}

    public static boolean accepts(String[] args) {
        return args.length>0 && (args[0].equals("--navigation") || usesEvents(args));
    }

    private static boolean usesEvents(String[] args) {
        return args.length>0 && Set.of("--demo","--cycle","--boss","--events","--camp","--fishing","--hunt","--tavern").contains(args[0]);
    }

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
        Attempt attempt;
        Duel duel;
        Rest rest;
        boolean finished;
        boolean fightingBoss;
        long celebrateUntil;

        Attempt.State state() {
            if (fightingBoss) return Attempt.State.BOSS_COMBAT;
            if (celebrateUntil!=0) return Attempt.State.CELEBRATING;
            if (duel!=null && !duel.started()) return Attempt.State.MOVING;
            if (rest!=null) return Attempt.State.RESTING;
            if (attempt!=null) return attempt.state();
            if (finished) return Attempt.State.CANCELLED;
            if (walking) return Attempt.State.MOVING;
            return returning ? Attempt.State.TO_CAMP : Attempt.State.IDLE;
        }

        String nick() { return "Hero"+id; }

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
    final long seed;
    final List<Hero> heroes = new ArrayList<>();
    final Map<String,Integer> owners = new HashMap<>();
    private final SplittableRandom random;
    private volatile Frame frame;
    private final EventRun events;
    private final HorrorCycle cycle;
    final BossData bosses;

    public Demo(Path assets, String[] args) {
        this(assets,args,Catalog.load(assets,false));
    }

    public Demo(Path assets, String[] args, Catalog catalog) {
        this(assets,args,catalog,usesEvents(args) ? EventData.load(assets,false) : null);
    }

    public Demo(Path assets, String[] args, Catalog catalog, EventData data) {
        this(assets,args,catalog,data,usesEvents(args) ? Combat.load(assets,false) : null);
    }

    public Demo(Path assets,String[] args,Catalog catalog,EventData data,Combat combat) {
        this(assets,args,catalog,data,combat,args.length>0 && Set.of("--boss","--demo","--cycle").contains(args[0])
            ? BossData.load(assets,data,false) : null);
    }

    public Demo(Path assets,String[] args,Catalog catalog,EventData data,Combat combat,BossData bosses) {
        this.bosses = bosses;
        boolean scripted = usesEvents(args) && !args[0].equals("--demo");
        Options options = scripted ? new Options(switch (args[0]) {
            case "--fishing" -> 14;
            case "--hunt" -> 11;
            case "--tavern" -> 23;
            default -> 30;
        },42,null) : Options.parse(args);
        nav = Navigation.load(assets,catalog);
        events = usesEvents(args) ? new EventRun(args,data,combat,options.seed()) : null;
        cycle = events!=null && (events.mixed || events.cycling || events.immediate)
            ? HorrorCycle.load(assets.resolve("data/simulation.csv"),events.cycling,options.timer()) : null;
        seed = options.seed();
        random = new SplittableRandom(seed);
        System.out.println("Demo heroes="+options.count()+" seed="+options.seed());
        for (int i=1;i<=options.count();i++) {
            var profile = catalog.generate(random);
            var hero = new Hero(i,nav.spawns.get(random.nextInt(nav.spawns.size())),profile);
            if (events!=null && events.camp) {
                hero.returning = true;
                profile.setHp(Math.max(1,profile.stats().maxHp()/4));
            }
            heroes.add(hero);
            var personality = profile.snapshot().personality();
            System.out.println("HERO id="+i+" class="+profile.snapshot().job().id()+" personality="+personality.id()
                +" level="+profile.level()+" xp="+profile.xp()+" hp="+profile.hp()+" "+profile.stats()
                +" weights(HUNT,FISH,DRINK)="+personality.weight("HUNT")+","+personality.weight("FISH")
                +","+personality.weight("DRINK"));
        }
        if (events!=null && events.immediate) cycle.immediate(this,events);
        publish(0,heroes.stream().map(h -> actor(h,List.of(h.feet))).toList());
    }

    private void publish(long tick,List<Actor> actors) {
        var labels = new HashMap<Integer,Label>();
        boolean en = events!=null && events.english;
        for (Hero h : heroes) {
            var c = h.character;
            var job = c.snapshot().job();
            var personality = c.snapshot().personality();
            String description = (en ? job.englishName() : job.fields().get("name"))+" "
                +(en ? personality.englishName() : personality.fields().get("name"));
            labels.put(h.id,new Label(h.nick(),description,c.level(),!c.snapshot().effects().isEmpty(),
                c.hp(),c.stats().maxHp(),c.xp(),h.state()));
        }
        frame = new Frame(tick,System.nanoTime(),List.copyOf(actors),Map.copyOf(labels),
            events==null ? List.of() : events.journal.lines(),events==null ? List.of() : List.copyOf(events.flashes),
            events==null ? List.of() : List.copyOf(events.corpses),
            events==null ? CombatFrame.EMPTY : events.combatFrame(),
            cycle==null ? HorrorCycle.Snapshot.OFF : cycle.snapshot(this,tick));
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
        h.rest = null;
    }

    void remove(Hero h) {
        cancel(h);
        heroes.remove(h);
    }

    private void choose(Hero h) {
        var free = new EnumMap<Activity,List<Target>>(Activity.class);
        for (Target t : nav.targets) {
            if (events!=null && events.tavern && !h.returning && t.activity()!=Activity.DRINK) continue;
            if (events!=null && events.fishing && !h.returning && t.activity()!=Activity.FISH) continue;
            if (events!=null && events.hunting && !h.returning && t.activity()!=Activity.HUNT) continue;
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
        if (events!=null && tick==events.alarm) events.cancelAll(this);
        boolean mobilized = cycle!=null && cycle.advance(this,events,tick);
        var traces = new HashMap<Integer,List<Point>>();
        for (var h : heroes) {
            if (mobilized && cycle.battle!=null) {
                traces.put(h.id,cycle.battle.move(h,tick,nav.speed/10));
                continue;
            }
            if (mobilized) {
                traces.put(h.id,h.move(nav.speed/10));
                h.walking = !h.path.isEmpty();
                if (!h.walking) h.facing = Hunt.direction(h.feet,nav.boss);
                continue;
            }
            if (h.celebrateUntil!=0) {
                if (tick<h.celebrateUntil) {
                    traces.put(h.id,List.of(h.feet));
                    continue;
                }
                h.celebrateUntil = 0;
                h.returning = true;
            }
            if (h.duel!=null) {
                traces.put(h.id,h.duel.move(h,tick,nav.speed/10));
                continue;
            }
            if (h.state()==Attempt.State.PVE_COMBAT) {
                var previous = h.feet;
                events.moveHunter(h,tick,nav.speed/10);
                traces.put(h.id,List.of(previous,h.feet));
                continue;
            }
            if (h.finished) {
                traces.put(h.id,List.of(h.feet));
                continue;
            }
            if (h.release!=0 && tick>=h.release) {
                cancel(h);
                h.returning = !h.returning;
            }
            if (h.goal==null) choose(h);
            var trace = h.move(nav.speed/10);
            if (h.goal!=null && h.path.isEmpty() && h.release==0 && h.attempt==null && h.rest==null) {
                h.facing = h.goal.direction();
                h.since = tick;
                if (events==null) h.release = tick+10;
                else events.arrive(h,tick);
                h.visits++;
            }
            if (h.walking != !h.path.isEmpty()) {
                h.walking = !h.path.isEmpty();
                h.since = tick;
            }
            traces.put(h.id,trace);
        }
        if (events!=null) {
            events.expireVisuals(tick);
            if (!mobilized) events.advance(this,tick);
            else cycle.fight(tick);
        }
        var actors = heroes.stream().map(h -> {
            var previous = frame.labels().get(h.id);
            if (previous!=null && previous.state()!=h.state()) h.since = tick;
            return actor(h,traces.get(h.id));
        }).toList();
        publish(tick,actors);
        if (tick==1 || tick==100 || tick==300 || tick==600)
            System.out.println("DEMO tick="+tick+" actors="+actors);
    }
}
