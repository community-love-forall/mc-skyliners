package dev.skyliners.block;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public enum RocketFinish implements StringRepresentable {
    ENTRY, CARGO, MESS, BUNKS, GREENHOUSE, POOL, CLUB, LAB, LOUNGE, COCKPIT, DOME;

    public static final EnumProperty<RocketFinish> PROPERTY = EnumProperty.create("finish", RocketFinish.class);

    private static final RocketFinish[] BY_STORY = {ENTRY, CARGO, MESS, BUNKS, GREENHOUSE, POOL, CLUB, LAB, LOUNGE};

    public static RocketFinish ofStory(int story) {
        return story >= 0 && story < BY_STORY.length ? BY_STORY[story] : COCKPIT;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
