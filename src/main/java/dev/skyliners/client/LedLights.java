package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LedColour;
import dev.skyliners.block.LedMode;
import dev.skyliners.block.LedPanelBlockEntity;
import dev.skyliners.block.LedSetting;
import dev.skyliners.block.LedStripBlock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class LedLights {
    private record Lit(BlockPos panel, BoundingBox box, @Nullable LedPanelBlockEntity.Wedge wedge, LedSetting setting) {
        boolean covers(BlockPos pos) {
            return box.isInside(pos) && (wedge == null || wedge.contains(pos));
        }
    }

    private static final float[] FACE_SHARE = {0, 0.5F, 0.75F, 1};
    private static final int UNLIT = 0x2C3036;
    static final float ANIMATED_BASE = 0.3F;
    private static final int BREATH_STEP_TICKS = 10;
    private static final float[] BREATH = {0.3F, 0.55F, 0.8F, 1, 1, 0.8F, 0.55F, 0.3F};
    static final int CHASE_BAND = 2;
    private static final int CHASE_STEP_TICKS = 4;
    private static final float CLUB_LOW = 0.15F;

    private static volatile List<Lit> lit = List.of();
    private static final Map<BlockPos, Lit> MESHED = new HashMap<>();

    private LedLights() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((RegisterColorHandlersEvent.Block event) -> event.register(LedLights::tint, SkylinersRegistry.LED_STRIP.get(),
            SkylinersRegistry.LED_STRIP_LINE.get()));
        modEventBus.addListener(LedLights::renderers);
        modEventBus.addListener(LedPanelRenderer::registerBuffers);
        NeoForge.EVENT_BUS.addListener(LedLights::tick);
        NeoForge.EVENT_BUS.addListener(LedPanelRenderer::drawGlows);
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SkylinersRegistry.LED_PANEL_ENTITY.get(), context -> new LedPanelRenderer());
        event.registerBlockEntityRenderer(SkylinersRegistry.LED_CONSOLE_ENTITY.get(), context -> new LedConsoleRenderer());
    }

    public static int tint(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tintIndex) {
        LedSetting setting = pos == null ? LedSetting.PLAIN : settingAt(pos);
        int brightness = state.hasProperty(LedStripBlock.BRIGHTNESS) ? state.getValue(LedStripBlock.BRIGHTNESS) : setting.brightness();
        if (brightness <= 0) {
            return UNLIT;
        }
        return scaled(setting.colour().rgb(), share(brightness) * (setting.mode().animated() ? ANIMATED_BASE : 1));
    }

    private static LedSetting settingAt(BlockPos pos) {
        for (Lit story : lit) {
            if (story.covers(pos)) {
                return story.setting();
            }
        }
        return LedSetting.PLAIN;
    }

    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            lit = List.of();
            MESHED.clear();
            return;
        }
        List<Lit> now = new ArrayList<>();
        for (LedPanelBlockEntity panel : LedPanelBlockEntity.loaded(level)) {
            BoundingBox box = panel.box();
            if (box != null) {
                now.add(new Lit(panel.getBlockPos().immutable(), box, panel.wedge(), panel.setting()));
            }
        }
        lit = List.copyOf(now);
        for (Lit story : now) {
            remesh(MESHED.get(story.panel()), story);
        }
        MESHED.clear();
        now.forEach(story -> MESHED.put(story.panel(), story));
    }

    private static void remesh(@Nullable Lit before, Lit after) {
        LedSetting was = before == null ? LedSetting.PLAIN : before.setting();
        LedSetting is = after.setting();
        if (was.colour() == is.colour() && was.mode().animated() == is.mode().animated()) {
            return;
        }
        BoundingBox box = after.box();
        for (BlockPos section : BlockPos.betweenClosed(SectionPos.blockToSectionCoord(box.minX()), SectionPos.blockToSectionCoord(box.minY()),
            SectionPos.blockToSectionCoord(box.minZ()), SectionPos.blockToSectionCoord(box.maxX()), SectionPos.blockToSectionCoord(box.maxY()),
            SectionPos.blockToSectionCoord(box.maxZ()))) {
            Minecraft.getInstance().levelRenderer.setSectionDirty(section.getX(), section.getY(), section.getZ());
        }
    }

    static float share(int brightness) {
        return FACE_SHARE[Math.max(0, Math.min(brightness, LedStripBlock.BRIGHTEST))];
    }

    static int scaled(int rgb, float share) {
        int red = Math.min(255, Math.round((rgb >> 16 & 0xFF) * share));
        int green = Math.min(255, Math.round((rgb >> 8 & 0xFF) * share));
        int blue = Math.min(255, Math.round((rgb & 0xFF) * share));
        return red << 16 | green << 8 | blue;
    }

    static float intensity(LedMode mode, double ticks, double along, boolean ceiling) {
        return switch (mode) {
            case STEADY -> 1;
            case BREATHE -> BREATH[Math.floorMod((long) Math.floor(ticks / BREATH_STEP_TICKS), BREATH.length)];
            case CHASE -> chaseLit(along, ticks, ceiling) ? 1 : ANIMATED_BASE;
            case CLUB -> pulse(ticks);
        };
    }

    static boolean chaseLit(double along, double ticks, boolean ceiling) {
        long step = (long) Math.floor(ticks / CHASE_STEP_TICKS);
        double moved = ceiling ? along + step : along - step;
        return Math.floorMod((long) Math.floor(moved / CHASE_BAND), 2) == 0;
    }

    static float pulse(double ticks) {
        double into = ticks / TechnoRoom.BEAT_TICKS % 1;
        return (float) (CLUB_LOW + (1 - CLUB_LOW) * (1 - into) * (1 - into));
    }

    static LedColour colourNow(LedSetting setting, double ticks, boolean ceiling) {
        if (setting.mode() != LedMode.CLUB) {
            return setting.colour();
        }
        boolean offBeat = Math.floorMod((long) Math.floor(ticks / TechnoRoom.BEAT_TICKS), 2) == 1;
        return offBeat != ceiling ? setting.colour().partner() : setting.colour();
    }

    static int looks(LedSetting setting, double ticks, double along, boolean ceiling) {
        if (setting.brightness() <= 0) {
            return 0xFF000000 | UNLIT;
        }
        float bright = share(setting.brightness()) * intensity(setting.mode(), ticks, along, ceiling);
        return 0xFF000000 | scaled(colourNow(setting, ticks, ceiling).rgb(), bright);
    }
}
