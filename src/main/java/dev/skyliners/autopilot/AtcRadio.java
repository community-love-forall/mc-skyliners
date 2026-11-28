package dev.skyliners.autopilot;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity.Phase;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.item.PilotHelmetItem;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

final class AtcRadio {
    private static final int CLEARANCE = 5 * 20;
    private static final int LINE = 8 * 20;
    private static final int EXCHANGE = 13 * 20;
    private static final int CARRIER = 2 * 20;
    private static final int PAUSE = 2 * 20;
    private static final int CHANGE_OVER = 6 * 20;
    private static final int CLEARANCE_WAIT = 10 * 20;
    private static final int WAIT = 45 * 20;
    private static final double DEPARTURE_HEIGHT = 20;
    private static final double FLOWN = 10;
    private static final double CHATTER_HEIGHT = 30;
    private static final double STOPPED = 0.5;
    private static final int HAND_OVER_MIN = 45 * 20;
    private static final int HAND_OVER_MAX = 90 * 20;
    private static final int CHATTER_MIN = 2 * 60 * 20;
    private static final int CHATTER_MAX = 5 * 60 * 20;
    private static final int CRACKLE_MIN = 90 * 20;
    private static final int CRACKLE_MAX = 4 * 60 * 20;

    private enum Transmission {
        CLEARED_FOR_TAKEOFF(SkylinersRegistry.ATC_CLEARED_FOR_TAKEOFF, CLEARANCE, Moment.TAKE_OFF),
        CONTACT_DEPARTURE(SkylinersRegistry.ATC_CONTACT_DEPARTURE, LINE, Moment.CLIMB_OUT),
        RADAR_CONTACT(SkylinersRegistry.ATC_RADAR_CONTACT, LINE, Moment.CLIMB_OUT),
        CLEARED_TO_LAND(SkylinersRegistry.ATC_CLEARED_TO_LAND, LINE, Moment.APPROACH),
        GO_AROUND(SkylinersRegistry.ATC_GO_AROUND, LINE, Moment.CLIMB_OUT),
        TAXI_TO_GATE(SkylinersRegistry.ATC_TAXI_TO_GATE, LINE, Moment.ARRIVAL),
        CONTACT_CENTER(SkylinersRegistry.ATC_CONTACT_CENTER, LINE, Moment.EN_ROUTE),
        CENTER_CHECK_IN(SkylinersRegistry.ATC_CENTER_CHECK_IN, LINE, Moment.EN_ROUTE),
        TRAFFIC_TWO_OCLOCK(SkylinersRegistry.ATC_TRAFFIC_TWO_OCLOCK, LINE, Moment.EN_ROUTE),
        TRAFFIC_TEN_OCLOCK(SkylinersRegistry.ATC_TRAFFIC_TEN_OCLOCK, LINE, Moment.EN_ROUTE),
        LIGHT_TURBULENCE(SkylinersRegistry.ATC_LIGHT_TURBULENCE, LINE, Moment.EN_ROUTE),
        SMOOTH_RIDE(SkylinersRegistry.ATC_SMOOTH_RIDE, LINE, Moment.EN_ROUTE),
        GEESE(SkylinersRegistry.ATC_GEESE, LINE, Moment.EN_ROUTE),
        BALLOON(SkylinersRegistry.ATC_BALLOON, LINE, Moment.EN_ROUTE),
        SKYHOPPER_HELLO(SkylinersRegistry.ATC_SKYHOPPER_HELLO, EXCHANGE, Moment.EN_ROUTE),
        CARGO_CLIMB(SkylinersRegistry.ATC_CARGO_CLIMB, EXCHANGE, Moment.EN_ROUTE),
        STATIC_OPEN(SkylinersRegistry.ATC_STATIC_OPEN, CARRIER, Moment.EN_ROUTE),
        STATIC_CLICKS(SkylinersRegistry.ATC_STATIC_CLICKS, CARRIER, Moment.EN_ROUTE);

        private final Holder<SoundEvent> sound;
        private final int ticks;
        private final Moment moment;

        Transmission(Holder<SoundEvent> sound, int ticks, Moment moment) {
            this.sound = sound;
            this.ticks = ticks;
            this.moment = moment;
        }
    }

