package dev.skyliners.autopilot;

import java.util.function.Function;

public enum Craft {
    AIRLINER(AutopilotBlockEntity.MIN_SPEED, AutopilotBlockEntity.MAX_SPEED, 60, 100, AirlinerFlight.class,
        airtime -> new AirlinerFlight()),
    ZEPPELIN(0, 25, 20, 24, ZeppelinFlight.class, airtime -> new ZeppelinFlight()),
    ROCKET(0, 30, 24, 28, RocketFlight.class, RocketFlight::new),
    FREIGHTER(0, 40, 30, 36, FreighterFlight.class, airtime -> new FreighterFlight());

    public final int minSpeed;
    public final int maxSpeed;
    public final int amberFrom;
    public final int redFrom;
    private final Class<? extends CraftFlight> kind;
    private final Function<Airtime, CraftFlight> flight;

    Craft(int minSpeed, int maxSpeed, int amberFrom, int redFrom, Class<? extends CraftFlight> kind,
          Function<Airtime, CraftFlight> flight) {
        this.minSpeed = minSpeed;
        this.maxSpeed = maxSpeed;
        this.amberFrom = amberFrom;
        this.redFrom = redFrom;
        this.kind = kind;
        this.flight = flight;
    }

    CraftFlight flight(Airtime airtime) {
        return flight.apply(airtime);
    }

    static Craft flying(Class<? extends CraftFlight> kind) {
        for (Craft craft : values()) {
            if (craft.kind == kind) {
                return craft;
            }
        }
        throw new IllegalArgumentException("No craft flies " + kind.getSimpleName());
    }
}
