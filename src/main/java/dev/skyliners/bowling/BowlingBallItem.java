package dev.skyliners.bowling;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class BowlingBallItem extends Item {
    private static final float ROLL_VOLUME = 0.9F;
    private static final float ROLL_PITCH = 1.0F;
    private static final float GENTLE_PITCH = 0.85F;

    public BowlingBallItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            level.addFreshEntity(BowlingBall.bowled(level, player));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SkylinersRegistry.BOWLING_ROLL.get(), SoundSource.PLAYERS,
                ROLL_VOLUME, player.isShiftKeyDown() ? GENTLE_PITCH : ROLL_PITCH);
        }
        stack.consume(1, player);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
