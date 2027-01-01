package io.github.alexsh.chattersvshorrors.twitch;

import java.util.concurrent.*;
import java.nio.file.*;
import io.github.alexsh.chattersvshorrors.characters.*;
import io.github.alexsh.chattersvshorrors.events.*;
import io.github.alexsh.chattersvshorrors.navigation.Demo;

// Explicit network smoke test. Never log the message or the sender.
public final class ChatProbe {
    public static void main(String[] args) throws Exception {
        var root = Path.of(System.getProperty("assetsDir"));
        var data = EventData.load(root,false);
        var dir = Files.createTempDirectory("cvh-probe");
        var demo = new Demo(root,new String[0],Catalog.load(root,false),data,Combat.load(root,false),
            BossData.load(root,data,false),new CharacterSave(dir.resolve("characters.json")));
        Files.delete(dir);
        var received = new CountDownLatch(1);
        try (var chat = new TwitchChat(input -> {
            demo.receive(input);
            received.countDown();
        },demo::clearChat)) {
            chat.connect(args[0]);
            if (!received.await(45,TimeUnit.SECONDS))
                throw new IllegalStateException("No tagged message received, state="+chat.state());
            demo.tick(1);
            if (demo.frame().actors().isEmpty()) throw new AssertionError("Guest did not join");
            System.out.println("Verified guest Twitch IRC, tagged PRIVMSG and automatic game entry");
        }
    }
}
