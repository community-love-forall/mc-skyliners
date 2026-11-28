package dev.skyliners.block;

import dev.skyliners.airframe.CameraSpot;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

public final class CameraButtons {
    private static final double INSET = 0.08;
    private static final double WIDTH = 0.2;
    private static final double HEIGHT = 0.09;
    private static final double GAP = 0.02;

    private CameraButtons() {
    }

    public static TouchPanel.Layout layout(int cameras) {
        List<TouchPanel.Tile> buttons = new ArrayList<>();
        for (int camera = 0; camera < cameras; camera++) {
            double left = INSET + camera * (WIDTH + GAP);
            buttons.add(new TouchPanel.Tile(left, INSET, left + WIDTH, INSET + HEIGHT));
        }
        return new TouchPanel.Layout(buttons);
    }

    @Nullable
    public static <T extends CameraSpot> T at(List<T> cameras, double across, double up) {
        int button = layout(cameras.size()).at(across, up);
        return button < 0 ? null : cameras.get(button);
    }
}
