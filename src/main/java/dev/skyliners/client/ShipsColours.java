package dev.skyliners.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import dev.skyliners.airframe.FinArt;
import dev.skyliners.airframe.Livery;
import dev.skyliners.airframe.ZeppelinSize;
import dev.skyliners.block.FlagHalyardBlockEntity;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.slf4j.Logger;

public final class ShipsColours {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int KEPT = 16;
    private static final int TEXTURE_SIZE = 64;
    private static final ResourceLocation BASE = ResourceLocation.withDefaultNamespace("textures/entity/banner/base.png");

    private record Banner(DyeColor base, BannerPatternLayers patterns) {
    }

    private record Fins(int[] picture, ZeppelinSize size) implements PaintOverlay {
        @Override
        public int colour(Livery.Spot spot, boolean fabric, Livery under) {
            int pixel = fabric ? FinArt.pixel(spot) : -1;
            return pixel < 0 ? -1 : picture[pixel];
        }

        @Override
        public double from() {
            return FinArt.front(size);
        }

        @Override
        public double to() {
            return FinArt.back(size);
        }
    }

    private static final Map<Banner, int[]> PICTURES = new LinkedHashMap<>(KEPT, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Banner, int[]> eldest) {
            return size() > KEPT;
        }
    };

    private ShipsColours() {
    }

    static List<PaintOverlay> fins(ClientLevel level, BoundingBox box, ZeppelinSize size) {
        for (FlagHalyardBlockEntity halyard : FlagHalyardBlockEntity.loaded(level)) {
            if (box.isInside(halyard.getBlockPos()) && halyard.closedUp()) {
                return List.of(new Fins(picture(halyard.base(), halyard.patterns()), size));
            }
        }
        return List.of();
    }

    static int[] picture(DyeColor base, BannerPatternLayers patterns) {
        return PICTURES.computeIfAbsent(new Banner(base, patterns), ShipsColours::paint);
    }

    private static int[] paint(Banner banner) {
        float[][] picture = new float[3][FinArt.BANNER_WIDTH * FinArt.BANNER_HEIGHT];
        layer(picture, BASE, banner.base());
        for (BannerPatternLayers.Layer layer : banner.patterns().layers()) {
            ResourceLocation asset = layer.pattern().value().assetId();
            layer(picture, asset.withPath(path -> "textures/entity/banner/" + path + ".png"), layer.color());
        }
        int[] colours = new int[picture[0].length];
        for (int pixel = 0; pixel < colours.length; pixel++) {
            colours[pixel] = channel(picture[0][pixel]) << 16 | channel(picture[1][pixel]) << 8 | channel(picture[2][pixel]);
        }
        return colours;
    }

    private static void layer(float[][] picture, ResourceLocation texture, DyeColor dye) {
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(texture);
        if (resource.isEmpty()) {
            return;
        }
        int tint = dye.getTextureDiffuseColor();
        try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
            int scale = Math.max(1, image.getWidth() / TEXTURE_SIZE);
            for (int pixel = 0; pixel < picture[0].length; pixel++) {
                int abgr = image.getPixelRGBA((1 + pixel % FinArt.BANNER_WIDTH) * scale, (1 + pixel / FinArt.BANNER_WIDTH) * scale);
                float cover = (abgr >>> 24) / 255F;
                float shade = (abgr & 0xFF) / 255F;
                picture[0][pixel] += ((tint >> 16 & 0xFF) / 255F * shade - picture[0][pixel]) * cover;
                picture[1][pixel] += ((tint >> 8 & 0xFF) / 255F * shade - picture[1][pixel]) * cover;
                picture[2][pixel] += ((tint & 0xFF) / 255F * shade - picture[2][pixel]) * cover;
            }
        } catch (IOException e) {
            LOGGER.warn("Could not read the banner texture {} for a zeppelin's fins", texture, e);
        }
    }

    private static int channel(float value) {
        return Math.round(Math.max(0, Math.min(1, value)) * 255);
    }
}