    private enum Moment {
        TAKE_OFF,
        CLIMB_OUT,
        APPROACH,
        ARRIVAL,
        EN_ROUTE;

        boolean fits(Phase phase, double radio) {
            boolean landing = phase == Phase.LAND || phase == Phase.ROLLOUT;
            return switch (this) {
                case TAKE_OFF -> phase == Phase.TAKEOFF;
                case CLIMB_OUT -> radio > Callouts.ON_GROUND && !landing;
                case APPROACH -> radio > Callouts.ON_GROUND && phase == Phase.LAND;
                case ARRIVAL -> radio < Callouts.ON_GROUND;
                case EN_ROUTE -> radio > CHATTER_HEIGHT && !landing && phase != Phase.TAKEOFF;
            };
        }
    }

    private static final List<List<Transmission>> CHATTER = List.of(
        List.of(Transmission.CONTACT_CENTER, Transmission.CENTER_CHECK_IN),
        List.of(Transmission.TRAFFIC_TWO_OCLOCK),
        List.of(Transmission.TRAFFIC_TEN_OCLOCK),
        List.of(Transmission.LIGHT_TURBULENCE),
        List.of(Transmission.SMOOTH_RIDE),
        List.of(Transmission.GEESE),
        List.of(Transmission.BALLOON),
        List.of(Transmission.SKYHOPPER_HELLO),
        List.of(Transmission.CARGO_CLIMB)
    );
    private static final List<Transmission> CRACKLES = List.of(Transmission.STATIC_OPEN, Transmission.STATIC_CLICKS);

    private record Waiting(Transmission transmission, int after, long until) {
    }

    private final Airtime airtime;
    private final Callouts callouts;
    private final Deque<Waiting> waiting = new ArrayDeque<>();
    private final List<List<Transmission>> chatter = new ArrayList<>();
    @Nullable
    private List<Transmission> lastChatter;
    private long nextChatter = -1;
    private long nextCrackle = -1;
    private long clearingUntil;
    private boolean grounded;
    private boolean flown;

    AtcRadio(Airtime airtime, Callouts callouts) {
        this.airtime = airtime;
        this.callouts = callouts;
    }

    boolean requestTakeOff(long now) {
        if (!SkylinersConfig.ATC_CHATTER.get()) {
            return false;
        }
        waiting.clear();
        waiting.add(new Waiting(Transmission.CLEARED_FOR_TAKEOFF, PAUSE, now + CLEARANCE_WAIT));
        clearingUntil = now + CLEARANCE_WAIT;
        return true;
    }

    boolean clearing(long now) {
        return now < clearingUntil;
    }

    void approach(ServerLevel level, BlockEntity autopilot, SableFlight.State state, double radio) {
        call(level, autopilot, state, radio, Phase.LAND, Transmission.CLEARED_TO_LAND);
    }

    void goAround(ServerLevel level, BlockEntity autopilot, SableFlight.State state, double radio) {
        call(level, autopilot, state, radio, Phase.CLIMB, Transmission.GO_AROUND);
    }

    private void call(ServerLevel level, BlockEntity autopilot, SableFlight.State state, double radio, Phase phase, Transmission transmission) {
        if (SkylinersConfig.ATC_CHATTER.get()) {
            waiting.addFirst(new Waiting(transmission, 0, level.getGameTime() + WAIT));
            speak(level, autopilot, state.position(), phase, radio);
        }
    }

