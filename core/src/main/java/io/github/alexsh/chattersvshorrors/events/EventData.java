package io.github.alexsh.chattersvshorrors.events;

import io.github.alexsh.chattersvshorrors.characters.Csv;
import io.github.alexsh.chattersvshorrors.characters.SpriteContract;
import javax.imageio.ImageIO;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.*;

public record EventData(Map<String,Activity> activities, Map<String,Effect> effects, Timing timing) {
    public record Timing(int celebration, int corpse) {
        private static int duration(List<Csv.Row> rows,String key) {
            Csv.Row found = null;
            for (var row : rows) {
                if (!row.required("id").equals(key)) continue;
                if (found!=null) throw row.error("id","duplicate "+key);
                found = row;
            }
            if (found==null) throw rows.getFirst().error("id","missing "+key);
            try {
                return ticks(found,"value");
            } catch (IllegalArgumentException ex) {
                throw found.error("value",key+" must be a positive whole number of ticks");
            }
        }

        public static Timing load(Path file) {
            var rows = Csv.read(file,"id","value");
            return new Timing(duration(rows,"CELEBRATING_SECONDS"),duration(rows,"PLAYER_CORPSE_SECONDS"));
        }
    }
    public enum Type { XP, PVE, PVP, SOCIAL_XP, INSTANT_DEATH }
    public record Activity(String id, int duration, int min, int max, List<Event> events) {}
    public record Event(String id, Type type, BigDecimal weight, long xp, Effect effect, String ru, String en) {}
    public record Effect(String id, Path sheet, int frames, double fps, double dx, double dy) {
        public int frame(double seconds) {
            double index = seconds*fps;
            return index>=frames ? -1 : (int)index;
        }
    }

    private static String id(Csv.Row row, Set<String> used) {
        String value = row.required("id");
        if (!value.matches("[A-Z][A-Z0-9_]*") || !used.add(value))
            throw row.error("id","invalid or duplicate ID "+value);
        return value;
    }

    private static int ticks(Csv.Row row, String key) {
        try {
            return row.number(key,true).movePointRight(1).intValueExact();
        } catch (ArithmeticException e) {
            throw row.error(key,"expected whole ticks within range");
        }
    }

    private static double offset(Csv.Row row,String key) {
        String value = row.required(key);
        if (value.matches("-?[0-9]+([.][0-9]+)?") && Double.isFinite(Double.parseDouble(value)))
            return Double.parseDouble(value);
        throw row.error(key,"expected finite offset");
    }

    private static Effect effect(Path assets, Csv.Row row, String id, boolean graphics) {
        long frames = row.integer("frames",true);
        if (frames>Integer.MAX_VALUE) throw row.error("frames","too many frames");
        double fps = row.number("fps",true).doubleValue();
        if (!Double.isFinite(fps) || fps<=0) throw row.error("fps","invalid rate");
        String path = row.required("sprite_sheet");
        if (!path.endsWith(".png")) throw row.error("sprite_sheet","expected .png");
        Path sheet;
        try {
            sheet = SpriteContract.resolve(assets,path,graphics);
            if (graphics) {
                try (var stream = ImageIO.createImageInputStream(sheet.toFile())) {
                    var reader = ImageIO.getImageReadersByFormatName("png").next();
                    try {
                        reader.setInput(stream);
                        if (reader.read(0).getWidth()%frames!=0)
                            throw new IllegalArgumentException("width not divisible by frames");
                    } finally {
                        reader.dispose();
                    }
                }
            }
        } catch (Exception e) {
            throw row.error("sprite_sheet",path+" invalid PNG: "+e.getMessage());
        }
        return new Effect(id,sheet,(int)frames,fps,offset(row,"offset_x"),offset(row,"offset_y"));
    }

