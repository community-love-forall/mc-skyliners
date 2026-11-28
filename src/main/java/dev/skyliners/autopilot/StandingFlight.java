package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.block.Announcement;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.spaceweather.SpaceWeather;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

abstract class StandingFlight extends CraftFlight {
    private final EdgeOfSpace space = new EdgeOfSpace();
    private final SpaceGravity gravity = new SpaceGravity();
    private final SpaceWeather weather = new SpaceWeather();

    abstract void landHere(AutopilotBlockEntity autopilot, SableFlight.State state);

    abstract String comingDownKey();

    abstract String offOnceDownKey();

    abstract double feetOverGround(Level level, AutopilotBlockEntity autopilot);

    double aloft(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight) {
        double radio = keptAloft(level, autopilot, flight);
        space.watch(level, autopilot, flight);
        gravity.tick(level, autopilot, flight);
        weather.tick(level, autopilot, flight);
        return radio;
    }

    @Override
    SpaceWeather spaceWeather() {
        return weather;
    }

    boolean light() {
        return gravity.light();
    }

    @Override
    Component comeDown(AutopilotBlockEntity autopilot, SableFlight.State state) {
        if (autopilot.phase != AutopilotBlockEntity.Phase.DESCENT && autopilot.phase != AutopilotBlockEntity.Phase.LAND) {
            autopilot.announcements.announce(Announcement.LANDING, autopilot);
            autopilot.phase = AutopilotBlockEntity.Phase.DESCENT;
        }
        landHere(autopilot, state);
        autopilot.lateral = AutopilotBlockEntity.Lateral.HEADING;
        autopilot.landAtPin = false;
        autopilot.changed();
        return Component.translatable(comingDownKey());
    }

    @Override
    Component offInTheAir(AutopilotBlockEntity autopilot, SableFlight.State state) {
        comeDown(autopilot, state);
        autopilot.getLevel().playSound(null, autopilot.getBlockPos(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS,
            AutopilotBlockEntity.NOTE_VOLUME, AutopilotBlockEntity.NOTE_LOW);
        return Component.translatable(offOnceDownKey());
    }

    @Override
    boolean landing(AutopilotBlockEntity.Phase phase) {
        return phase == AutopilotBlockEntity.Phase.DESCENT;
    }

    @Override
    double ceiling(Level level, AutopilotBlockEntity autopilot, double highest) {
        return SkylinersConfig.ROCKET_CEILING.get();
    }

    @Override
    double radio(Level level, AutopilotBlockEntity autopilot, double radio) {
        return Math.min(radio, feetOverGround(level, autopilot));
    }
}
