record Ping(Side side) implements CustomPacketPayload {
    static final StreamCodec<FriendlyByteBuf, Ping> STREAM_CODEC =
        StreamCodec.composite(NeoForgeStreamCodecs.enumCodec(Side.class), Ping::side, Ping::new);
}
