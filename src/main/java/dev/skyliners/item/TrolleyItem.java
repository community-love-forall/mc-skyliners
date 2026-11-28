package dev.skyliners.item;

import dev.skyliners.entity.Trolley;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class TrolleyItem extends Item {
    public TrolleyItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getClickedFace() != Direction.UP) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        if (!level.isClientSide) {
            BlockPos floor = context.getClickedPos();
            Player player = context.getPlayer();
            float yaw = player == null ? context.getRotation() : Trolley.yaw(Trolley.across(level, floor, player.getLookAngle()));
            level.addFreshEntity(Trolley.at(level, Vec3.atBottomCenterOf(floor.above()), yaw));
            context.getItemInHand().consume(1, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
