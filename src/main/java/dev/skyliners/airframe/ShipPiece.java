package dev.skyliners.airframe;

interface ShipPiece {
    default boolean wanted() {
        return true;
    }

    void build();
}
