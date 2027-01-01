package io.github.alexsh.chattersvshorrors.twitch;

import java.util.*;
import java.util.regex.Pattern;

public final class Irc {
    public enum Action { CHAT, JOIN, HUNT, FISH, DRINK }
    public record Input(String name,Action action) {}
    private static final Pattern CHANNEL = Pattern.compile(
        "(?i)(?:(?:https?://)?(?:www\\.|m\\.)?twitch\\.tv/|#)?([a-z0-9_]{1,25})/?");
    private static final Pattern MESSAGE = Pattern.compile("^@([^ ]+) :[^ ]+ PRIVMSG #([^ ]+) :(.*)$");
    private final LinkedHashSet<String> seen = new LinkedHashSet<>();

    public static String channel(String value) {
        var m = CHANNEL.matcher(value.strip());
        if (!m.matches()) throw new IllegalArgumentException("Invalid Twitch channel");
        return m.group(1).toLowerCase(Locale.ROOT);
    }

    public Optional<Input> parse(String channel,String line) {
        var m = MESSAGE.matcher(line);
        if (!m.matches() || !channel.equals(m.group(2))) return Optional.empty();
        String id = "", name = "";
        for (String tag : m.group(1).split(";")) {
            if (tag.startsWith("id=")) id = tag.substring(3);
            if (tag.startsWith("display-name=")) name = tag.substring(13).replace("\\s"," ");
        }
        if (id.isBlank() || name.isBlank() || !seen.add(id)) return Optional.empty();
        if (seen.size()>4096) seen.removeFirst();
        Action action = switch (m.group(3).strip().toLowerCase(Locale.ROOT)) {
            case "!cvh_join" -> Action.JOIN;
            case "!cvh_hunt" -> Action.HUNT;
            case "!cvh_fish" -> Action.FISH;
            case "!cvh_drink" -> Action.DRINK;
            default -> Action.CHAT;
        };
        return Optional.of(new Input(name,action));
    }
}