    void tick(ServerLevel level, BlockEntity autopilot, SableFlight.State state, double radio, Phase phase) {
        if (!SkylinersConfig.ATC_CHATTER.get()) {
            waiting.clear();
            clearingUntil = 0;
            return;
        }
        long now = level.getGameTime();
        RandomSource random = level.getRandom();
        if (radio > FLOWN) {
            flown = true;
        }
        if (radio < Callouts.ON_GROUND) {
            grounded = true;
            nextChatter = -1;
            nextCrackle = -1;
            if (flown && state.velocity().length() < STOPPED) {
                flown = false;
                waiting.add(new Waiting(Transmission.TAXI_TO_GATE, PAUSE, now + WAIT));
            }
        } else if (grounded && radio > DEPARTURE_HEIGHT && state.velocity().y > 0) {
            grounded = false;
            waiting.add(new Waiting(Transmission.CONTACT_DEPARTURE, PAUSE, now + WAIT));
            waiting.add(new Waiting(Transmission.RADAR_CONTACT, CHANGE_OVER, now + WAIT));
            chatter.clear();
            chatter.add(CHATTER.getFirst());
            nextChatter = now + between(random, HAND_OVER_MIN, HAND_OVER_MAX);
        }
        if (Moment.EN_ROUTE.fits(phase, radio)) {
            chatter(now, random);
        }
        speak(level, autopilot, state.position(), phase, radio);
    }

    private void chatter(long now, RandomSource random) {
        if (nextChatter < 0) {
            nextChatter = now + between(random, CHATTER_MIN, CHATTER_MAX);
        }
        if (nextCrackle < 0) {
            nextCrackle = now + between(random, CRACKLE_MIN, CRACKLE_MAX);
        }
        if (!waiting.isEmpty()) {
            return;
        }
        if (now >= nextChatter) {
            nextChatter = now + between(random, CHATTER_MIN, CHATTER_MAX);
            List<Transmission> next = nextChatter(random);
            for (int i = 0; i < next.size(); i++) {
                waiting.add(new Waiting(next.get(i), i == 0 ? PAUSE : CHANGE_OVER, now + WAIT));
            }
        } else if (now >= nextCrackle) {
            nextCrackle = now + between(random, CRACKLE_MIN, CRACKLE_MAX);
            waiting.add(new Waiting(CRACKLES.get(random.nextInt(CRACKLES.size())), PAUSE, now + WAIT));
        }
    }

    private List<Transmission> nextChatter(RandomSource random) {
        if (chatter.isEmpty()) {
            chatter.addAll(CHATTER);
            Util.shuffle(chatter, random);
            if (chatter.getFirst() == lastChatter) {
                chatter.add(chatter.removeFirst());
            }
        }
        lastChatter = chatter.removeFirst();
        return lastChatter;
    }

    private void speak(ServerLevel level, BlockEntity autopilot, Vec3 flightDeck, Phase phase, double radio) {
        long now = level.getGameTime();
        while (!waiting.isEmpty()) {
            Waiting next = waiting.peekFirst();
            Transmission transmission = next.transmission();
            if (now > next.until() || !transmission.moment.fits(phase, radio)) {
                waiting.removeFirst();
                continue;
            }
            if (airtime.quietFor(now, next.after()) && callouts.quietFor(transmission.ticks)) {
                waiting.removeFirst();
                transmit(level, autopilot, flightDeck, transmission);
            }
            return;
        }
    }

    private void transmit(ServerLevel level, BlockEntity autopilot, Vec3 flightDeck, Transmission transmission) {
        long now = level.getGameTime();
        List<ServerPlayer> listeners = level.players().stream().filter(player -> hears(player, autopilot, flightDeck)).toList();
        airtime.take(now, transmission.ticks, new Airtime.Said(listeners, transmission.sound.value().getLocation()));
        if (transmission == Transmission.CLEARED_FOR_TAKEOFF) {
            clearingUntil = now + transmission.ticks;
        }
        float volume = SkylinersConfig.ATC_VOLUME.get().floatValue();
        long seed = level.getRandom().nextLong();
        for (ServerPlayer player : listeners) {
            player.connection.send(new ClientboundSoundEntityPacket(transmission.sound, SoundSource.VOICE, player, volume, 1.0F, seed));
        }
    }

    private static boolean hears(ServerPlayer player, BlockEntity autopilot, Vec3 flightDeck) {
        return player.position().distanceToSqr(flightDeck) < AutopilotBlockEntity.FLIGHT_DECK * AutopilotBlockEntity.FLIGHT_DECK
            || PilotHelmetItem.worn(player) && Aboard.isAboard(player, autopilot);
    }

    private static long between(RandomSource random, int least, int most) {
        return least + random.nextInt(most - least + 1);
    }
}
