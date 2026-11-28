package dev.skyliners.block;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;

public record LedSetting(LedColour colour, int brightness, LedMode mode) {
    public static final LedSetting PLAIN = new LedSetting(LedColour.SNOW, 2, LedMode.STEADY);

    public LedSetting {
        brightness = Mth.clamp(brightness, 0, LedStripBlock.BRIGHTEST);
    }

    public LedSetting withColour(LedColour colour) {
        return new LedSetting(colour, brightness, mode);
    }

    public LedSetting withBrightness(int brightness) {
        return new LedSetting(colour, brightness, mode);
    }

    public LedSetting withMode(LedMode mode) {
        return new LedSetting(colour, brightness, mode);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Colour", colour.name());
        tag.putInt("Brightness", brightness);
        tag.putString("Mode", mode.name());
        return tag;
    }

    public static LedSetting load(CompoundTag tag, LedSetting fallback) {
        LedColour colour = LedColour.byName(tag.getString("Colour"), fallback.colour());
        int brightness = tag.contains("Brightness", Tag.TAG_INT) ? tag.getInt("Brightness") : fallback.brightness();
        return new LedSetting(colour, brightness, LedMode.byName(tag.getString("Mode"), fallback.mode()));
    }
}
