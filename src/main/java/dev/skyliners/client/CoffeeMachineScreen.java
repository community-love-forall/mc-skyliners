package dev.skyliners.client;

import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.BrewCoffee;
import dev.skyliners.block.CoffeeDrink;
import dev.skyliners.block.CoffeeMachineBlock;
import dev.skyliners.block.CoffeeMachineBlockEntity;
import dev.skyliners.client.PanelArt.CloseButton;
import dev.skyliners.client.PanelArt.Icon;
import dev.skyliners.client.PanelArt.Look;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

public class CoffeeMachineScreen extends Screen {
    private static final int WIDTH = 348;
    private static final int HEIGHT = 138;
    private static final int PADDING = 8;
    private static final int CONTENT = WIDTH - 2 * (PanelArt.BORDER + PADDING);
    private static final int DRINKS_Y = PanelArt.BORDER + PanelArt.TITLE_HEIGHT + 1 + PADDING;
    private static final int DRINK_HEIGHT = HEIGHT - DRINKS_Y - PanelArt.BORDER - PADDING;
    private static final int DRINK_GAP = 6;
    private static final int CLOSE_INSET = 3;
    private static final int STATE_GAP = 6;
    private static final int LAMP_GAP = 7;
    private static final float LAMP_LOW = 0.7F;
    private static final float LAMP_PERIOD = 2000;

    private static final Icon TITLE_ICON = Icon.of("coffee_machine/steaming_cup");
    private static final Component READY = Component.translatable("screen.skyliners.coffee_machine.ready");

    private final BlockPos pos;
    private int left;
    private int top;

    private CoffeeMachineScreen(BlockPos pos) {
        super(Component.translatable("screen.skyliners.coffee_machine.title"));
        this.pos = pos;
    }

    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new CoffeeMachineScreen(pos));
    }

    private static Icon picture(CoffeeDrink drink) {
        return new Icon(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/item/" + drink.getSerializedName() + ".png"));
    }

    private static int colour(CoffeeDrink drink) {
        return switch (drink) {
            case ESPRESSO -> PanelArt.AMBER;
            case CAPPUCCINO -> PanelArt.CYAN;
            case MOCHA -> PanelArt.RED;
            case BABYCINO -> PanelArt.MAGENTA;
        };
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        CoffeeDrink[] drinks = CoffeeDrink.values();
        int buttonWidth = (CONTENT - (drinks.length - 1) * DRINK_GAP) / drinks.length;
        int x = left + PanelArt.BORDER + PADDING;
        for (CoffeeDrink drink : drinks) {
            addRenderableWidget(new DrinkButton(x, top + DRINKS_Y, buttonWidth, DRINK_HEIGHT, drink));
            x += buttonWidth + DRINK_GAP;
        }
        int closeX = left + WIDTH - PanelArt.BORDER - CLOSE_INSET - CloseButton.SIZE;
        addRenderableWidget(new CloseButton(closeX, top + PanelArt.BORDER + CLOSE_INSET, this::onClose));
    }

    @Override
    public void tick() {
        Level level = minecraft != null ? minecraft.level : null;
        LocalPlayer player = minecraft != null ? minecraft.player : null;
        BlockState state = level != null ? level.getBlockState(pos) : null;
        boolean ready = state != null && state.is(SkylinersRegistry.COFFEE_MACHINE.get()) && state.getValue(CoffeeMachineBlock.BREW) == CoffeeMachineBlock.Brew.READY;
        if (!ready || player == null || !(level.getBlockEntity(pos) instanceof CoffeeMachineBlockEntity machine) || !machine.canBeUsedBy(player)) {
            onClose();
        }
    }

    private void order(CoffeeDrink drink) {
        PacketDistributor.sendToServer(new BrewCoffee(pos, drink));
        onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(graphics);
        PanelArt.drawFrame(graphics, left, top, left + WIDTH, top + HEIGHT);
        PanelArt.drawTitleBar(graphics, font, TITLE_ICON, title, left, top, left + WIDTH);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int stateX = left + WIDTH - PanelArt.BORDER - CLOSE_INSET - CloseButton.SIZE - STATE_GAP - font.width(READY);
        int titleMiddle = top + PanelArt.BORDER + PanelArt.TITLE_HEIGHT / 2;
        graphics.drawString(font, READY, stateX, titleMiddle - PanelArt.GLYPH_HEIGHT / 2, PanelArt.GREEN, false);
        PanelArt.drawLamp(graphics, stateX - LAMP_GAP, titleMiddle, PanelArt.GREEN, Mth.lerp(PanelArt.pulse(LAMP_PERIOD), LAMP_LOW, 1F));
    }

    private final class DrinkButton extends PanelArt.PanelButton {
        private static final int MARGIN = 6;
        private final CoffeeDrink drink;
        private final Icon picture;

        DrinkButton(int x, int y, int width, int height, CoffeeDrink drink) {
            super(x, y, width, height, Component.translatable("item.skyliners." + drink.getSerializedName()));
            this.drink = drink;
            this.picture = picture(drink);
        }

        @Override
        public void onPress() {
            order(drink);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            Look look = look();
            PanelArt.drawTile(graphics, getX(), getY(), getRight(), getBottom(), colour(drink), look, false);
            Font font = Minecraft.getInstance().font;
            int scale = Math.max(1, Math.min(width - 2 * MARGIN, height - 3 * MARGIN - PanelArt.GLYPH_HEIGHT) / Icon.SIZE);
            int size = Icon.SIZE * scale;
            int sink = look == Look.PRESSED ? 1 : 0;
            picture.draw(graphics, getX() + (width - size) / 2, getY() + MARGIN + sink, scale, active);
            int nameY = getBottom() - MARGIN - PanelArt.GLYPH_HEIGHT + sink;
            graphics.drawCenteredString(font, getMessage(), getX() + width / 2, nameY, active ? PanelArt.WHITE : PanelArt.OFF);
        }
    }
}
