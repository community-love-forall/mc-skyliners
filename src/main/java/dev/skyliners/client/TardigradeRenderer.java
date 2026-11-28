package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.skyliners.Skyliners;
import dev.skyliners.entity.Tardigrade;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class TardigradeRenderer extends MobRenderer<Tardigrade, TardigradeModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/entity/tardigrade.png");
    private static final double SMALL_UNDER = 1;
    private static final ResourceLocation SMALL_TEXTURE =
        ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/entity/tardigrade_small.png");
    private static final float SCALE = 2.0F;
    private static final float SHADOW = 1.8F;
    private static final float SWELLING = 0.3F;
    private static final float THINNER = 0.7F;
    private static final float LONGER = 5.0F;

    public TardigradeRenderer(EntityRendererProvider.Context context) {
        super(context, new TardigradeModel(context.bakeLayer(TardigradeModel.LAYER)), SHADOW);
    }

    @Override
    protected void scale(Tardigrade creature, PoseStack poseStack, float partialTick) {
        float size = SCALE * (1 + SWELLING * creature.swell(partialTick));
        float stretch = creature.stretch(partialTick) * creature.stretch(partialTick);
        float across = size * (1 - THINNER * stretch);
        poseStack.scale(across, across, size * (1 + LONGER * stretch));
    }

    @Override
    public ResourceLocation getTextureLocation(Tardigrade creature) {
        return creature.getScale() < SMALL_UNDER ? SMALL_TEXTURE : TEXTURE;
    }
}
