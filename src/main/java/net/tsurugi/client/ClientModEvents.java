package net.tsurugi.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.tsurugi.TsurugiMod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = TsurugiMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    public static final KeyMapping BOOST = new KeyMapping("key.tsurugi.boost",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.tsurugi");
    public static final KeyMapping TOGGLE = new KeyMapping("key.tsurugi.toggle",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.tsurugi");
    public static final KeyMapping ESP = new KeyMapping("key.tsurugi.esp",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.tsurugi");

    public static final KeyMapping CANNON = new KeyMapping("key.tsurugi.cannon",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, "key.categories.tsurugi");

    public static final KeyMapping STORAGE = new KeyMapping("key.tsurugi.storage",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.tsurugi");

    private ClientModEvents() {}

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent e) {
        e.register(BOOST);
        e.register(TOGGLE);
        e.register(ESP);
        e.register(CANNON);
        e.register(STORAGE);
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(BoosterLayer.LAYER, BoosterLayer::createLayer);
        e.registerLayerDefinition(ArmCannonLayer.LAYER, ArmCannonLayer::createLayer);
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers e) {
        for (var skin : e.getSkins()) {
            EntityRenderer<? extends Player> renderer = e.getSkin(skin);
            if (renderer instanceof PlayerRenderer pr) {
                pr.addLayer(new BoosterLayer(pr, e.getEntityModels().bakeLayer(BoosterLayer.LAYER)));
                pr.addLayer(new ArmCannonLayer(pr, e.getEntityModels().bakeLayer(ArmCannonLayer.LAYER)));
            }
        }
    }
}
