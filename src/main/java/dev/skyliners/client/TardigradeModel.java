package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.Skyliners;
import dev.skyliners.entity.Tardigrade;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

public class TardigradeModel extends HierarchicalModel<Tardigrade> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "tardigrade"), "main");
    private static final int TEXTURE_WIDTH = 128;
    private static final int TEXTURE_HEIGHT = 128;
    private static final int FOLD_V = 80;
    private static final int CLAW_V = 112;
    private static final int LIP_U = 32;
    private static final int EYE_U = 48;
    private static final int SNOUT_U = 64;
    private static final int[][] SKIN = {{0, 0}, {60, 0}, {0, 30}, {60, 30}, {0, 52}, {60, 52}};
    private static final float[][] SEGMENTS = {{9, -8}, {8, 2.5F}, {8.5F, 12.5F}, {10, 20.5F}};
    private static final float[][][] ROUNDING = {
        {{16, 17, 10, -9}, {20, 11, 8, -4}, {11, 17, 8, -11}},
        {{18, 19, 10, -10}, {22, 12, 8, -4}, {12, 20, 8, -13}},
        {{17, 18, 9, -9.5F}, {21, 11, 8, -3.5F}, {11, 18, 8, -12}},
        {{14, 15, 7, -8}, {18, 9, 6, -3}, {9, 15, 6, -10}}};
    private static final float[][] LEGS = {{8.5F, -8, 0}, {9, 2.5F, 0}, {8.5F, 12.5F, 0}, {6.5F, 20, 0.6F}};
    private static final float HIPS = 14;
    private static final float STRIDE = 0.45F;
    private static final float STRIDE_RATE = 0.9F;
    private static final float SWAY = 0.05F;
    private static final float WRIGGLE = 0.14F;
    private static final float BOB = 0.12F;
    private static final float CHEW = 0.35F;
    private static final float[] TUN_ALONG = {5, 1.5F, -2, -6};
    private static final float TUN_DROP = 7.5F;
    private static final float TUN_FATTER = 0.08F;
    private static final float TUN_FLATTER = 0.15F;
    private static final float TUN_HEAD_IN = 9;
    private static final float SLEEP_DROP = 3.5F;
    private static final float SLEEP_LEG_FOLD = SLEEP_DROP / 10;
    private static final float SLEEP_HEAD_DROP = 1;
    private static final float SLEEP_HEAD_TIP = 0.25F;
    private static final float SLEEP_BREATH = 0.035F;
    private static final float SLEEP_BREATH_RATE = 0.06F;
    private static final int TUN_SHADE = 0xFFD6C2A8;
    private static final int SPORE_GLOW = 0xFFB0ECFF;
    private static final float GLOWS_FROM = 0.3F;
    private static final float GLOW_FLICKER = 0.3F;

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart lip;
    private final ModelPart lids;
    private final ModelPart[] segments = new ModelPart[SEGMENTS.length];
    private final ModelPart[] legs = new ModelPart[LEGS.length * 2];
    private float curl;
    private float sleep;
    private float charge;
    private float munch;
    private float wriggle;

    public TardigradeModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.lip = head.getChild("lip");
        this.lids = head.getChild("lids");
        for (int i = 0; i < segments.length; i++) {
            segments[i] = root.getChild("segment" + i);
        }
        for (int i = 0; i < legs.length; i++) {
            legs[i] = root.getChild("leg" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        for (int i = 0; i < SEGMENTS.length; i++) {
            root.addOrReplaceChild("segment" + i, segment(i), PartPose.offset(0, SEGMENTS[i][0], SEGMENTS[i][1]));
        }
        head(root);
        for (int i = 0; i < LEGS.length * 2; i++) {
            float[] leg = LEGS[i / 2];
            float side = i % 2 == 0 ? 1 : -1;
            root.addOrReplaceChild("leg" + i, leg(leg[2] > 0), PartPose.offsetAndRotation(side * leg[0], HIPS, leg[1], leg[2], 0, 0));
        }
        return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
    }

    private static CubeListBuilder segment(int index) {
        CubeListBuilder boxes = CubeListBuilder.create();
        for (int box = 0; box < 3; box++) {
            float[] size = ROUNDING[index][box];
            int[] patch = SKIN[(index + box) % SKIN.length];
            boxes.texOffs(patch[0], patch[1]).addBox(-size[0] / 2, size[3], -size[2] / 2, size[0], size[1], size[2]);
        }
        if (index > 0) {
            float[] main = ROUNDING[index][0];
            float length = main[2];
            boxes.texOffs(index * 32 - 32, FOLD_V).addBox(-main[0] / 2 + 1.5F, main[3] + 1.5F, -length / 2 - 1, main[0] - 3, main[1] - 2, 1.5F);
        }
        if (index == SEGMENTS.length - 1) {
            boxes.texOffs(96, FOLD_V).addBox(-5, -5, ROUNDING[index][0][2] / 2, 10, 10, 0.5F);
        }
        return boxes;
    }

    private static void head(PartDefinition root) {
        CubeListBuilder boxes = CubeListBuilder.create()
            .texOffs(SKIN[1][0], SKIN[1][1]).addBox(-7, -6, -9, 14, 12, 9)
            .texOffs(SKIN[3][0], SKIN[3][1]).addBox(-8, -3, -8, 16, 8, 7)
            .texOffs(SKIN[5][0], SKIN[5][1]).addBox(-5, -8, -8, 10, 13, 7)
            .texOffs(SNOUT_U, CLAW_V).addBox(-3.5F, -1.5F, -12, 7, 6, 3)
            .texOffs(EYE_U, CLAW_V).addBox(2.5F, -5, -9.5F, 1, 1, 1)
            .texOffs(EYE_U, CLAW_V).addBox(-3.5F, -5, -9.5F, 1, 1, 1);
        PartDefinition head = root.addOrReplaceChild("head", boxes, PartPose.offset(0, 11, -12.5F));
        head.addOrReplaceChild("lip", CubeListBuilder.create().texOffs(LIP_U, CLAW_V).addBox(-2.5F, -2, -0.5F, 5, 4, 1), PartPose.offset(0, 1.5F, -12));
        head.addOrReplaceChild("lids", CubeListBuilder.create()
            .texOffs(SKIN[1][0], SKIN[1][1]).addBox(2.3F, -5.2F, -9.7F, 1.4F, 1.4F, 0.3F)
            .texOffs(SKIN[1][0], SKIN[1][1]).addBox(-3.7F, -5.2F, -9.7F, 1.4F, 1.4F, 0.3F), PartPose.ZERO);
    }

    private static CubeListBuilder leg(boolean back) {
        float claws = back ? 2.5F : -4.5F;
        return CubeListBuilder.create()
            .texOffs(SKIN[4][0], SKIN[4][1]).addBox(-3, 0, -3, 6, 6, 6)
            .texOffs(SKIN[2][0], SKIN[2][1]).addBox(-2.5F, 6, -2.5F, 5, 4, 5)
            .texOffs(0, CLAW_V).addBox(-1.75F, 9, claws, 1, 1, 2)
            .texOffs(0, CLAW_V).addBox(0.75F, 9, claws, 1, 1, 2);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(Tardigrade creature, float limbSwing, float limbSwingAmount, float partialTick) {
        float curling = creature.curl(partialTick);
        curl = curling * curling * (3 - 2 * curling);
        float settling = creature.sleep(partialTick);
        sleep = settling * settling * (3 - 2 * settling) * (1 - curl);
        munch = creature.munchShown(partialTick);
        charge = creature.charge(partialTick);
        wriggle = creature.wiggleShown(partialTick);
    }

    @Override
    public void setupAnim(Tardigrade creature, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(TardigradeModel::reset);
        float size = creature.getScale();
        float stride = limbSwing / size;
        float striding = limbSwingAmount / Mth.sqrt(size);
        float open = 1 - curl;
        for (int i = 0; i < segments.length; i++) {
            ModelPart segment = segments[i];
            float sway = SWAY * striding * Mth.sin(stride * STRIDE_RATE / 2 + i * 0.9F)
                + WRIGGLE * wriggle * Mth.sin(ageInTicks * 0.9F + i * 1.3F);
            segment.yRot = sway * open;
            segment.z += TUN_ALONG[i] * curl;
            segment.y += TUN_DROP * curl;
            segment.xScale = 1 + TUN_FATTER * curl;
            segment.zScale = segment.xScale;
            segment.yScale = 1 - TUN_FLATTER * curl + 0.01F * Mth.sin(ageInTicks * 0.08F) + SLEEP_BREATH * sleep * Mth.sin(ageInTicks * SLEEP_BREATH_RATE);
            segment.y += SLEEP_DROP * sleep;
        }
        for (int i = 0; i < legs.length; i++) {
            ModelPart leg = legs[i];
            float phase = stride * STRIDE_RATE + (i / 2) * Mth.HALF_PI + (i % 2) * Mth.PI;
            leg.xRot += STRIDE * striding * Mth.sin(phase);
            leg.y -= Math.max(0, Mth.cos(phase)) * striding + TUN_DROP * 0.5F * curl;
            leg.yScale = open * (1 - SLEEP_LEG_FOLD * sleep);
            leg.y += SLEEP_DROP * sleep;
            leg.visible = curl < 0.98F;
        }
        float chew = munch > 0 ? Math.abs(Mth.sin(ageInTicks * 1.1F)) : 0;
        float awake = open * (1 - sleep);
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD * awake;
        head.xRot = (headPitch * Mth.DEG_TO_RAD + BOB * munch * Mth.sin(ageInTicks * 1.1F)) * awake + SLEEP_HEAD_TIP * sleep;
        head.y += (SLEEP_DROP + SLEEP_HEAD_DROP) * sleep;
        head.z += TUN_HEAD_IN * curl + TUN_ALONG[0] * curl;
        head.y += TUN_DROP * curl;
        head.xScale = 1 - 0.4F * curl;
        head.yScale = head.xScale;
        head.zScale = head.xScale;
        head.visible = curl < 0.98F;
        lip.xScale = 1 + CHEW * munch * chew;
        lip.yScale = lip.xScale;
        lids.visible = sleep > 0.5F;
    }

    private static void reset(ModelPart part) {
        part.resetPose();
        part.xScale = 1;
        part.yScale = 1;
        part.zScale = 1;
        part.visible = true;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        int shade = FastColor.ARGB32.lerp(curl, 0xFFFFFFFF, TUN_SHADE);
        float flicker = charge * (1 - GLOW_FLICKER + GLOW_FLICKER * (float) Math.random());
        shade = FastColor.ARGB32.lerp(flicker, shade, SPORE_GLOW);
        int light = charge > GLOWS_FROM ? LightTexture.FULL_BRIGHT : packedLight;
        root.render(poseStack, buffer, light, packedOverlay, FastColor.ARGB32.multiply(color, shade));
    }
}
