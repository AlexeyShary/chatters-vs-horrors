package io.github.alexsh.chattersvshorrors.events;

import io.github.alexsh.chattersvshorrors.characters.Catalog;
import io.github.alexsh.chattersvshorrors.characters.Csv;
import io.github.alexsh.chattersvshorrors.characters.SpriteContract;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.util.*;

public record Combat(List<Monster> monsters,int playerInterval,int corpseTicks,double offset) {
    public record Monster(String id,String name,String english,long hp,long min,long max,long defense,
                          long dodge,double range,int interval,long xp,BigDecimal weight,String sprites) {
        public String title(boolean en) { return en && !english.isBlank() ? english : name; }
    }

    public Monster pick(double roll) {
        return Catalog.pick(monsters,Monster::weight,roll).orElseThrow();
    }

    // Zero denotes a dodge. Every successful hit inflicts at least one point.
    public static long hit(SplittableRandom rng,long min,long max,long defense,long dodge) {
        if (rng.nextDouble()<Math.clamp(dodge,0,100)/100d) return 0;
        long raw = min + rng.nextLong(max-min+1);
        return Math.max(1,BigDecimal.valueOf(raw).movePointRight(2)
            .divide(BigDecimal.valueOf(defense).add(BigDecimal.valueOf(100)),0,RoundingMode.HALF_UP)
            .longValueExact());
    }

    private static double distance(Csv.Row row,String key,double scale) {
        double n = row.number(key,true).doubleValue()*scale;
        if (!Double.isFinite(n) || n<=0) throw row.error(key,"invalid distance");
        return n;
    }

    private static int ticks(Csv.Row row,String key) {
        try {
            return row.number(key,true).movePointRight(1).intValueExact();
        } catch (ArithmeticException | IllegalArgumentException e) {
            throw row.error(key,row.required("id")+" expected positive whole ticks");
        }
    }

    public static Combat load(Path assets,boolean graphics) {
        var dir = assets.resolve("data");
        var rows = Csv.read(dir.resolve("monsters.csv"),"id","name","name_en","hp","min_attack","max_attack",
            "defense","dodge_chance","attack_range","attack_interval_seconds","xp","spawn_weight","sprite_set");
        var monsters = new ArrayList<Monster>();
        var ids = new HashSet<String>();
        for (var row : rows) {
            String id = row.required("id");
            if (!id.matches("[A-Z][A-Z0-9_]*") || !ids.add(id)) throw row.error("id","invalid or duplicate "+id);
            long min = row.integer("min_attack",true), max = row.integer("max_attack",true);
            if (max<min) throw row.error("max_attack","below minimum");
            long dodge = row.integer("dodge_chance",false);
            if (dodge>=100) throw row.error("dodge_chance","must be below 100");
            SpriteContract.monster(assets,row,graphics);
            monsters.add(new Monster(id,row.required("name"),row.fields().get("name_en"),row.integer("hp",true),
                min,max,row.integer("defense",false),dodge,distance(row,"attack_range",10),
                ticks(row,"attack_interval_seconds"),row.integer("xp",false),row.number("spawn_weight",false),
                row.required("sprite_set")));
        }
        if (monsters.stream().noneMatch(m -> m.weight.signum()>0))
            throw rows.getFirst().error("spawn_weight","no enabled monsters");
        var settings = Csv.read(dir.resolve("simulation.csv"),"id","value");
        var byId = new HashMap<String,Csv.Row>();
        for (var row : settings) {
            String key = row.required("id");
            if (byId.put(key,row)!=null) throw row.error("id","duplicate "+key);
        }
        for (String key : List.of("PLAYER_ATTACK_INTERVAL_SECONDS","MONSTER_CORPSE_SECONDS","MONSTER_SPAWN_DISTANCE_PIXELS"))
            if (!byId.containsKey(key)) throw settings.getFirst().error("id","missing "+key);
        var spawn = byId.get("MONSTER_SPAWN_DISTANCE_PIXELS");
        double offset;
        try {
            offset = distance(spawn,"value",1);
        } catch (IllegalArgumentException ex) {
            throw spawn.error("value","invalid MONSTER_SPAWN_DISTANCE_PIXELS");
        }
        return new Combat(List.copyOf(monsters),ticks(byId.get("PLAYER_ATTACK_INTERVAL_SECONDS"),"value"),
            ticks(byId.get("MONSTER_CORPSE_SECONDS"),"value"),offset);
    }
}
