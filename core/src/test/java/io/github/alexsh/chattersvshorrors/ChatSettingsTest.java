package io.github.alexsh.chattersvshorrors;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ChatSettingsTest {
    @Test void preservesTimerAndOtherOptions(@TempDir Path temp) throws Exception {
        Path file = temp.resolve("settings.json");
        assertFalse(ChatSettings.load(file).enabled());
        Files.writeString(file,"{\"bossTimerSeconds\":123,\"custom\":42}");
        assertEquals(10,ChatSettings.load(file).autoJoinLimit());
        var value = new ChatSettings("alex",true,true,180,30,new Overlay.Settings(false,true));
        value.save(file);
        assertEquals(value,ChatSettings.load(file));
        var json = new com.fasterxml.jackson.databind.ObjectMapper().readTree(file.toFile());
        assertEquals(180,json.get("bossTimerSeconds").asInt());
        assertEquals(42,json.get("custom").asInt());
    }

    @Test void rejectsInvalidLimits(@TempDir Path temp) throws Exception {
        Path file = temp.resolve("settings.json");
        for (String value : new String[]{"-1","31","1.5"}) {
            Files.writeString(file,"{\"autoJoinLimit\":"+value+"}");
            assertThrows(IllegalArgumentException.class,() -> ChatSettings.load(file));
        }
    }
}
