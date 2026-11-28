package dev.skyliners.airframe;

import dev.skyliners.block.ShellGeometry;

public final class SurfaceCut {
    private SurfaceCut() {
    }

    public interface Surface {
        double depth(double x, double y, double z);

        double[] outward(double x, double y, double z);
    }

    public static int shape(Surface surface, double x0, double y0, double z0) {
        int[] corners = new int[8];
        boolean within = false;
        boolean inside = true;
        for (int corner = 0; corner < 8; corner++) {
            corners[corner] = corner(surface, x0 + (corner & 1), y0 + (corner >> 1 & 1), z0 + (corner >> 2 & 1));
            within |= corners[corner] != ShellGeometry.OUTSIDE;
            inside &= corners[corner] == ShellGeometry.INSIDE;
        }
        if (!within || inside) {
            return ShellGeometry.NONE;
        }
        int shape = ShellGeometry.snapped(corners);
        if (shape != ShellGeometry.UNMATCHED) {
            return shape;
        }
        double[] out = surface.outward(x0 + 0.5, y0 + 0.5, z0 + 0.5);
        double depth = surface.depth(x0 + 0.5, y0 + 0.5, z0 + 0.5);
        return ShellGeometry.cut(out[0], out[1], out[2], 0.5 - out[0] * depth, 0.5 - out[1] * depth, 0.5 - out[2] * depth);
    }

    private static int corner(Surface surface, double x, double y, double z) {
        double depth = surface.depth(x, y, z);
        if (depth < -ShellGeometry.ON_SURFACE) {
            return ShellGeometry.INSIDE;
        }
        return depth > ShellGeometry.ON_SURFACE ? ShellGeometry.OUTSIDE : ShellGeometry.ON;
    }
}
