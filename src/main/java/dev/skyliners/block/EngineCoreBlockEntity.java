package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class EngineCoreBlockEntity extends BlockEntity {
    public static Consumer<EngineCoreBlockEntity> clientTicker = engine -> { };
    private static final float SPOOL_RATE = 0.012F;
    private static final float IRIS_RATE = 0.05F;
    private static final float STOPPED = 0.01F;
    private static final float FAN_SPEED = 0.2F;
    private static final float FULL_TURN = (float) (2 * Math.PI);

    private float spool;
    private float iris;
    private float lastIris;
    private float fan;
    private float lastFan;
    @Nullable
    private Intake intake;

    public record Intake(float ahead, float starboard, float up, float radius, float mouth) {
        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putFloat("Ahead", ahead);
            tag.putFloat("Starboard", starboard);
            tag.putFloat("Up", up);
            tag.putFloat("Radius", radius);
            tag.putFloat("Mouth", mouth);
            return tag;
        }

        static Intake load(CompoundTag tag) {
            return new Intake(
                tag.getFloat("Ahead"), tag.getFloat("Starboard"), tag.getFloat("Up"), tag.getFloat("Radius"), tag.getFloat("Mouth")
            );
        }
    }

    public EngineCoreBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.ENGINE_CORE_ENTITY.get(), pos, state);
    }

    public float spool() {
        return spool;
    }

    public float iris(float partialTick) {
        return Mth.lerp(partialTick, lastIris, iris);
    }

    public float fan(float partialTick) {
        return Mth.lerp(partialTick, lastFan, fan);
    }

    @Nullable
    public Intake intake() {
        return intake;
    }

    public void configure(Intake intake) {
        this.intake = intake;
        setChanged();
    }

    static void clientTick(EngineCoreBlockEntity engine) {
        int power = engine.getBlockState().getValue(ThrustRelayBlock.POWER);
        engine.spool += Math.clamp(power / 15F - engine.spool, -SPOOL_RATE, SPOOL_RATE);
        boolean running = power > 0 || engine.spool > STOPPED;
        engine.lastIris = engine.iris;
        engine.iris = Math.clamp(engine.iris + (running ? IRIS_RATE : -IRIS_RATE), 0F, 1F);
        engine.lastFan = engine.fan;
        engine.fan += engine.spool * FAN_SPEED;
        if (engine.fan > FULL_TURN) {
            engine.fan -= FULL_TURN;
            engine.lastFan -= FULL_TURN;
        }
        clientTicker.accept(engine);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (intake != null) {
            tag.put("Intake", intake.save());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        intake = tag.contains("Intake", Tag.TAG_COMPOUND) ? Intake.load(tag.getCompound("Intake")) : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
