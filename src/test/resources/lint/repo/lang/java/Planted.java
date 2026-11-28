class Planted {
    void say(Object x) {
        Component.translatable("planted.kept");
        Component.translatable("planted.missing", x);
        Component.translatable("planted." + x);
    }
}
