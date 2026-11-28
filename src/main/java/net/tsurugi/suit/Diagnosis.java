package net.tsurugi.suit;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;

/**
 * "run diagnosis" in chat: the Tsurugi scans the pilot for debuffs (any harmful potion effect, modded ones
 * included), clears them instantly and reports what it found in chat. Free: no hunger cost.
 * Needs the suit to be worn; if you only carry the briefcase it tells you so.
 */
public final class Diagnosis {
    private static final Pattern TRIGGER = Pattern.compile("^\\s*run\\s+diagnosis\\s*[.!]*\\s*$", Pattern.CASE_INSENSITIVE);
    /** Players whose request is answered next tick, so the reply lands after their own chat line. */
    private static final Set<UUID> PENDING = ConcurrentHashMap.newKeySet();

    private Diagnosis() {}

    public static boolean matches(String chat) {
        return chat != null && TRIGGER.matcher(chat).matches();
    }

    /** Called from the chat event. Ignored entirely for players without a briefcase (it's just chat to them). */
    public static void request(ServerPlayer p) {
        if (TsurugiSuit.hasBriefcase(p)) PENDING.add(p.getUUID());
    }

    public static void tick(ServerPlayer p) {
        if (PENDING.remove(p.getUUID())) run(p);
    }

    public static void forget(UUID id) {
        PENDING.remove(id);
    }

    static MutableComponent prefix() {
        return Component.literal("[Tsurugi] ").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
    }

    private static boolean isDebuff(MobEffectInstance i) {
        return i.getEffect().getCategory() == MobEffectCategory.HARMFUL;
    }

    private static void run(ServerPlayer p) {
        if (!TsurugiSuit.isPiloting(p)) {
            p.sendSystemMessage(prefix().append(Component.translatable("msg.tsurugi.diag.offline")
                    .withStyle(ChatFormatting.GRAY)));
            return;
        }

        List<MobEffectInstance> found = new ArrayList<>();
        for (MobEffectInstance i : p.getActiveEffects()) {
            if (isDebuff(i)) found.add(i);
        }

        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_POWER_SELECT,
                SoundSource.PLAYERS, 0.8F, 1.5F);

        if (found.isEmpty()) {
            p.sendSystemMessage(prefix().append(Component.translatable("msg.tsurugi.diag.clean")
                    .withStyle(ChatFormatting.GREEN)));
            return;
        }

        p.sendSystemMessage(prefix().append(Component.translatable("msg.tsurugi.diag.found", found.size())
                .withStyle(ChatFormatting.YELLOW)));
        int cleared = 0;
        for (MobEffectInstance i : found) {
            boolean ok = p.removeEffect(i.getEffect());
            if (ok) cleared++;
            p.sendSystemMessage(Component.literal("  - ").withStyle(ChatFormatting.DARK_GRAY)
                    .append(describe(i).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" - ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.translatable(ok ? "msg.tsurugi.diag.cleared" : "msg.tsurugi.diag.failed")
                            .withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED)));
        }
        if (cleared == found.size()) {
            p.sendSystemMessage(prefix().append(Component.translatable("msg.tsurugi.diag.all_clear", cleared)
                    .withStyle(ChatFormatting.GREEN)));
        } else {
            p.sendSystemMessage(prefix().append(Component.translatable("msg.tsurugi.diag.partial",
                    cleared, found.size() - cleared).withStyle(ChatFormatting.RED)));
        }
    }

    /** "Poison II (0:32)" */
    private static MutableComponent describe(MobEffectInstance i) {
        MutableComponent out = i.getEffect().getDisplayName().copy();
        int amp = i.getAmplifier();
        if (amp > 0) {
            out.append(" ").append(amp < 9 ? Component.translatable("enchantment.level." + (amp + 1))
                    : Component.literal(String.valueOf(amp + 1)));
        }
        int d = i.getDuration();
        String time = d < 0 ? "infinite" : String.format("%d:%02d", d / 1200, (d / 20) % 60);
        return out.append(" (" + time + ")");
    }
}
