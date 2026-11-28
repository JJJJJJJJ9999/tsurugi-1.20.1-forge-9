package net.tsurugi.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.ScreenEvent;
import net.tsurugi.net.Network;
import net.tsurugi.TsurugiMod;
import net.tsurugi.net.Packets;
import net.tsurugi.suit.TsurugiSuit;

/**
 * "Tsurugi Storage" button on the survival inventory screen. It is only shown (and clickable) while the
 * armour is worn, and follows the panel when the recipe book shifts it sideways.
 */
@Mod.EventBusSubscriber(modid = TsurugiMod.MOD_ID, value = Dist.CLIENT)
public final class StorageButton {
    private static final int W = 88;
    private static final int H = 20;

    private static Button button;
    private static Screen owner;

    private StorageButton() {}

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post e) {
        if (!(e.getScreen() instanceof InventoryScreen screen)) return;
        button = Button.builder(Component.translatable("gui.tsurugi.storage"),
                        b -> Network.CHANNEL.sendToServer(new Packets.OpenStorage()))
                .bounds(0, 0, W, H).build();
        owner = screen;
        place(screen);
        e.addListener(button);
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Pre e) {
        if (button == null || e.getScreen() != owner || !(e.getScreen() instanceof InventoryScreen screen)) return;
        place(screen);
    }

    @SubscribeEvent
    public static void onClose(ScreenEvent.Closing e) {
        if (e.getScreen() == owner) {
            button = null;
            owner = null;
        }
    }

    /** Above the top-right corner of the inventory panel (clear of the potion-effect list and the recipe book). */
    private static void place(InventoryScreen screen) {
        var mc = Minecraft.getInstance();
        boolean suited = mc.player != null && TsurugiSuit.isPiloting(mc.player);
        button.visible = suited;
        button.active = suited;
        button.setX(screen.getGuiLeft() + 176 - W);
        button.setY(Math.max(2, screen.getGuiTop() - H - 2));
    }
}