    private static String template(Csv.Row row,String key,Type type) {
        String text = row.required(key);
        String rest = text.replace("{hero}","");
        if (type==Type.PVE || type==Type.PVP || type==Type.SOCIAL_XP) rest = rest.replace("{other}","");
        if (type==Type.XP || type==Type.SOCIAL_XP) rest = rest.replace("{xp}","");
        if (rest.contains("{") || rest.contains("}")) throw row.error(key,"invalid placeholder");
        return text;
    }

    private static List<Event> events(Path file,Set<Type> allowed,Map<String,Effect> effects) {
        var pool = new ArrayList<Event>();
        var ids = new HashSet<String>();
        var rows = Csv.read(file,"id","event_type","weight","xp","vfx_id","log_template","log_template_en");
        for (var row : rows) {
            String id = id(row,ids);
            Type type;
            try {
                type = Type.valueOf(row.required("event_type"));
            } catch (IllegalArgumentException ex) {
                throw row.error("event_type","unknown type");
            }
            if (!allowed.contains(type)) throw row.error("event_type","unsupported for this activity");
            boolean reward = type!=Type.INSTANT_DEATH && type!=Type.PVE;
            if (!reward && !row.fields().get("xp").isEmpty()) throw row.error("xp","must be empty");
            String ref = row.fields().get("vfx_id");
            if (!ref.isEmpty() && !effects.containsKey(ref)) throw row.error("vfx_id","unknown effect "+ref);
            pool.add(new Event(id,type,row.number("weight",false),reward ? row.integer("xp",false) : 0,
                effects.get(ref),template(row,"log_template",type),template(row,"log_template_en",type)));
        }
        if (pool.stream().noneMatch(e -> e.weight.signum()>0)) throw rows.getFirst().error("weight","empty pool");
        return List.copyOf(pool);
    }

    public static EventData load(Path assets,boolean graphics) {
        Path data = assets.resolve("data");
        var effects = new LinkedHashMap<String,Effect>();
        var ids = new HashSet<String>();
        for (var row : Csv.read(data.resolve("effects.csv"),"id","sprite_sheet","frames","fps","offset_x","offset_y")) {
            String id = id(row,ids);
            effects.put(id,effect(assets,row,id,graphics));
        }
        ids.clear();
        var result = new HashMap<String,Activity>();
        var rows = Csv.read(data.resolve("activities.csv"),"id","name","name_en","zone","duration_seconds",
            "event_interval_min_seconds","event_interval_max_seconds");
        for (var row : rows) {
            String id = id(row,ids);
            row.required("name");
            row.required("zone");
            Path dir = data.resolve("events");
            List<Event> pool = switch (id) {
                case "HUNT" -> events(dir.resolve("hunting.csv"),Set.of(Type.XP,Type.PVE,Type.INSTANT_DEATH),effects);
                case "FISH" -> events(dir.resolve("fishing.csv"),Set.of(Type.XP,Type.INSTANT_DEATH),effects);
                case "DRINK" -> events(dir.resolve("drinking.csv"),Set.of(Type.XP,Type.SOCIAL_XP,Type.PVP),effects);
                case "REST" -> List.of();
                default -> throw row.error("id","unknown activity");
            };
            String min = "event_interval_min_seconds", max = "event_interval_max_seconds";
            boolean rest = id.equals("REST");
            if (rest) for (String key : List.of(min,max))
                if (!row.fields().get(key).isEmpty()) throw row.error(key,"must be empty");
            int low = rest ? 0 : ticks(row,min), high = rest ? 0 : ticks(row,max);
            if (high<low) throw row.error(max,"below minimum");
            result.put(id,new Activity(id,ticks(row,"duration_seconds"),low,high,pool));
        }
        for (String key : List.of("HUNT","FISH","DRINK","REST"))
            if (!result.containsKey(key)) throw rows.getFirst().error("id","missing "+key);
        return new EventData(Map.copyOf(result),Map.copyOf(effects),Timing.load(data.resolve("simulation.csv")));
    }
}
