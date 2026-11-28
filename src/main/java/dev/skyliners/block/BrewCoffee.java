package dev.skyliners.block;

import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record BrewCoffee(BlockPos pos, CoffeeDrink drink) implements CustomPacketPayload {
    public static final Type<BrewCoffee> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "brew_coffee"));
    public static final StreamCodec<FriendlyByteBuf, BrewCoffee> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, BrewCoffee::pos,
        NeoForgeStreamCodecs.enumCodec(CoffeeDrink.class), BrewCoffee::drink,
        BrewCoffee::new
    );

    @Override
    public Type<BrewCoffee> type() {
        return TYPE;
    }

    public static void handle(BrewCoffee payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos pos = payload.pos();
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof CoffeeMachineBlockEntity machine) || !machine.canBeUsedBy(player)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (state.is(SkylinersRegistry.COFFEE_MACHINE.get()) && state.getValue(CoffeeMachineBlock.BREW) == CoffeeMachineBlock.Brew.READY) {
            CoffeeMachineBlock.brew(level, pos, state, payload.drink());
        }
    }
}
