package com.pulsia.support;

import java.time.*;

/** Reloj de test que se puede mover a mano. */
public class MutableClock extends Clock {

    private final ZoneId zone;
    private volatile Instant instant;

    public MutableClock(ZoneId zone, LocalDateTime initial) {
        this.zone = zone;
        set(initial);
    }

    public void set(LocalDateTime localDateTime) {
        this.instant = localDateTime.atZone(zone).toInstant();
    }

    public void advanceSeconds(long seconds) {
        this.instant = instant.plusSeconds(seconds);
    }

    public void advanceMinutes(long minutes) {
        advanceSeconds(minutes * 60);
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return Clock.fixed(instant, zone);
    }

    @Override
    public Instant instant() {
        return instant;
    }
}
