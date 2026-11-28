package dev.skyliners.client;

import dev.skyliners.Skyliners;
import dev.skyliners.client.PanelArt.Icon;
import dev.skyliners.radar.Contact;
import dev.skyliners.radar.MarkerColour;
import dev.skyliners.radar.MarkerIcon;
import dev.skyliners.radar.PlayerContact;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class MarkerArt {
    static final int RADIUS = 8;
    static final int FACE_RADIUS = 5;
    private static final int FACE_FRAME = 0xFFFFFFFF;
    private static final int INSIDE = 0xF0081226;
    private static final int HEADING_FROM = RADIUS + 2;
    private static final int HEADING_DOTS = 3;
    private static final int HEADING_GAP = 2;
    private static final Map<MarkerIcon, Icon> ICONS = new EnumMap<>(MarkerIcon.class);
    private static final Map<MarkerIcon, ResourceLocation> TEXTURES = new EnumMap<>(MarkerIcon.class);

    static {
        for (MarkerIcon icon : MarkerIcon.values()) {
            ICONS.put(icon, Icon.of(icon.texture()));
            TEXTURES.put(icon, ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/gui/" + icon.texture() + ".png"));
        }
    }

    private MarkerArt() {
    }

    static Icon icon(MarkerIcon icon) {
        return ICONS.get(icon);
    }

    static ResourceLocation texture(MarkerIcon icon) {
        return TEXTURES.get(icon);
    }

    static void draw(GuiGraphics graphics, MarkerIcon icon, MarkerColour colour, int x, int y, int scale) {
        PanelArt.drawDisc(graphics, x, y, RADIUS * scale, colour.argb());
        PanelArt.drawDisc(graphics, x, y, RADIUS * scale - scale, INSIDE);
        int half = Icon.SIZE * scale / 2;
        icon(icon).draw(graphics, x - half, y - half, scale, colour.argb());
    }

    static void draw(GuiGraphics graphics, Contact contact, int x, int y) {
        draw(graphics, contact.icon(), contact.colour(), x, y, 1);
        if (!contact.airborne() || Float.isNaN(contact.heading())) {
            return;
        }
        double angle = Math.toRadians(contact.heading());
        for (int dot = 0; dot < HEADING_DOTS; dot++) {
            int out = HEADING_FROM + dot * HEADING_GAP;
            int dx = (int) Math.round(Math.sin(angle) * out);
            int dy = (int) Math.round(-Math.cos(angle) * out);
            graphics.fill(x + dx, y + dy, x + dx + 1, y + dy + 1, contact.colour().argb());
        }
    }

    static void draw(GuiGraphics graphics, PlayerContact player, int x, int y) {
        int half = FACE_RADIUS - 1;
        graphics.fill(x - FACE_RADIUS, y - FACE_RADIUS, x + FACE_RADIUS, y + FACE_RADIUS, FACE_FRAME);
        PlayerFaceRenderer.draw(graphics, skin(player), x - half, y - half, half * 2);
    }

    private static PlayerSkin skin(PlayerContact player) {
        return skin(player.id());
    }

    static PlayerSkin skin(UUID id) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        PlayerInfo info = connection != null ? connection.getPlayerInfo(id) : null;
        return info != null ? info.getSkin() : DefaultPlayerSkin.get(id);
    }

    static List<Component> describe(Contact contact, double fromX, double fromZ) {
        List<Component> lines = new ArrayList<>();
        lines.add(contact.icon().title().copy().withColor(contact.colour().rgb()));
        where(lines, contact.x(), contact.z(), fromX, fromZ);
        if (contact.airborne()) {
            lines.add(Component.translatable("screen.skyliners.map.contact.flight",
                Mth.floor(contact.y()), String.format(Locale.ROOT, "%.0f", contact.speed())));
        }
        return lines;
    }

    static List<Component> describe(PlayerContact player, double fromX, double fromZ) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(player.name()));
        where(lines, player.x(), player.z(), fromX, fromZ);
        return lines;
    }

    static void where(List<Component> lines, double x, double z, double fromX, double fromZ) {
        lines.add(Component.translatable("screen.skyliners.map.contact.where", Mth.floor(x), Mth.floor(z)));
        long distance = Math.round(Math.hypot(x - fromX, z - fromZ));
        lines.add(Component.translatable("screen.skyliners.map.contact.distance", distance));
    }
}
