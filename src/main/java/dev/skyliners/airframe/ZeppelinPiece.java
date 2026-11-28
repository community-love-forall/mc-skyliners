package dev.skyliners.airframe;

interface ZeppelinPiece {
    default boolean wanted(ZeppelinOptions options) {
        return true;
    }

    default boolean fits(ZeppelinSize size) {
        return size == ZeppelinSize.FULL;
    }

    void build();
}
