package dev.skyliners.item;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.RoverBayBlockEntity;
import dev.skyliners.entity.Rover;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class RoverRemoteItem extends Item {
    private static final float PAIRED_VOLUME = 0.6F;
    private static final float PAIRED_PITCH = 1.8F;
    private static final float NO_ANSWER_VOLUME = 0.8F;
    private static final float NO_ANSWER_PITCH = 0.5F;

    public static Consumer<UUID> clientUse = rover -> { };

    public RoverRemoteItem(Properties properties) {
        super(properties);
    }

    @Nullable
    public static UUID pairing(ItemStack stack) {
        return stack.get(SkylinersRegistry.ROVER_PAIRING.get());
    }

    public static ItemStack pairedWith(Rover rover) {
        ItemStack remote = new ItemStack(SkylinersRegistry.ROVER_REMOTE.get());
        remote.set(SkylinersRegistry.ROVER_PAIRING.get(), rover.getUUID());
        return remote;
    }

    public static void pair(ItemStack remote, Rover rover, ServerPlayer player) {
        remote.set(SkylinersRegistry.ROVER_PAIRING.get(), rover.getUUID());
        player.displayClientMessage(Component.translatable("message.skyliners.rover.paired"), true);
        player.serverLevel().playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS,
            PAIRED_VOLUME, PAIRED_PITCH);
    }

    public static boolean carries(Player player, UUID rover) {
        for (ItemStack stack : player.getInventory().items) {
            if (paired(stack, rover)) {
                return true;
            }
        }
        return paired(player.getOffhandItem(), rover);
    }

    public static boolean inHand(Player player, UUID rover) {
        return paired(player.getMainHandItem(), rover) || paired(player.getOffhandItem(), rover);
    }

    private static boolean paired(ItemStack stack, UUID rover) {
        return stack.is(SkylinersRegistry.ROVER_REMOTE.get()) && rover.equals(pairing(stack));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        UUID paired = pairing(stack);
        if (level.isClientSide) {
            if (paired != null && !player.isShiftKeyDown()) {
                clientUse.accept(paired);
            }
            return InteractionResultHolder.success(stack);
        }
        if (!(player instanceof ServerPlayer server)) {
            return InteractionResultHolder.pass(stack);
        }
        if (paired == null) {
            RoverBayBlockEntity.answer(server, "unpaired");
            return InteractionResultHolder.success(stack);
        }
        Rover rover = Rover.find(level, paired);
        if (rover == null || !rover.withinReach(server)) {
            server.displayClientMessage(Component.translatable("message.skyliners.rover.no_answer"), true);
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS,
                NO_ANSWER_VOLUME, NO_ANSWER_PITCH);
        } else if (player.isShiftKeyDown()) {
            callHome(server, rover);
        } else if (rover.state() == Rover.State.STOWED && level.getBlockEntity(rover.bay()) instanceof RoverBayBlockEntity bay) {
            bay.deploy((ServerLevel) level, server);
        }
        return InteractionResultHolder.success(stack);
    }

    private static void callHome(ServerPlayer player, Rover rover) {
        String said = switch (rover.state()) {
            case OUT -> "coming_home";
            case STOWED -> "already_home";
            default -> "busy";
        };
        rover.comeHome(false);
        RoverBayBlockEntity.answer(player, said);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String line = pairing(stack) == null ? "item.skyliners.rover_remote.unpaired" : "item.skyliners.rover_remote.paired";
        tooltip.add(Component.translatable(line).withStyle(ChatFormatting.GRAY));
    }
}
