package io.github.alexsh.chattersvshorrors.events;

import io.github.alexsh.chattersvshorrors.characters.*;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.*;

public record BossData(List<Boss> bosses,double reaction) {
    public enum Target { BOSS_CENTER, RANDOM_PLAYER, RANDOM_PLAYERS }

    public record Attack(String id,Target target,int count,double radius,int warning,long damage,
                         int pause,BigDecimal weight,EventData.Effect effect) {}

    public record Boss(String id,String name,String english,long base,long perPlayer,long defense,
                       long dodge,BigDecimal weight,long xp,String sprites,List<Attack> attacks) {
        public String title(boolean en) { return en && !english.isBlank() ? english : name; }
        public long health(int count) { return Math.addExact(base,Math.multiplyExact(perPlayer,count)); }
        public Attack pick(double roll) { return Catalog.pick(attacks,Attack::weight,roll).orElseThrow(); }
    }

    public Boss pick(double roll) { return Catalog.pick(bosses,Boss::weight,roll).orElseThrow(); }

    private static String unique(Csv.Row row,Set<String> seen) {
        var id = row.required("id");
        if (!id.matches("[A-Z][A-Z0-9_]*") || !seen.add(id)) throw row.error("id","invalid or duplicate "+id);
        return id;
    }

    public static BossData load(Path assets,EventData data,boolean graphics) {
        var dir = assets.resolve("data");
        var rows = Csv.read(dir.resolve("bosses.csv"),"id","name","name_en","hp_base","hp_per_player",
            "defense","dodge_chance","spawn_weight","xp","sprite_set");
        var pools = new LinkedHashMap<String,List<Attack>>();
        var ids = new HashSet<String>();
        for (var row : rows) pools.put(unique(row,ids),new ArrayList<>());
        ids.clear();
        var file = dir.resolve("boss_attacks.csv");
        for (var row : Csv.read(file,"id","boss_id","area_shape","target_mode","target_count",
                "area_size","warning_seconds","damage","interval_seconds","weight","vfx_id")) {
            String id = unique(row,ids);
            var pool = pools.get(row.required("boss_id"));
            if (pool==null) throw row.error("boss_id","unknown boss for "+id);
            if (!row.required("area_shape").equals("CIRCLE")) throw row.error("area_shape","expected CIRCLE");
            Target mode;
            try { mode = Target.valueOf(row.required("target_mode")); }
            catch (IllegalArgumentException ex) { throw row.error("target_mode","invalid mode for "+id); }
            long count = row.integer("target_count",true);
            if ((mode!=Target.RANDOM_PLAYERS && count!=1) || count>Integer.MAX_VALUE)
                throw row.error("target_count","invalid count for "+mode);
            String effect = row.fields().get("vfx_id");
            if (!effect.isEmpty() && !data.effects().containsKey(effect))
                throw row.error("vfx_id","unknown effect "+effect);
            pool.add(new Attack(id,mode,(int)count,Combat.distance(row,"area_size",1),
                Combat.ticks(row,"warning_seconds"),row.integer("damage",true),Combat.ticks(row,"interval_seconds"),
                row.number("weight",false),data.effects().get(effect)));
        }
        var bosses = new ArrayList<Boss>();
        for (var row : rows) {
            var id = row.required("id");
            var attacks = pools.get(id);
            if (attacks.stream().noneMatch(a -> a.weight.signum()>0))
                throw row.error("id",file+" no enabled attacks for "+id);
            long dodge = row.integer("dodge_chance",false);
            if (dodge>=100) throw row.error("dodge_chance","must be below 100");
            SpriteContract.boss(assets,row,graphics);
            var boss = new Boss(id,row.required("name"),row.fields().get("name_en"),row.integer("hp_base",false),
                row.integer("hp_per_player",false),row.integer("defense",false),dodge,row.number("spawn_weight",false),
                row.integer("xp",false),row.required("sprite_set"),List.copyOf(attacks));
            try {
                if (boss.health(1)==0) throw row.error("hp_base","expected positive total HP");
                boss.health(30);
            } catch (ArithmeticException ex) {
                throw row.error("hp_per_player","total HP exceeds range");
            }
            bosses.add(boss);
        }
        if (bosses.stream().noneMatch(b -> b.weight.signum()>0))
            throw rows.getFirst().error("spawn_weight","no enabled bosses");
        var settings = Csv.read(dir.resolve("simulation.csv"),"id","value");
        String key = "BOSS_DODGE_REACTION_PERCENT";
        BigDecimal reaction = null;
        for (var row : settings) if (row.required("id").equals(key)) {
            if (reaction!=null) throw row.error("id","duplicate "+key);
            reaction = row.number("value",false);
            if (reaction.compareTo(BigDecimal.valueOf(100))>0) throw row.error("value",key+" exceeds 100");
        }
        if (reaction==null) throw settings.getFirst().error("id","missing "+key);
        return new BossData(List.copyOf(bosses),reaction.movePointLeft(2).doubleValue());
    }
}
