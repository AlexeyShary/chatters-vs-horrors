package io.github.alexsh.chattersvshorrors.navigation;

import io.github.alexsh.chattersvshorrors.characters.Catalog;
import io.github.alexsh.chattersvshorrors.events.*;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.*;

public final class Balance {
    static final class Sample {
        long aliveTicks, occupied, deathTicks, ended, victories, deadXp;
        final Map<Integer,Integer> born = new HashMap<>();
        final Map<Integer,Integer> wins = new HashMap<>();
        void death(Demo.Hero h,long tick) {
            deathTicks += tick-born.getOrDefault(h.id,0);
            ended++;
            victories += wins.getOrDefault(h.id,0);
            deadXp += h.character.xp();
        }
        final Map<String,Integer> events = new TreeMap<>();
    }
    private record Result(int seed,int round,String boss,int entered,int peacefulDeaths,int lost,int ticks,int xp,int effects,
                          Map<String,Integer> events,long aliveTicks,long occupied,long deathTicks,long ended,long victories,long gain) {}
    private final int count;
    private Balance(int count) { this.count = count; }

    private final Path assets = Path.of(System.getProperty("assetsDir"));
    private final Catalog heroes = Catalog.load(assets,true);
    private final EventData data = EventData.load(assets,true);
    private final Combat combat = Combat.load(assets,true);
    private final BossData bosses = BossData.load(assets,data,true);

    private List<Result> run(int seed,int rounds,boolean refill) {
        var args = new ArrayList<>(List.of("--demo",""+count,""+seed,"--timer","420"));
        if (refill) args.add("--refill");
        var demo = new Demo(assets,args.toArray(String[]::new),heroes,data,combat,bosses);
        var results = new ArrayList<Result>();
        int tick = 0, lastId = count;
        var sample = new Sample();
        demo.sample = sample;
        for (int i=1;i<=rounds;i++) {
            sample.events.clear();
            sample.aliveTicks = sample.occupied = sample.deathTicks = sample.ended = sample.victories = sample.deadXp = 0;
            long previous = demo.heroes.stream().mapToLong(h -> h.character.xp()).sum();
            int start = tick;
            while (tick<start+4200) {
                sample.aliveTicks += demo.heroes.size();
                if (tick-start<4050) sample.occupied += demo.owners.size();
                demo.tick(++tick);
                if (refill && !demo.heroes.isEmpty()) {
                    int latest = demo.heroes.getLast().id;
                    while (lastId<latest) sample.born.put(++lastId,tick);
                }
            }
            int entered = demo.heroes.size();
            int peacefulDeaths = (int)sample.ended;
            int xp = demo.heroes.stream().mapToInt(h -> (int)h.character.xp()).sum();
            int effects = demo.heroes.stream().mapToInt(h -> h.character.snapshot().effects().size()).sum();
            String boss = demo.cycle.battle==null ? "SKIP" : demo.cycle.battle.view().sprites();
            while (demo.cycle.battle!=null) {
                if (tick-start>16200) throw new IllegalStateException("Long battle seed "+seed);
                sample.aliveTicks += demo.heroes.size();
                demo.tick(++tick);
            }
            for (var h : demo.heroes) sample.wins.merge(h.id,1,Integer::sum);
            long gain = sample.deadXp+demo.heroes.stream().mapToLong(h -> h.character.xp()).sum()-previous;
            results.add(new Result(seed,i,boss,entered,peacefulDeaths,entered-demo.heroes.size(),tick-start-4200,xp,effects,Map.copyOf(sample.events),
                sample.aliveTicks,sample.occupied,sample.deathTicks,sample.ended,sample.victories,gain));
        }
        return results;
    }

    private void report(String key,List<Result> rows) {
        var events = new TreeMap<String,Integer>();
        rows.forEach(r -> r.events.forEach((k,v) -> events.merge(k,v,Integer::sum)));
        double n = rows.size();
        double entered = rows.stream().mapToInt(Result::entered).sum();
        System.out.printf(Locale.ROOT,"BAL %s n=%d peace=%.2f boss=%.2f seconds=%.1f wipe=%d xp=%.1f effects=%.2f %s%n",
            key,rows.size(),100*rows.stream().mapToInt(Result::peacefulDeaths).sum()/(count*n),
            rows.stream().filter(r -> r.entered>0).mapToDouble(r -> 100d*r.lost/r.entered).average().orElse(0),
            rows.stream().mapToInt(Result::ticks).average().orElse(0)/10,
            rows.stream().filter(r -> r.entered>0 && r.lost==r.entered).count(),
            rows.stream().mapToInt(Result::xp).sum()/entered,rows.stream().mapToInt(Result::effects).sum()/entered,events);
    }

    public static void main(String[] args) {
        String sizes = args.length>3 ? args[3] : "30";
        for (String size : sizes.split(",")) new Balance(Integer.parseInt(size)).series(args);
    }

    private void series(String[] args) {
        boolean refill = args.length>4 && args[4].equals("--refill");
        int n = Integer.parseInt(args[0]), rounds = args.length>1 ? Integer.parseInt(args[1]) : 1;
        boolean replenish = rounds>1 || refill;
        int first = args.length>2 ? Integer.parseInt(args[2]) : 0;
        if (n<1 || rounds<1) throw new IllegalArgumentException("Expected positive seeds and rounds");
        System.out.printf("BAL heroes=%d firstSeed=%d seeds=%d rounds=%d refill=%b timer=420%n",count,first,n,rounds,replenish);
        var rows = IntStream.range(first,first+n).parallel().mapToObj(s -> run(s,rounds,replenish))
            .flatMap(List::stream).toList();
        report("all",rows);
        double deaths = rows.stream().mapToLong(Result::ended).sum();
        var losses = rows.stream().filter(r -> r.entered>0).mapToDouble(r -> 100d*r.lost/r.entered).sorted().toArray();
        System.out.printf(Locale.ROOT,"BAL xp/min=%.2f reserved=%.2f lifeSeconds=%.1f winsBeforeDeath=%.2f deaths=%.0f%n",
            rows.stream().mapToLong(Result::gain).sum()*600d/rows.stream().mapToLong(Result::aliveTicks).sum(),
            rows.stream().mapToLong(Result::occupied).average().orElse(0)/4050,
            rows.stream().mapToLong(Result::deathTicks).sum()/10d/deaths,
            rows.stream().mapToLong(Result::victories).sum()/deaths,deaths);
        if (losses.length>0) System.out.printf(Locale.ROOT,"BAL boss p10=%.1f p50=%.1f p90=%.1f%n",
            losses[losses.length/10],losses[losses.length/2],losses[losses.length*9/10]);
        rows.stream().collect(Collectors.groupingBy(Result::boss)).forEach(this::report);
        if (rounds>1) rows.stream().collect(Collectors.groupingBy(Result::round)).forEach((i,r) -> report("round"+i,r));
    }
}
