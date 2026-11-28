package net.tsurugi.suit;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;

public class SuitEvents {
    /** player -> game time until which the thruster key is considered held (refreshed by packets). */
    private static final Map<UUID, Long> BOOST_UNTIL = new HashMap<>();
    /** player -> game time until which the arm cannon trigger is considered held. */
    private static final Map<UUID, Long> CANNON_UNTIL = new HashMap<>();

    public static void setBoost(ServerPlayer p, boolean on) {
        if (on) {
            BOOST_UNTIL.put(p.getUUID(), p.level().getGameTime() + 8);
        } else {
            BOOST_UNTIL.remove(p.getUUID());
        }
    }

    public static void clearBoost(ServerPlayer p) {
        BOOST_UNTIL.remove(p.getUUID());
        CANNON_UNTIL.remove(p.getUUID());
    }

    public static void setCannon(ServerPlayer p, boolean on) {
        if (on) {
            CANNON_UNTIL.put(p.getUUID(), p.level().getGameTime() + 8);
        } else {
            CANNON_UNTIL.remove(p.getUUID());
        }
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase == TickEvent.Phase.START) {
            TsurugiSuit.movementTick(e.player); // both sides
            return;
        }
        if (e.phase != TickEvent.Phase.END || e.side != LogicalSide.SERVER) return;
        ServerPlayer p = (ServerPlayer) e.player;
        TsurugiSuit.applySpeed(p);

        if (TsurugiSuit.isPiloting(p)) {
            if (!TsurugiSuit.hasBriefcase(p)) {
                TsurugiSuit.disengage(p, true);
            } else {
                suitTick(p);
            }
        } else if (p.tickCount % 10 == 0) {
            TsurugiSuit.purge(p);
        }
        ThreatScanner.tick(p);
        Diagnosis.tick(p);
        Locator.tick(p);
    }

    private void suitTick(ServerPlayer p) {
        boolean powered = TsurugiSuit.hasPower(p);
        Long cannon = CANNON_UNTIL.get(p.getUUID());
        if (cannon != null && cannon >= p.level().getGameTime() && powered
                && p.tickCount % CannonHandler.INTERVAL == 0) {
            CannonHandler.fire(p, (p.tickCount / CannonHandler.INTERVAL) % 2 == 0);
        }
        if (powered) {
            TsurugiSuit.drain(p, TsurugiSuit.PASSIVE_DRAIN_PER_TICK);
        } else if (p.tickCount % 100 == 0) {
            p.displayClientMessage(Component.translatable("msg.tsurugi.low_power"), true);
        }

        Long until = BOOST_UNTIL.get(p.getUUID());
        if (until != null && until >= p.level().getGameTime() && powered) {
            TsurugiSuit.drain(p, TsurugiSuit.BOOST_DRAIN_PER_TICK);
            p.fallDistance = 0;
            if (p.tickCount % 3 == 0) {
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(),
                        SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.35F, 1.8F);
            }
        }
    }

    /** Heavy plating soaks up fall damage. */
    @SubscribeEvent
    public void onFall(LivingFallEvent e) {
        if (TsurugiSuit.isPiloting(e.getEntity())) {
            e.setDistance(Math.max(0.0F, e.getDistance() - 20.0F));
            e.setDamageMultiplier(e.getDamageMultiplier() * 0.25F);
        }
    }

    /** ...and crashing into walls while gliding. */
    @SubscribeEvent
    public void onHurt(LivingHurtEvent e) {
        if (TsurugiSuit.isPiloting(e.getEntity()) && e.getSource().is(DamageTypes.FLY_INTO_WALL)) {
            e.setAmount(e.getAmount() * 0.25F);
        }
    }

    /** Suit pieces can't exist as dropped items (they dissolve). */
    @SubscribeEvent
    public void onItemJoin(EntityJoinLevelEvent e) {
        if (!e.getLevel().isClientSide && e.getEntity() instanceof ItemEntity ie
                && TsurugiSuit.isSuitPiece(ie.getItem())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent e) {
        ThreatScanner.markMining(e.getPlayer(), e.getPlayer().level().getGameTime());
    }

    /** Advance the arm cannon rounds in flight. */
    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END) CannonHandler.tickBullets();
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent e) {
        CannonHandler.clearBullets();
        Locator.clearCache();
    }

    /** "run diagnosis" in chat. Never cancels the message; the reply follows it. */
    @SubscribeEvent
    public void onChat(ServerChatEvent e) {
        if (Diagnosis.matches(e.getRawText())) Diagnosis.request(e.getPlayer());
        Locator.request(e.getPlayer(), e.getRawText());
    }

    /** Storage contents join the death drops (unless keepInventory). */
    @SubscribeEvent
    public void onDrops(LivingDropsEvent e) {
        TsurugiStorage.onDrops(e);
    }

    /** Storage follows the player through respawns. */
    @SubscribeEvent
    public void onClone(PlayerEvent.Clone e) {
        TsurugiStorage.copyOnClone(e.getOriginal(), e.getEntity());
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        BOOST_UNTIL.remove(e.getEntity().getUUID());
        CANNON_UNTIL.remove(e.getEntity().getUUID());
        ThreatScanner.forget(e.getEntity().getUUID());
        Diagnosis.forget(e.getEntity().getUUID());
        Locator.forget(e.getEntity().getUUID());
    }

    /** Jump boost: apex of about 5.6 blocks (vanilla jump is 1.25). Fires on the client too, which is what moves you. */
    @SubscribeEvent
    public void onJump(LivingEvent.LivingJumpEvent e) {
        if (e.getEntity() instanceof Player p && TsurugiSuit.isPiloting(p) && TsurugiSuit.hasPower(p)) {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, v.y + TsurugiSuit.JUMP_BONUS, v.z);
        }
    }

    /** Bigger body while piloting: hitbox and camera (eye) height scale with the model. */
    @SubscribeEvent
    public void onSize(EntityEvent.Size e) {
        if (e.getEntity() instanceof Player p && p.getInventory() != null && TsurugiSuit.isPiloting(p)) {
            float s = TsurugiSuit.MODEL_SCALE;
            e.setNewSize(e.getNewSize().scale(s));
            e.setNewEyeHeight(e.getNewEyeHeight() * s);
        }
    }
}
