package net.tsurugi.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.tsurugi.TsurugiMod;
import net.tsurugi.item.TsurugiBladeItem;
import net.tsurugi.net.Network;
import net.tsurugi.net.Packets;
import net.tsurugi.suit.ThreatScanner;
import net.tsurugi.suit.TsurugiSuit;

@Mod.EventBusSubscriber(modid = TsurugiMod.MOD_ID, value = Dist.CLIENT)
public final class ClientEvents {
    private static final int HISTORY = 6;
    private static final float[] YAWS = new float[HISTORY];
    private static final float[] PITCHES = new float[HISTORY];
    private static int histIdx = 0;

    private static boolean lastBoost = false;
    private static int boostResend = 0;
    private static boolean lastCannon = false;
    private static int cannonResend = 0;

    private ClientEvents() {}

    // ------------------------------------------------------------------ per-tick

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) {
            ClientThreats.clear();
            LocateSuggest.clear();
            return;
        }

        // remember recent mouse movement so a click can be turned into a swing direction
        YAWS[histIdx] = p.getYRot();
        PITCHES[histIdx] = p.getXRot();
        histIdx = (histIdx + 1) % HISTORY;

        while (ClientModEvents.TOGGLE.consumeClick()) {
            Network.CHANNEL.sendToServer(new Packets.Toggle());
        }
        while (ClientModEvents.ESP.consumeClick()) {
            ClientThreats.through = !ClientThreats.through;
            p.displayClientMessage(Component.translatable(
                    ClientThreats.through ? "msg.tsurugi.esp_on" : "msg.tsurugi.esp_off"), true);
        }

        while (ClientModEvents.STORAGE.consumeClick()) {
            if (TsurugiSuit.isPiloting(p)) Network.CHANNEL.sendToServer(new Packets.OpenStorage());
        }

        boolean want = ClientModEvents.BOOST.isDown() && mc.screen == null
                && TsurugiSuit.isPiloting(p) && TsurugiSuit.hasPower(p);
        if (want) {
            thrust(p);
        }
        BoosterParticles.tick(mc, want);
        if (want != lastBoost) {
            lastBoost = want;
            boostResend = 0;
            Network.CHANNEL.sendToServer(new Packets.Boost(want));
        } else if (want && ++boostResend >= 3) {
            boostResend = 0;
            Network.CHANNEL.sendToServer(new Packets.Boost(true));
        }

        boolean fire = ClientModEvents.CANNON.isDown() && mc.screen == null
                && TsurugiSuit.isPiloting(p) && TsurugiSuit.hasPower(p);
        if (fire != lastCannon) {
            lastCannon = fire;
            cannonResend = 0;
            Network.CHANNEL.sendToServer(new Packets.Cannon(fire));
        } else if (fire && ++cannonResend >= 3) {
            cannonResend = 0;
            Network.CHANNEL.sendToServer(new Packets.Cannon(true));
        }
    }

    /** Jet thrust. Glide: firework-style acceleration. Ground: launch. Air: steered jet with partial lift. */
    private static void thrust(LocalPlayer p) {
        // R puts the suit into flight (elytra state) as soon as it is airborne
        if (!p.isFallFlying() && !p.onGround() && p.tryToStartFallFlying()) {
            p.connection.send(new ServerboundPlayerCommandPacket(p,
                    ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
        }
        Vec3 look = p.getLookAngle();
        Vec3 v = p.getDeltaMovement();
        if (p.isFallFlying()) {
            v = v.add(look.x * 0.1 + (look.x * 1.7 - v.x) * 0.5,
                    look.y * 0.1 + (look.y * 1.7 - v.y) * 0.5,
                    look.z * 0.1 + (look.z * 1.7 - v.z) * 0.5);
        } else if (p.onGround()) {
            v = v.add(look.x * 0.3, 0.9, look.z * 0.3);
        } else {
            v = v.add(look.scale(0.14)).add(0, 0.05, 0);
            double max = 1.4;
            if (v.length() > max) v = v.scale(max / v.length());
        }
        p.setDeltaMovement(v);
        p.fallDistance = 0;
    }

    // ------------------------------------------------------------------ slash input

    @SubscribeEvent
    public static void onAttackInput(InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isAttack()) return;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        var held = p.getMainHandItem();
        if (!(held.getItem() instanceof TsurugiBladeItem) || !TsurugiSuit.isPiloting(p)
                || !TsurugiSuit.hasPower(p)) {
            return; // out of power / not suited: behave like a normal heavy sword
        }
        e.setCanceled(true);
        e.setSwingHand(false);
        if (p.getCooldowns().isOnCooldown(held.getItem())) return;
        p.swing(InteractionHand.MAIN_HAND);
        Network.CHANNEL.sendToServer(new Packets.Slash(swingAngle(p)));
    }

    /** Direction of the mouse flick over the last few ticks: 0 = horizontal, 90 = vertical, else diagonal. */
    private static int swingAngle(LocalPlayer p) {
        float dYaw = Mth.wrapDegrees(p.getYRot() - YAWS[histIdx]);
        float dPitch = p.getXRot() - PITCHES[histIdx];
        float sx = dYaw;
        float sy = -dPitch; // mouse up = looking up = positive
        if (Math.hypot(sx, sy) < 2.0) {
            return 135; // no flick: classic diagonal downward cut
        }
        return (int) Math.round(Math.toDegrees(Math.atan2(sy, sx)));
    }

    // ------------------------------------------------------------------ threat outlines

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        ThreatOverlay.capture(e.getCamera(), e.getPartialTick());
    }

    /** Outlines are drawn on the HUD layer (screen space), so they always overlay walls. */
    @SubscribeEvent
    public static void onGuiPre(RenderGuiEvent.Pre e) {
        ThreatOverlay.draw(e.getGuiGraphics());
    }

    // ------------------------------------------------------------------ bigger suit

    private static boolean scaled = false;

    /** LOWEST so that if another mod cancels the render first, we never push without a matching Post. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerRenderPre(RenderPlayerEvent.Pre e) {
        if (TsurugiSuit.isPiloting(e.getEntity())) {
            float s = TsurugiSuit.MODEL_SCALE;
            e.getPoseStack().pushPose();
            e.getPoseStack().scale(s, s, s);
            scaled = true;
        }
    }

    @SubscribeEvent
    public static void onPlayerRenderPost(RenderPlayerEvent.Post e) {
        if (scaled) {
            e.getPoseStack().popPose();
            scaled = false;
        }
    }
}
