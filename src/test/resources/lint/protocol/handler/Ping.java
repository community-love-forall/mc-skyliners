record Ping(int id) implements CustomPacketPayload {
    static final StreamCodec<ByteBuf, Ping> STREAM_CODEC = StreamCodec.composite(IDS, Ping::id, Ping::new);
    private static final StreamCodec<ByteBuf, Integer> IDS = ByteBufCodecs.VAR_INT;

    static void handle(Ping ping, Context context) {
        context.reply(ping.id() + 1);
        context.log(ping);
    }
}
