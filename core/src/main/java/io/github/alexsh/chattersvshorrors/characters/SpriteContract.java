package io.github.alexsh.chattersvshorrors.characters;

import com.badlogic.gdx.utils.JsonReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;

public final class SpriteContract {
    public static Path resolve(Path root,String value,boolean checkFiles) throws IOException {
        Path relative = Path.of(value);
        if (relative.isAbsolute() || value.contains("\\") || value.contains(":"))
            throw new IllegalArgumentException("Expected relative asset path: "+value);
        Path path = root;
        for (var part : relative) {
            if (part.toString().equals("..") || part.toString().equals("."))
                throw new IllegalArgumentException("Invalid path "+value);
            path = path.resolve(part);
            if (checkFiles && (!Files.exists(path) || !path.toRealPath().getFileName().toString().equals(part.toString())))
                throw new IOException("Missing asset or incorrect case: "+path);
        }
        return path;
    }

    private static final List<String> HERO = List.of("walk","idle","fish","attack","death","drink","seeking","celebrating");

    static boolean available(Path assets,String set) throws IOException {
        Path dir = resolve(assets,set,false);
        Path file = dir.resolve("animations.json");
        if (Files.notExists(file)) return false;
        var clips = new JsonReader().parse(Files.readString(resolve(dir,"animations.json",true))).require("animations");
        for (String key : HERO) {
            String name = clips.require(key).getString("file");
            if (Files.notExists(resolve(dir,name,false))) return false;
            resolve(dir,name,true);
        }
        return true;
    }

    static void validate(Path assets,Csv.Row row,boolean graphics) {
        validate(assets,row,graphics,4,HERO);
    }

    public static void monster(Path assets,Csv.Row row,boolean graphics) {
        validate(assets,row,graphics,4,List.of("walk","idle","attack","death"));
    }

    public static void boss(Path assets,Csv.Row row,boolean graphics) {
        validate(assets,row,graphics,1,List.of("idle","attack","death"));
    }

    private static void validate(Path assets,Csv.Row row,boolean graphics,int facing,List<String> clips) {
        String set = row.required("sprite_set");
        try {
            Path dir = resolve(assets,set,graphics);
            if (!graphics) return;
            var manifest = new JsonReader().parse(Files.readString(resolve(dir,"animations.json",true)));
            int w = manifest.getInt("frameWidth"), h = manifest.getInt("frameHeight");
            for (var key : clips) {
                var clip = manifest.require("animations").require(key);
                int frames = clip.getInt("frames"), directions = clip.getInt("directions");
                if (w<=0 || h<=0 || frames<=0 || clip.getInt("fps")<=0
                    || directions!=(List.of("walk","idle","fish","attack").contains(key) ? facing : 1))
                    throw new IllegalArgumentException("Invalid animation "+key);
                Path image = resolve(dir,clip.getString("file"),true);
                try (var input = ImageIO.createImageInputStream(image.toFile())) {
                    var reader = ImageIO.getImageReadersByFormatName("png").next();
                    try {
                        reader.setInput(input);
                        if (reader.getWidth(0)!=(long)w*frames || reader.getHeight(0)!=(long)h*directions)
                            throw new IOException("Invalid dimensions "+image);
                    } finally {
                        reader.dispose();
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            throw row.error("sprite_set",set+": "+e.getMessage());
        }
    }
}
