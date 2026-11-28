package dev.skyliners.client;

import dev.skyliners.SkylinersClientConfig;
import dev.skyliners.SkylinersRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

public final class CameraShake {
    private static final float RUMBLE = 0.35F;
    private static final double RUMBLE_SPEED = 40;
    private static final float SWAY = 0.25F;
    private static final float THUMP_PER_SINK = 0.4F;
    private static final float MAX_THUMP = 3F;
    private static final float HEARD_THUMP = 0.1F;
    private static final double LANDING_RUN = 10;
    private static final float SOFTEST = 0.4F;
    private static final float HARDEST = 1.0F;
    private static final float THUMP_FADE = 0.82F;
    private static final float TURBULENCE = 1.6F;
    private static final float TURBULENCE_FADE_TICKS = 20;
    private static final float POCKET_DIP = 7;
    private static final int POCKET_TICKS = 30;
    private static final float POCKET_DROP = 0.2F;
    private static final int BLAST_TICKS = 90;
    private static final float BLAST_EDGE = 0.35F;
    private static final float BLAST_NEAR = 1;
    private static final double BLAST_SETTLING = 1.3;
    private static final float[] BLAST_YAW = {3.2F, 0.9F, 1.8F, 5.1F};
    private static final float[] BLAST_PITCH = {2.6F, 0.8F, 2.2F, 6.3F};
    private static final float[] BLAST_ROLL = {1.3F, 0.4F, 1.4F, 4.4F};
    private static final float BLAST_MOST = 16;
    private static final float JOLT = 6;
    private static final float JOLT_ROLL = 0.7F;
    private static final float JOLT_FADE = 0.8F;

    private static final RandomSource RANDOM = RandomSource.create();
    private static final GroundContact GROUND = new GroundContact();
    private static float thump;
    private static float rumble;
    private static float sway;
    private static float rough;
    private static int roughLeft;
    private static float roughStrength;
    private static float pocket;
    private static int pocketTicks = POCKET_TICKS;
    private static float time;
    private static boolean wasOnGround = true;
    private static double lastSink;
    private static float blast;
    private static int blastTicks = BLAST_TICKS;
    private static float jolt;

    private CameraShake() {
    }

    public static void blast(float strength) {
        if (strength <= 0) {
            return;
        }
        blast = Mth.lerp(strength, BLAST_EDGE, BLAST_NEAR);
        blastTicks = 0;
    }

    public static void turbulence(float strength, int ticks) {
        roughStrength = strength;
        roughLeft = ticks;
    }

    public static void impact(float strength) {
        jolt = Math.max(jolt, JOLT * Mth.clamp(strength, 0, 1));
    }

    public static void jolt(float strength, int ticks) {
        if (roughLeft > 0 && roughStrength >= strength) {
            return;
        }
        roughStrength = strength;
        roughLeft = ticks;
    }

    public static void airPocket(float depth) {
        pocket = depth;
        pocketTicks = 0;
    }

    private static void touchdown(Player player, float hard, double speed) {
        if (speed >= LANDING_RUN || hard >= HEARD_THUMP) {
            player.level().playLocalSound(player.getX(), player.getY(), player.getZ(), SkylinersRegistry.TOUCHDOWN.get(), SoundSource.BLOCKS,
                Mth.lerp(hard, SOFTEST, HARDEST), 1.0F, false);
        }
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        thump *= THUMP_FADE;
        jolt *= JOLT_FADE;
        time++;
        roughLeft = Math.max(0, roughLeft - 1);
        pocketTicks = Math.min(POCKET_TICKS, pocketTicks + 1);
        blastTicks = Math.min(BLAST_TICKS, blastTicks + 1);
        rough = TURBULENCE * roughStrength * Math.min(1, roughLeft / TURBULENCE_FADE_TICKS);
        rumble = 0;
        sway = 0;
        Player player = minecraft.player;
        SableClient.Ride ride = player != null ? SableClient.ride(player) : null;
        if (ride == null) {
            GROUND.forget();
            wasOnGround = true;
            return;
        }
        double speed = Math.hypot(ride.velocity().x, ride.velocity().z);
        boolean onGround = GROUND.onGround(ride);
        if (onGround && !wasOnGround) {
            thump = Math.min(MAX_THUMP, (float) lastSink * THUMP_PER_SINK);
            touchdown(player, thump / MAX_THUMP, speed);
        }
        if (onGround) {
            rumble = RUMBLE * (float) Math.min(1, speed / RUMBLE_SPEED);
        } else {
            sway = SWAY * (float) Math.min(1, speed / RUMBLE_SPEED);
        }
        wasOnGround = onGround;
        lastSink = Math.max(0, -ride.velocity().y);
    }

    public static void angles(ViewportEvent.ComputeCameraAngles event) {
        float partial = (float) event.getPartialTick();
        float dip = dip(partial);
        float shaken = blastTicks + partial;
        float heave = blastTicks < BLAST_TICKS ? blast * (float) Math.pow(1 - Math.min(1, shaken / BLAST_TICKS), BLAST_SETTLING) : 0;
        if (!SkylinersClientConfig.CAMERA_SHAKE.get() || rumble + thump + sway + rough + dip + heave + jolt <= 0.001F) {
            return;
        }
        float t = time + partial;
        float jitter = rumble * (RANDOM.nextFloat() * 2 - 1);
        float bump = rough * (Mth.sin(t * 0.9F) + 0.6F * Mth.sin(t * 2.3F + 1.1F));
        float pitch = jitter + thump * Mth.sin(t * 1.7F) + sway * Mth.sin(t * 0.05F) + bump + dip + jolt * Mth.sin(t * 2.9F);
        float roll = rumble * (RANDOM.nextFloat() * 2 - 1) * 0.6F + sway * Mth.sin(t * 0.037F + 1.3F) + rough * Mth.sin(t * 1.3F + 0.4F)
            + jolt * JOLT_ROLL * Mth.sin(t * 3.7F + 0.5F);
        event.setYaw(event.getYaw() + Mth.clamp(heave * swayed(BLAST_YAW, shaken), -BLAST_MOST, BLAST_MOST));
        event.setPitch(event.getPitch() + pitch + Mth.clamp(heave * swayed(BLAST_PITCH, shaken), -BLAST_MOST, BLAST_MOST));
        event.setRoll(event.getRoll() + roll + Mth.clamp(heave * swayed(BLAST_ROLL, shaken), -BLAST_MOST, BLAST_MOST));
    }

    private static float swayed(float[] axis, float t) {
        return Mth.sin(t * axis[2]) * axis[0] + Mth.sin(t * axis[3]) * axis[1];
    }

    private static float dip(float partial) {
        float t = Math.min(1, (pocketTicks + partial) / POCKET_TICKS);
        if (t >= 1) {
            return 0;
        }
        float shape = t < POCKET_DROP ? t / POCKET_DROP : (1 - t) / (1 - POCKET_DROP);
        return POCKET_DIP * pocket * shape * shape * (3 - 2 * shape);
    }
}
