package dev.skyliners.client;

import dev.skyliners.Skyliners;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.dynamicbuffer.DynamicBufferType;
import foundry.veil.api.client.render.framebuffer.FramebufferAttachmentDefinition;
import foundry.veil.api.client.render.framebuffer.FramebufferDefinition;
import foundry.veil.api.client.render.framebuffer.FramebufferManager;
import foundry.veil.api.client.render.framebuffer.VeilFramebuffers;
import foundry.veil.api.client.render.light.data.AreaLightData;
import foundry.veil.api.client.render.light.renderer.LightRenderHandle;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.joml.Matrix3f;
import org.joml.Vector3dc;
import org.joml.Vector3f;

public final class VeilLights {
    static final boolean USABLE = ModList.get().isLoaded("veil") && !ModList.get().isLoaded("iris") && !ModList.get().isLoaded("oculus");
    private static final int SETTLE_TICKS = 200;

    private VeilLights() {
    }

    static boolean settled(Minecraft minecraft) {
        return minecraft.player != null && minecraft.player.tickCount >= SETTLE_TICKS;
    }

    public static void frame(RenderFrameEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (USABLE && minecraft.level != null && minecraft.getMainRenderTarget().isStencilEnabled()) {
            Veil.matchLightDepth();
        }
    }

    static Object add(double halfLength, double halfWidth, float angle) {
        return Veil.add(halfLength, halfWidth, angle);
    }

    static void shine(Object light, float reach, float red, float green, float blue, float brightness) {
        Veil.shine(light, reach, red, green, blue, brightness);
    }

    static void place(Object light, Vector3dc middle, Vector3dc along, Vector3dc out) {
        Veil.place(light, middle, along, out);
    }

    static void remove(Object light) {
        Veil.remove(light);
    }

    static final class Buffers {
        private static final long RELEASE_AFTER = 10_000;

        private final ResourceLocation name;
        private long litAt;
        private boolean holding;

        Buffers(String name) {
            this.name = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, name);
        }

        void keep(boolean lit, long now) {
            if (lit) {
                litAt = now;
                if (!holding) {
                    Veil.hold(name);
                    holding = true;
                }
            } else if (holding && now - litAt > RELEASE_AFTER) {
                release();
            }
        }

        boolean held() {
            return holding;
        }

        void release() {
            if (holding) {
                holding = false;
                Veil.release(name);
            }
        }
    }

    private static final class Veil {
        private static final Vector3f X = new Vector3f();
        private static final Vector3f Y = new Vector3f();
        private static final Vector3f Z = new Vector3f();
        private static final Matrix3f TURN = new Matrix3f();
        private static final FramebufferAttachmentDefinition.Format STENCIL_DEPTH = FramebufferAttachmentDefinition.Format.DEPTH32F_STENCIL8;

        private Veil() {
        }

        static void matchLightDepth() {
            FramebufferManager framebuffers = VeilRenderSystem.renderer().getFramebufferManager();
            FramebufferDefinition light = framebuffers.getFramebufferDefinition(VeilFramebuffers.LIGHT);
            FramebufferAttachmentDefinition depth = light == null ? null : light.depthBuffer();
            if (depth != null && depth.format() != STENCIL_DEPTH) {
                FramebufferAttachmentDefinition matched = new FramebufferAttachmentDefinition(depth.type(), STENCIL_DEPTH, true, depth.filter(),
                    depth.levels(), depth.name());
                framebuffers.setDefinition(VeilFramebuffers.LIGHT,
                    new FramebufferDefinition(light.width(), light.height(), light.colorBuffers(), matched, light.autoClear()));
            }
        }

        static Object add(double halfLength, double halfWidth, float angle) {
            AreaLightData light = new AreaLightData().setSize(halfLength, halfWidth).setAngle(angle).setBrightness(0);
            return VeilRenderSystem.renderer().getLightRenderer().addLight(light);
        }

        static void shine(Object handle, float reach, float red, float green, float blue, float brightness) {
            data(handle).setDistance(reach).setColor(red, green, blue).setBrightness(brightness);
        }

        static void place(Object handle, Vector3dc middle, Vector3dc along, Vector3dc out) {
            AreaLightData light = data(handle);
            X.set(along);
            Z.set(out);
            Z.cross(X, Y);
            light.getOrientationMutable().setFromNormalized(TURN.set(X, Y, Z)).conjugate();
            light.getPositionMutable().set(middle);
        }

        static void remove(Object handle) {
            ((LightRenderHandle<?>) handle).free();
        }

        static void hold(ResourceLocation name) {
            VeilRenderSystem.renderer().enableBuffers(name, DynamicBufferType.ALBEDO, DynamicBufferType.NORMAL);
        }

        static void release(ResourceLocation name) {
            VeilRenderSystem.renderer().disableBuffers(name);
        }

        @SuppressWarnings("unchecked")
        private static AreaLightData data(Object handle) {
            return ((LightRenderHandle<AreaLightData>) handle).getLightData();
        }
    }
}
