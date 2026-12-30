package io.github.alexsh.chattersvshorrors.characters;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Function;

public record Catalog(Map<String,String> base, List<Job> jobs, List<Personality> personalities,
                      List<Long> thresholds) {
    public Catalog {
        base = Map.copyOf(base);
        jobs = List.copyOf(jobs);
        personalities = List.copyOf(personalities);
        thresholds = List.copyOf(thresholds);
    }

    public record Job(Map<String,String> fields) {
        public Job { fields = Map.copyOf(fields); }
        public String id() { return fields.get("id"); }
        public String englishName() { return localized(fields); }
        public double rangePixels() { return decimal("attack_range").movePointRight(1).doubleValue(); }
        public String spriteSet() { return fields.get("sprite_set"); }
        BigDecimal decimal(String key) { return new BigDecimal(fields.get(key)); }
    }

    public record Personality(Map<String,String> fields) {
        public Personality { fields = Map.copyOf(fields); }
        public String id() { return fields.get("id"); }
        public String englishName() { return localized(fields); }
        public BigDecimal weight(String activity) {
            return new BigDecimal(fields.get(switch (activity) {
                case "HUNT" -> "hunting_weight";
                case "FISH" -> "fishing_weight";
                case "DRINK" -> "drinking_weight";
                default -> throw new IllegalArgumentException("Unknown peaceful activity "+activity);
            }));
        }
    }

    private static String localized(Map<String,String> fields) {
        return fields.get("name_en").isBlank() ? fields.get("name") : fields.get("name_en");
    }

    // Half-open intervals keep zero-weight rows out, including at the first boundary.
    public static <T> Optional<T> pick(List<T> pool, Function<T,BigDecimal> weight, double roll) {
        if (!(roll>=0 && roll<1)) throw new IllegalArgumentException("Expected 0 <= roll < 1");
        BigDecimal total = pool.stream().map(weight).reduce(BigDecimal.ZERO,BigDecimal::add);
        BigDecimal left = total.multiply(BigDecimal.valueOf(roll));
        for (T entry : pool) {
            left = left.subtract(weight.apply(entry));
            if (left.signum()<0) return Optional.of(entry);
        }
        return Optional.empty();
    }

    public Progression generate(SplittableRandom rng) {
        Job job = pick(jobs,j -> j.decimal("generation_weight"),rng.nextDouble()).orElseThrow();
        Personality personality = pick(personalities,p -> new BigDecimal(p.fields.get("generation_weight")),
            rng.nextDouble()).orElseThrow();
        return new Progression(new Progression.Snapshot(base,job,personality,thresholds,List.of()));
    }

    private static String id(Csv.Row row,String key,Set<String> seen) {
        String value = row.required(key);
        if (!value.matches("[A-Z0-9_]+") || !seen.add(value)) throw row.error(key,"invalid or duplicate ID "+value);
        return value;
    }

    private static Map<String,String> loadBase(Path data) {
        var rows = Csv.read(data.resolve("base_stats.csv"),"stat_id","value","notes");
        var seen = new HashSet<String>();
        Map<String,String> stats = new LinkedHashMap<>();
        for (var row : rows) {
            String key = id(row,"stat_id",seen);
            String value = row.fields().get("value");
            boolean valid = switch (key) {
                case "MAX_HP","ATTACK" -> row.integer("value",true)>0;
                case "DEFENSE","DODGE_CHANCE" -> row.integer("value",false)>=0;
                case "XP" -> value.equals("0");
                case "LEVEL" -> value.equals("1");
                case "CURRENT_HP" -> value.equals("max_hp");
                case "MIN_ATTACK","MAX_ATTACK" -> value.isEmpty();
                case "ATTACK_RANGE" -> !value.isBlank();
                default -> throw row.error("stat_id","unknown stat "+key);
            };
            if (!valid) throw row.error("value","invalid "+key);
            stats.put(key,value);
        }
        for (String key : List.of("MAX_HP","ATTACK","DEFENSE","DODGE_CHANCE","XP","LEVEL","CURRENT_HP",
            "MIN_ATTACK","MAX_ATTACK","ATTACK_RANGE"))
            if (!seen.contains(key)) throw rows.getFirst().error("stat_id","missing "+key);
        return stats;
    }

    private static List<Long> curve(Path data) {
        var xp = new ArrayList<Long>();
        xp.add(0L);
        for (var row : Csv.read(data.resolve("experience.csv"),"level","required_xp")) {
            if (row.integer("level",true)!=xp.size()+1L) throw row.error("level","expected "+(xp.size()+1));
            long threshold = row.integer("required_xp",true);
            if (threshold<=xp.getLast()) throw row.error("required_xp","thresholds must increase");
            xp.add(threshold);
        }
        return xp;
    }

    private static void validatePool(List<Csv.Row> rows) {
        var ids = new HashSet<String>();
        boolean enabled = false;
        for (var row : rows) {
            id(row,"id",ids);
            row.required("name");
            enabled |= row.number("generation_weight",false).signum()>0;
        }
        if (!enabled) throw rows.getFirst().error("generation_weight","pool has zero total weight");
    }

    public static Catalog load(Path assets,boolean graphics) {
        Path data = assets.resolve("data");
        var base = loadBase(data);
        var curve = curve(data);
        var classes = Csv.read(data.resolve("classes.csv"),"id","name","name_en","generation_weight",
            "hp_multiplier","hp_per_level","attack_multiplier","attack_per_level","defense_multiplier",
            "defense_per_level","dodge_multiplier","dodge_per_level","min_attack_percent","max_attack_percent",
            "attack_range","sprite_set");
        validatePool(classes);
        List<Job> jobs = new ArrayList<>();
        Set<String> checked = new HashSet<>();
        for (var row : classes) {
            for (String stat : List.of("hp","attack","defense","dodge")) {
                row.number(stat+"_multiplier",false);
                row.number(stat+"_per_level",false);
            }
            if (row.integer("min_attack_percent",true)>row.integer("max_attack_percent",true))
                throw row.error("max_attack_percent","below minimum");
            row.number("attack_range",true);
            String set = row.required("sprite_set");
            if (checked.add(set)) SpriteContract.validate(assets,row,graphics);
            jobs.add(new Job(row.fields()));
        }
        var traits = Csv.read(data.resolve("personalities.csv"),"id","name","name_en","generation_weight",
            "hunting_weight","fishing_weight","drinking_weight");
        validatePool(traits);
        List<Personality> personalities = new ArrayList<>();
        for (var row : traits) {
            BigDecimal sum = row.number("hunting_weight",false).add(row.number("fishing_weight",false))
                .add(row.number("drinking_weight",false));
            if (sum.signum()==0) throw row.error("hunting_weight","activity pool has zero total weight");
            personalities.add(new Personality(row.fields()));
        }
        return new Catalog(base,jobs,personalities,curve);
    }
}
