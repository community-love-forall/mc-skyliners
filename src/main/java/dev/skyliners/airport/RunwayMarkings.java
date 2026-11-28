package dev.skyliners.airport;

import net.minecraft.core.Direction;

final class RunwayMarkings {
    enum Paint {
        ASPHALT, WHITE, SHOULDER, CENTRE_LIGHT
    }

    static final int SHOULDER = 4;
    private static final int DASH = 12;
    private static final int GAP = 8;
    private static final String[][] DIGITS = {
        {"###", "#.#", "#.#", "#.#", "###"}, {".#.", "##.", ".#.", ".#.", "###"}, {"###", "..#", "###", "#..", "###"},
        {"###", "..#", "###", "..#", "###"}, {"#.#", "#.#", "###", "..#", "..#"}, {"###", "#..", "###", "..#", "###"},
        {"###", "#..", "###", "#.#", "###"}, {"###", "..#", "..#", "..#", "..#"}, {"###", "#.#", "###", "#.#", "###"},
        {"###", "#.#", "###", "..#", "###"},
    };

    private final int length;
    private final int paved;
    private final int unit;
    private final String startNumber;
    private final String endNumber;

    RunwayMarkings(int length, int halfWidth, Direction along) {
        this.length = length;
        this.paved = halfWidth - SHOULDER;
        this.unit = Math.max(1, paved / 20);
        this.startNumber = number(along);
        this.endNumber = number(along.getOpposite());
    }

    private static String number(Direction heading) {
        return switch (heading) {
            case EAST -> "09";
            case SOUTH -> "18";
            case WEST -> "27";
            default -> "36";
        };
    }

    Paint at(int along, int across) {
        if (Math.abs(across) > paved) {
            return Paint.SHOULDER;
        }
        if (Math.abs(across) == paved) {
            return Paint.WHITE;
        }
        boolean farHalf = along >= length / 2;
        int fromEnd = farHalf ? length - 1 - along : along;
        int right = farHalf ? -across : across;
        Paint end = endMarking(fromEnd, right, farHalf ? endNumber : startNumber);
        return end != null ? end : centreLine(along, across);
    }

    private Paint endMarking(int fromEnd, int right, String number) {
        int keysFrom = 2 * unit;
        int keysTo = keysFrom + 10 * unit;
        if (fromEnd >= keysFrom && fromEnd < keysTo) {
            return pianoKey(right) ? Paint.WHITE : Paint.ASPHALT;
        }
        int numberFrom = keysTo + 4 * unit;
        int numberTo = numberFrom + 10 * unit;
        if (fromEnd >= numberFrom && fromEnd < numberTo) {
            return numberPixel(number, (numberTo - 1 - fromEnd) / (2 * unit), right) ? Paint.WHITE : Paint.ASPHALT;
        }
        int aimFrom = numberTo + 16 * unit;
        if (fromEnd >= aimFrom && fromEnd < aimFrom + 12 * unit) {
            int out = Math.abs(right);
            return out >= 3 * unit && out < 5 * unit ? Paint.WHITE : Paint.ASPHALT;
        }
        return fromEnd < numberTo ? Paint.ASPHALT : null;
    }

    private boolean pianoKey(int right) {
        int out = Math.abs(right);
        return out > 2 * unit && out < paved - unit && (out / unit) % 2 == 1;
    }

    private boolean numberPixel(String number, int row, int right) {
        int width = 7 * unit;
        int column = right + width / 2;
        if (column < 0 || column >= width || row < 0 || row >= 5) {
            return false;
        }
        int pixel = column / unit;
        if (pixel == 3) {
            return false;
        }
        String[] digit = DIGITS[number.charAt(pixel < 3 ? 0 : 1) - '0'];
        return digit[row].charAt(pixel < 3 ? pixel : pixel - 4) == '#';
    }

    private Paint centreLine(int along, int across) {
        if (Math.abs(across) > unit / 2) {
            return Paint.ASPHALT;
        }
        int phase = along % (DASH + GAP);
        if (phase < DASH) {
            return Paint.WHITE;
        }
        return across == 0 && phase == DASH + GAP / 2 ? Paint.CENTRE_LIGHT : Paint.ASPHALT;
    }
}
