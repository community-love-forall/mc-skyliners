package dev.skyliners.airframe;

import net.minecraft.core.Direction;

final class ZeppelinDeckRail implements ZeppelinPiece {
    private final ZeppelinLayout layout;

    ZeppelinDeckRail(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        int floor = layout.upperDeckRow();
        int front = layout.deckFront();
        int reach = (int) Math.ceil(layout.radiusAt(front));
        for (int x = -reach; x <= reach; x++) {
            if (overDrop(x, floor, front)) {
                layout.railAlong(x, floor, front, Direction.NORTH);
            }
        }
    }

    private boolean overDrop(int x, int floor, int front) {
        boolean standing = !layout.isOpen(x, floor, front) && layout.isOpen(x, floor + 1, front) && layout.inHull(x, floor + 1, front);
        return standing && layout.isOpen(x, floor, front - 1) && layout.isOpen(x, floor + 1, front - 1);
    }
}
