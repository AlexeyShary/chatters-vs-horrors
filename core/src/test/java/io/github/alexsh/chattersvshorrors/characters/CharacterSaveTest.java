package io.github.alexsh.chattersvshorrors.characters;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class CharacterSaveTest {
    private static final Path ROOT = Path.of(System.getProperty("assetsDir"));
    @TempDir Path temp;

    private CharacterSave.Entry hero(String name) {
        var c = Catalog.load(ROOT,false).generate(new SplittableRandom(42));
        Corruption.load(ROOT).grant(c,new SplittableRandom(1));
        return new CharacterSave.Entry(name,250,c.snapshot());
    }

    @Test void strictDocumentAndRecordValidation() throws Exception {
        var save = new CharacterSave(temp.resolve("characters.json"));
        assertTrue(save.read(ROOT).isEmpty());
        var entry = hero("Кот 😸");
        save.write(List.of(entry,hero("кот 😸")));
        assertEquals(List.of(entry,hero("кот 😸")),save.read(ROOT).orElseThrow());
        String good = Files.readString(save.file());
        for (String invalid : List.of("","null","{}","[]","{characters:[]}","{\"characters\":[null]}",
                "{\"characters\":[],\"characters\":[]}",good+"{}",good.replace("Кот","кот"),
                good.replace("\"xp\" : 250","\"xp\" : -1"),good.replace("\"xp\" : 250","\"xp\" : \"1\""),
                good.replace("\"hp_multiplier\"","\"lost\""),good.replace("MAX_HP","lost"),
                good.replace("\"thresholds\"","\"missing\""),good.replace("Кот 😸"," "))) {
            Files.writeString(save.file(),invalid);
            var error = assertThrows(IllegalArgumentException.class,() -> save.read(ROOT));
            assertTrue(error.getMessage().contains("characters.json"));
            assertEquals(invalid,Files.readString(save.file()));
        }
    }

    @Test void readOnlyWindowsSaveSurvivesFailedReplacement() throws Exception {
        var save = new CharacterSave(temp.resolve("characters.json"));
        save.write(List.of(hero("Before")));
        byte[] before = Files.readAllBytes(save.file());
        var dos = Files.getFileAttributeView(save.file(),java.nio.file.attribute.DosFileAttributeView.class);
        if (System.getProperty("os.name").startsWith("Windows")) {
            dos.setReadOnly(true);
            try {
                assertThrows(java.io.IOException.class,() -> save.write(List.of(hero("After"))));
                assertArrayEquals(before,Files.readAllBytes(save.file()));
            } finally {
                dos.setReadOnly(false);
            }
        }
        assertEquals("Before",save.read(ROOT).orElseThrow().getFirst().displayName());
    }

    @Test void limitAndInvalidSpritePath() throws Exception {
        var save = new CharacterSave(temp.resolve("characters.json"));
        var entry = hero("Hero");
        save.write(java.util.stream.IntStream.range(0,31)
            .mapToObj(i -> new CharacterSave.Entry("Hero"+i,0,entry.snapshot())).toList());
        assertThrows(IllegalArgumentException.class,() -> save.read(ROOT));
        save.write(List.of(entry));
        Files.writeString(save.file(),Files.readString(save.file())
            .replace(entry.snapshot().job().spriteSet(),"../outside"));
        assertThrows(IllegalArgumentException.class,() -> save.read(ROOT));
    }

    @Test void failureToReplaceDoesNotRemovePreviousData() throws Exception {
        Path target = Files.createDirectory(temp.resolve("characters.json"));
        Path marker = Files.writeString(target.resolve("previous"),"kept");
        assertThrows(java.io.IOException.class,() -> new CharacterSave(target).write(List.of(hero("Alex"))));
        assertEquals("kept",Files.readString(marker));
        try (var files = Files.list(temp)) { assertEquals(List.of(target),files.toList()); }
    }

    @Test void missingOldSpriteOnlyRemovesItsOwnerOnClose() throws Exception {
        var save = new CharacterSave(temp.resolve("characters.json"));
        var entry = hero("Old");
        var snap = entry.snapshot();
        var job = new HashMap<>(snap.job().fields());
        job.put("sprite_set","sprites/characters/deleted-set");
        var missing = new Progression.Snapshot(snap.base(),new Catalog.Job(job),snap.personality(),
            snap.thresholds(),snap.effects());
        var keep = hero("Keep");
        save.write(List.of(keep,new CharacterSave.Entry("Old",1,missing)));
        String before = Files.readString(save.file());
        var loaded = save.read(ROOT).orElseThrow();
        assertEquals(List.of(keep),loaded);
        assertEquals(before,Files.readString(save.file()));
        save.write(loaded);
        assertFalse(Files.readString(save.file()).contains("deleted-set"));
    }

    @Test void archivedDefinitionsAndFutureLevels() throws Exception {
        var entry = hero("Archived");
        var snap = entry.snapshot();
        var job = new HashMap<>(snap.job().fields());
        job.put("id","OLD_JOB");
        job.put("hp_per_level","2.7");
        var trait = new HashMap<>(snap.personality().fields());
        trait.put("id","OLD_TRAIT");
        var custom = new Progression.Snapshot(snap.base(),new Catalog.Job(job),new Catalog.Personality(trait),
            List.of(0L,200L,251L),snap.effects());
        var save = new CharacterSave(temp.resolve("characters.json"));
        save.write(List.of(new CharacterSave.Entry("Archived",250,custom)));
        var restored = save.read(ROOT).orElseThrow().getFirst().restore();
        assertEquals(custom,restored.snapshot());
        assertEquals(custom.stats(2),restored.stats());
        restored.grantXp(1);
        assertEquals(custom.stats(3),restored.stats());
        assertEquals(restored.stats().maxHp(),restored.hp());
        Corruption.load(ROOT).grant(restored,new SplittableRandom(1));
        assertEquals(2,restored.snapshot().effects().stream().map(Progression.Effect::id).distinct().count());
    }
}
