package dev.skyliners.block;

import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;

public final class Shop implements Merchant {
    private static final int UNLIMITED = Integer.MAX_VALUE;
    private static final double REACH_SLACK = 4.0;
    private static final long NEVER = -1_000_000;

    private final ServerLevel level;
    private final BlockPos stand;
    private final Block block;
    private final Shopfront front;
    private final MerchantOffers offers = new MerchantOffers();
    @Nullable
    private Player shopper;
    private long rang = NEVER;

    record Shopfront(Component title, List<Trade> stock, Supplier<SoundEvent> opening, Supplier<SoundEvent> sale, int saleQuiet, Sale sold) {
    }

    record Trade(int emeralds, Supplier<? extends ItemLike> item, int count) {
    }

    @FunctionalInterface
    interface Sale {
        boolean made(ServerLevel level, BlockPos stand, @Nullable ServerPlayer shopper);
    }

    private Shop(ServerLevel level, BlockPos stand, Shopfront front, Player shopper) {
        this.level = level;
        this.stand = stand;
        this.block = level.getBlockState(stand).getBlock();
        this.front = front;
        this.shopper = shopper;
        for (Trade trade : front.stock()) {
            offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, trade.emeralds()), new ItemStack(trade.item().get(), trade.count()), UNLIMITED, 0, 0));
        }
    }

    static void open(ServerPlayer player, ServerLevel level, BlockPos stand, Shopfront front) {
        Shop shop = new Shop(level, stand, front, player);
        player.openMenu(new SimpleMenuProvider((id, inventory, opener) -> new ShopMenu(id, inventory, shop), front.title()))
            .ifPresent(id -> player.sendMerchantOffers(id, shop.offers, 0, 0, false, false));
        level.playSound(null, stand, front.opening().get(), SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    boolean openTo(Player player) {
        return level.getBlockState(stand).is(block) && player.canInteractWithBlock(stand, REACH_SLACK);
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        shopper = player;
    }

    @Nullable
    @Override
    public Player getTradingPlayer() {
        return shopper;
    }

    @Override
    public MerchantOffers getOffers() {
        return offers;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        long now = level.getGameTime();
        if (now - rang < front.saleQuiet()) {
            return;
        }
        rang = now;
        if (front.sold().made(level, stand, shopper instanceof ServerPlayer player ? player : null)) {
            level.playSound(null, stand, getNotifyTradeSound(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {
    }

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return front.sale().get();
    }

    @Override
    public boolean isClientSide() {
        return false;
    }
}
