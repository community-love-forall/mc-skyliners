package dev.skyliners.block;

import dev.skyliners.Skyliners;
import java.util.Locale;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

public record LookIntoMicroscope(Slide slide) implements CustomPacketPayload {
    public static final Type<LookIntoMicroscope> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "look_into_microscope"));
    public static final StreamCodec<FriendlyByteBuf, LookIntoMicroscope> STREAM_CODEC = StreamCodec.composite(
        NeoForgeStreamCodecs.enumCodec(Slide.class), LookIntoMicroscope::slide,
        LookIntoMicroscope::new
    );

    public enum Slide {
        TARDIGRADE,
        ALGAE,
        MUSCLE,
        DIATOMS;

        public String picture() {
            return "microscope_" + name().toLowerCase(Locale.ROOT);
        }
    }

    @Override
    public Type<LookIntoMicroscope> type() {
        return TYPE;
    }
}
