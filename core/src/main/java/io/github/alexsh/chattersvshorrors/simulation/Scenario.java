package io.github.alexsh.chattersvshorrors.simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Replay input. Diagnostic actions exercise phase ordering without adding gameplay. */
public record Scenario(long seed, List<Command> commands) {
    enum Phase { ALARM, MOVEMENT, COMPLETION, START, ATTACK }

    public enum Action {
        ALARM(Phase.ALARM), MOVE(Phase.MOVEMENT), FINISH(Phase.COMPLETION),
        PEACE(Phase.COMPLETION), START(Phase.START), WAIT(Phase.START),
        ATTACK(Phase.ATTACK), TIE(Phase.ATTACK);

        final Phase phase;

        Action(Phase phase) {
            this.phase = phase;
        }
    }

    public record Command(long tick, Action action) {
        public Command {
            if (tick <= 0 || action == null) throw new IllegalArgumentException("Expected positive tick and action");
        }

        @Override public String toString() {
            return tick + ":" + action;
        }
    }

    public Scenario {
        commands = List.copyOf(commands);
    }

    public static Scenario parse(long seed, String... inputs) {
        if (inputs.length == 0) {
            inputs = new String[]{"1:WAIT", "4:PEACE", "5:PEACE", "5:MOVE", "5:ALARM",
                "5:FINISH", "5:START", "5:ATTACK", "100:TIE", "100:WAIT", "600:WAIT"};
        }
        if (inputs.length == 1 && inputs[0].equals("EMPTY")) return new Scenario(seed, List.of());
        var commands = new ArrayList<Command>();
        for (String input : inputs) {
            int split = input.indexOf(':');
            if (split < 1) throw new IllegalArgumentException("Expected tick:ACTION, got " + input);
            commands.add(new Command(Long.parseLong(input.substring(0, split)),
                Action.valueOf(input.substring(split + 1))));
        }
        return new Scenario(seed, commands);
    }

    String replayInput() {
        return "seed=" + seed + " commands=" + (commands.isEmpty() ? "EMPTY" :
            commands.stream().map(Command::toString).collect(Collectors.joining(" ")));
    }
}
