package io.github.alexsh.chattersvshorrors.events;

import java.util.*;
import java.util.regex.*;
import static io.github.alexsh.chattersvshorrors.events.EventData.*;

public final class Journal {
    private static final Pattern SLOT = Pattern.compile("\\{(hero|other|xp)\\}");
    private boolean english;
    public void language(boolean value) { english = value; }
    private final Deque<String> lines = new ArrayDeque<>();
    private List<String> snapshot = List.of();

    public Journal(boolean english) { this.english = english; }

    public void resetHeroes() {
        add(english ? "All heroes have fallen. The roster has been reset." : "Все герои погибли. Состав сброшен.");
    }

    public List<String> lines() {
        if (snapshot==null) snapshot = List.copyOf(lines);
        return snapshot;
    }

    private void add(String line) {
        if (lines.size()==500) lines.removeFirst();
        lines.addLast(line);
        snapshot = null;
    }

    public void event(Event event,String hero,String other) {
        add(SLOT.matcher(english ? event.en() : event.ru()).replaceAll(m -> Matcher.quoteReplacement(
            switch (m.group(1)) {
                case "hero" -> hero;
                case "other" -> other;
                default -> Long.toString(event.xp());
            })));
    }

    public void bossStart(String boss,long hp) {
        add((english ? "The battle begins! " : "Бой начинается! ")+boss+" — "+hp+" HP");
    }

    public void bossKill(String boss,String hero) {
        add(english ? boss+" slew "+hero+"!" : boss+" убивает "+hero+"!");
    }

    public void corruption(String hero,String name) {
        add(english ? hero+" gains corruption: "+name+"." : hero+" получает порчу «"+name+"».");
    }

    public void bossEnd(String boss,boolean victory,long xp) {
        if (victory) add(english ? boss+" defeated! +"+xp+" XP per survivor."
            : boss+" повержен! +"+xp+" XP каждому выжившему.");
        else add(english ? boss+" wins. No survivors." : boss+" побеждает. Выживших нет.");
    }

    public void alert() {
        add(english ? "Alarm! All heroes to the arena!" : "Тревога! Всем героям на арену!");
    }

    public void skipBoss() {
        add(english ? "No survivors. A new cycle begins." : "Выживших нет. Начинается новый цикл.");
    }

    public void defeat(String hero,String monster) {
        add(english ? hero+" was slain by "+monster+"!" : hero+" погиб в бою. Победитель — "+monster+"!");
    }

    public void victory(boolean duel,String winner,String loser,long xp,boolean loserAlive) {
        String result = english ? winner+" defeats "+loser+(duel ? " in a drunken brawl!" : " in battle!")
            : winner+" одерживает победу над "+loser+(duel ? " в пьяной драке!" : " в сражении!");
        add(result+" +"+xp+" xp");
        if (duel && loserAlive) add(loser+(english ? " survives the brawl!" : " выживает в драке!")+" +"+xp+" xp");
    }
}
