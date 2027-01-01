package io.github.alexsh.chattersvshorrors;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.github.alexsh.chattersvshorrors.navigation.Demo;
import java.io.IOException;
import java.nio.file.*;

record ChatSettings(String channel,boolean english,boolean enabled,int seconds,int autoJoinLimit,Overlay.Settings display) {
    private static final ObjectMapper JSON = new ObjectMapper();

    private static ObjectNode read(Path file) throws IOException {
        if (Files.notExists(file)) return JSON.createObjectNode();
        var node = JSON.readTree(Files.readString(file));
        if (!(node instanceof ObjectNode object)) throw new IOException("Expected settings object");
        return object;
    }

    static ChatSettings load(Path file) {
        try {
            var json = read(file);
            var limit = json.get("autoJoinLimit");
            if (limit!=null && (!limit.isIntegralNumber() || !limit.canConvertToInt() || limit.asInt()<0 || limit.asInt()>30))
                throw new IOException("autoJoinLimit must be an integer in 0..30");
            String channel = json.path("twitchChannel").asText("").strip();
            return new ChatSettings(channel,json.path("language").asText().equalsIgnoreCase("EN"),
                json.path("twitchEnabled").asBoolean(!channel.isEmpty()),json.path("bossTimerSeconds").asInt(),
                limit==null ? Demo.DEFAULT_AUTO_JOIN : limit.asInt(),Overlay.Settings.load(file));
        } catch (IOException e) {
            throw new IllegalArgumentException(file+": "+e.getMessage(),e);
        }
    }

    void save(Path file) throws IOException {
        var json = read(file);
        json.put("language",english ? "EN" : "RU").put("twitchChannel",channel).put("twitchEnabled",enabled)
            .put("autoJoinLimit",autoJoinLimit).put("showDamage",display.showDamage()).put("showDodge",display.showDodge());
        if (seconds>0) json.put("bossTimerSeconds",seconds);
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(),"settings-",".tmp");
        try {
            Files.writeString(temp,JSON.writerWithDefaultPrettyPrinter().writeValueAsString(json));
            Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
