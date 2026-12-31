package io.github.alexsh.chattersvshorrors.events;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** A single stay in camp. Elapsed time starts at zero on arrival. */
public record Rest(long arrival, int duration, long initial, long maximum) {
    public Rest {
        if (arrival<0 || duration<=0 || initial<=0 || initial>maximum)
            throw new IllegalArgumentException("Invalid rest period");
    }

    public boolean complete(long tick) {
        return tick-arrival>=duration;
    }

    public long hpAt(long tick) {
        if (tick<=arrival) return initial;
        if (complete(tick)) return maximum;
        return initial + BigDecimal.valueOf(maximum-initial)
            .multiply(BigDecimal.valueOf(tick-arrival))
            .divide(BigDecimal.valueOf(duration),0,RoundingMode.HALF_UP).longValueExact();
    }
}
