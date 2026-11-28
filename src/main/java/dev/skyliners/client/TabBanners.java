package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

public final class TabBanners {
    private static final int COLUMNS = 9;
    private static final int ROWS = 5;
    private static final int SLOT = 18;
    private static final int GRID_X = 8;
    private static final int GRID_Y = 17;
    private static final int BANNER = 0xFF1C2A44;
    private static final int BANNER_EDGE = 0xFF3A5A8C;
    private static final int TITLE = 0xFFFFFFFF;

    private TabBanners() {
    }

    public static void layOut(ScreenEvent.Render.Pre event) {
        if (!(event.getScreen() instanceof CreativeModeInventoryScreen screen) || !showing()) {
            return;
        }
        NonNullList<ItemStack> items = screen.getMenu().items;
        if (items.isEmpty() || items.contains(ItemStack.EMPTY)) {
            return;
        }
        Map<Item, Integer> sections = new HashMap<>();
        for (int i = 0; i < SkylinersRegistry.TAB_SECTIONS.size(); i++) {
            for (Supplier<? extends Item> item : SkylinersRegistry.TAB_SECTIONS.get(i).items()) {
                sections.put(item.get(), i);
            }
        }
        List<ItemStack> laidOut = new ArrayList<>();
        int section = -1;
        for (ItemStack stack : items) {
            int next = sections.getOrDefault(stack.getItem(), section);
            if (next != section) {
                pad(laidOut);
                for (int i = 0; i < COLUMNS; i++) {
                    laidOut.add(ItemStack.EMPTY);
                }
                section = next;
            }
            laidOut.add(stack);
        }
        items.clear();
        items.addAll(laidOut);
        screen.getMenu().scrollTo(screen.scrollOffs);
    }

    private static void pad(List<ItemStack> items) {
        while (items.size() % COLUMNS != 0) {
            items.add(ItemStack.EMPTY);
        }
    }

    public static void draw(ContainerScreenEvent.Render.Foreground event) {
        if (!(event.getContainerScreen() instanceof CreativeModeInventoryScreen screen) || !showing()) {
            return;
        }
        List<ItemStack> items = screen.getMenu().items;
        int top = screen.getMenu().getRowIndexForScroll(screen.scrollOffs);
        for (int row = top; row < top + ROWS; row++) {
            ItemStack first = bannerAt(items, row);
            if (first != null) {
                banner(event.getGuiGraphics(), GRID_Y + (row - top) * SLOT, first);
            }
        }
    }

    private static ItemStack bannerAt(List<ItemStack> items, int row) {
        int start = row * COLUMNS;
        if (start + COLUMNS >= items.size()) {
            return null;
        }
        for (int i = start; i < start + COLUMNS; i++) {
            if (!items.get(i).isEmpty()) {
                return null;
            }
        }
        ItemStack first = items.get(start + COLUMNS);
        return first.isEmpty() ? null : first;
    }

    private static void banner(GuiGraphics graphics, int y, ItemStack first) {
        int width = COLUMNS * SLOT;
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 200);
        graphics.fill(GRID_X, y, GRID_X + width, y + SLOT, BANNER);
        graphics.fill(GRID_X, y, GRID_X + width, y + 1, BANNER_EDGE);
        graphics.fill(GRID_X, y + SLOT - 1, GRID_X + width, y + SLOT, BANNER_EDGE);
        graphics.renderItem(first, GRID_X + 1, y + 1);
        String name = SkylinersRegistry.TAB_SECTIONS.stream()
            .filter(section -> section.items().stream().anyMatch(item -> item.get() == first.getItem()))
            .findFirst().map(SkylinersRegistry.TabSection::name).orElse("");
        graphics.drawString(Minecraft.getInstance().font, Component.translatable("itemGroup.skyliners." + name), GRID_X + SLOT + 4, y + 5, TITLE);
        graphics.pose().popPose();
    }

    private static boolean showing() {
        return CreativeModeInventoryScreen.selectedTab == SkylinersRegistry.TAB.get();
    }
}
