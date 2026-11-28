package dev.skyliners.radar;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record Contact(BlockPos block, double x, double y, double z, MarkerIcon icon, MarkerColour colour, boolean airborne, float heading, float speed) implements OnTheMap {
    public static final StreamCodec<ByteBuf, Contact> STREAM_CODEC = StreamCodec.of(Contact::write, Contact::read);

    private static void write(ByteBuf buffer, Contact contact) {
        BlockPos.STREAM_CODEC.encode(buffer, contact.block);
        buffer.writeDouble(contact.x);
        buffer.writeFloat((float) contact.y);
        buffer.writeDouble(contact.z);
        ByteBufCodecs.VAR_INT.encode(buffer, contact.icon.ordinal());
        ByteBufCodecs.VAR_INT.encode(buffer, contact.colour.ordinal());
        buffer.writeBoolean(contact.airborne);
        buffer.writeFloat(contact.heading);
        buffer.writeFloat(contact.speed);
    }

    private static Contact read(ByteBuf buffer) {
        BlockPos block = BlockPos.STREAM_CODEC.decode(buffer);
        double x = buffer.readDouble();
        double y = buffer.readFloat();
        double z = buffer.readDouble();
        MarkerIcon icon = MarkerIcon.of(ByteBufCodecs.VAR_INT.decode(buffer));
        MarkerColour colour = MarkerColour.of(ByteBufCodecs.VAR_INT.decode(buffer));
        return new Contact(block, x, y, z, icon, colour, buffer.readBoolean(), buffer.readFloat(), buffer.readFloat());
    }
}
