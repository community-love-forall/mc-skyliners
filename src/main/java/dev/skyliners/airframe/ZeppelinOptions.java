package dev.skyliners.airframe;

public record ZeppelinOptions(boolean furnished, Livery livery, ZeppelinSize size) {
    public static final ZeppelinOptions PLAIN = new ZeppelinOptions(false, Livery.SILVER, ZeppelinSize.FULL);
    public static final ZeppelinOptions FURNISHED = new ZeppelinOptions(true, Livery.SILVER, ZeppelinSize.FULL);
    public static final ZeppelinOptions FESTIVE = new ZeppelinOptions(true, Livery.FESTIVE, ZeppelinSize.FULL);

    public ZeppelinOptions sized(ZeppelinSize size) {
        return new ZeppelinOptions(furnished, livery, size);
    }
}
