package dev.skyliners.client;

import dev.skyliners.radar.Contact;
import dev.skyliners.radar.PlayerContact;
import dev.skyliners.radar.RadarContacts;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class RadarPicture {
    private static final long STALE = 5000;
    private static List<Contact> contacts = List.of();
    private static List<PlayerContact> players = List.of();
    private static WeakReference<Level> told = new WeakReference<>(null);
    private static long toldAt;
    private static Map<BlockPos, Float> climbs = Map.of();

    private RadarPicture() {
    }

    public static void receive(RadarContacts payload) {
        Level level = Minecraft.getInstance().level;
        long now = Util.getMillis();
        climbs = climbs(in(level), payload.contacts(), (now - toldAt) / 1000.0F);
        contacts = List.copyOf(payload.contacts());
        players = List.copyOf(payload.players());
        told = new WeakReference<>(level);
        toldAt = now;
    }

    private static Map<BlockPos, Float> climbs(List<Contact> before, List<Contact> now, float seconds) {
        if (before.isEmpty() || seconds <= 0 || seconds * 1000 > STALE) {
            return Map.of();
        }
        Map<BlockPos, Double> heights = new HashMap<>();
        before.forEach(contact -> heights.put(contact.block(), contact.y()));
        Map<BlockPos, Float> climbs = new HashMap<>();
        for (Contact contact : now) {
            Double height = heights.get(contact.block());
            if (height != null) {
                climbs.put(contact.block(), (float) ((contact.y() - height) / seconds));
            }
        }
        return climbs;
    }

    static List<Contact> in(Level level) {
        return told.get() == level ? contacts : List.of();
    }

    static List<PlayerContact> others(Level level) {
        Player self = Minecraft.getInstance().player;
        if (told.get() != level || self == null) {
            return List.of();
        }
        return players.stream().filter(player -> !player.id().equals(self.getUUID())).toList();
    }

    static float climb(Contact contact) {
        return climbs.getOrDefault(contact.block(), 0F);
    }
}
