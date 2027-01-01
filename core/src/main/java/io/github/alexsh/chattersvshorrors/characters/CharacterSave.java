package io.github.alexsh.chattersvshorrors.characters;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.databind.type.LogicalType;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

public record CharacterSave(Path file) {
    private static final ObjectMapper JSON = JsonMapper.builder()
        .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
            DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES,
            DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES,
            DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
        .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
        .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
        .withCoercionConfig(LogicalType.Textual,config -> {
            for (var type : List.of(CoercionInputShape.Integer,CoercionInputShape.Float,CoercionInputShape.Boolean))
                config.setCoercion(type,CoercionAction.Fail);
        }).build();

    public record Entry(String displayName,long xp,Progression.Snapshot snapshot) {
        public Progression restore() {
            var hero = new Progression(snapshot);
            hero.grantXp(xp);
            return hero;
        }
    }

    private record Roster(List<Entry> characters) {}

    // Absence permits seeding a demo. A saved empty roster never does.
    public Optional<List<Entry>> read(Path assets) {
        if (Files.notExists(file)) return Optional.empty();
        int index = 0;
        try {
            var saved = JSON.readValue(Files.readString(file),Roster.class).characters();
            if (saved.size()>30) throw new IllegalArgumentException("More than 30 characters");
            var names = new HashSet<String>();
            var result = new ArrayList<Entry>();
            var available = new HashMap<String,Boolean>();
            for (var entry : saved) {
                index++;
                if (entry==null || entry.displayName().isBlank() || !names.add(entry.displayName()))
                    throw new IllegalArgumentException("Missing or duplicate displayName");
                Catalog.validateSnapshot(file,index,entry.snapshot());
                entry.snapshot().stats(entry.snapshot().level(entry.xp()));
                String set = entry.snapshot().job().spriteSet();
                if (!available.containsKey(set)) available.put(set,SpriteContract.available(assets,set));
                if (available.get(set)) result.add(entry);
                else System.err.println(file+": missing sprites for "+entry.displayName()+" at "+set+", skipping character");
            }
            return Optional.of(List.copyOf(result));
        } catch (IOException | RuntimeException e) {
            throw new IllegalArgumentException("Cannot load "+file+(index==0 ? "" : " character "+index)+": "+e.getMessage(),e);
        }
    }

    public void write(List<Entry> living) throws IOException {
        Path dir = file.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        Path temp = Files.createTempFile(dir,"characters-",".tmp");
        try {
            Files.writeString(temp,JSON.writerWithDefaultPrettyPrinter().writeValueAsString(new Roster(living)));
            Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
