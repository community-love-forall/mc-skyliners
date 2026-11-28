package dev.skyliners.autopilot;

import dev.skyliners.block.VillageSpotter;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.spaceweather.SpaceWeather;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;

public abstract class CraftFlight {
    public abstract Craft craft();

    abstract boolean assembledThroughSable();

    boolean wired() {
        return true;
    }

    abstract String unwiredKey();

    abstract String assemblingKey();

    abstract String offKey();

    List<BlockPos> links() {
        return List.of();
    }

    void turn(Rotation turn) {
    }

    void save(CompoundTag tag) {
    }

    void load(CompoundTag tag, Rotation turn) {
    }

    void saveShared(CompoundTag tag) {
    }

    void loadShared(CompoundTag tag) {
    }

    void saveShown(CompoundTag tag) {
    }

    void loadShown(CompoundTag tag) {
    }

    void engage(AutopilotBlockEntity autopilot, SableFlight.State state) {
    }

    abstract void tick(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight);

    void stop(ServerLevel level, AutopilotBlockEntity autopilot) {
    }

    @Nullable
    Component comeDown(AutopilotBlockEntity autopilot, SableFlight.State state) {
        return null;
    }

    @Nullable
    Component offInTheAir(AutopilotBlockEntity autopilot, SableFlight.State state) {
        return null;
    }

    boolean landing(AutopilotBlockEntity.Phase phase) {
        return false;
    }

    void goAround() {
    }

    boolean noGroundAtPin() {
        return false;
    }

    Holder<SoundEvent> says(Holder<SoundEvent> announcement) {
        return announcement;
    }

    boolean followsLevers() {
        return false;
    }

    @Nullable
    SpaceWeather spaceWeather() {
        return null;
    }

    @Nullable
    Component modeSaid(AutopilotBlockEntity autopilot) {
        return null;
    }

    abstract int climb();

    abstract double cruise();

    double ceiling(Level level, AutopilotBlockEntity autopilot, double highest) {
        return highest;
    }

    double radio(Level level, AutopilotBlockEntity autopilot, double radio) {
        return radio;
    }

    static double keptAloft(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight) {
        double radio = autopilot.radioAltitude(level, flight);
        autopilot.keepLoaded(level, flight, radio);
        autopilot.lightning.tick(level, autopilot, flight.position(), radio);
        VillageSpotter.tick(level, autopilot, flight.position());
        return radio;
    }

    static void watchArrival(AutopilotBlockEntity autopilot, SableFlight.State flight, double radio) {
        autopilot.watchArrival(flight, radio + flight.apex() - flight.position().y > AutopilotBlockEntity.AIRBORNE);
    }
}
