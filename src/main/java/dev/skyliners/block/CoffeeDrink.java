package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

public enum CoffeeDrink implements StringRepresentable {
    ESPRESSO(true, false),
    CAPPUCCINO(true, true),
    MOCHA(true, true),
    BABYCINO(false, true);

    private final boolean coffee;
    private final boolean milk;

    CoffeeDrink(boolean coffee, boolean milk) {
        this.coffee = coffee;
        this.milk = milk;
    }

    public boolean coffee() {
        return coffee;
    }

    public boolean milk() {
        return milk;
    }

    public ItemStack cup() {
        return switch (this) {
            case ESPRESSO -> new ItemStack(SkylinersRegistry.ESPRESSO.get());
            case CAPPUCCINO -> new ItemStack(SkylinersRegistry.CAPPUCCINO.get());
            case MOCHA -> new ItemStack(SkylinersRegistry.MOCHA.get());
            case BABYCINO -> new ItemStack(SkylinersRegistry.BABYCINO.get());
        };
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
