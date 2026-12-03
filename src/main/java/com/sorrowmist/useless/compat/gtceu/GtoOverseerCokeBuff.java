package com.sorrowmist.useless.compat.gtceu;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.registries.ForgeRegistries;

public final class GtoOverseerCokeBuff {
    private static final ResourceLocation EFFECT_ID = new ResourceLocation("gtocore", "mysterious_boost");
    // GTO compares the amplifier to GTCEu's voltage tier, which is returned as a byte.
    private static final int AMPLIFIER = Byte.MAX_VALUE;
    private static final int DURATION = 20 * 60;
    // A jump can consume up to 600 ticks of effect duration.
    private static final int REFRESH_AT = 20 * 31;

    private GtoOverseerCokeBuff() {}

    public static boolean isAvailable() {
        return ForgeRegistries.MOB_EFFECTS.containsKey(EFFECT_ID);
    }

    public static void update(Player player, boolean enabled) {
        var effect = ForgeRegistries.MOB_EFFECTS.getValue(EFFECT_ID);
        if (effect == null) return;
        var active = player.getEffect(effect);
        boolean fromStaff = active != null && active.getAmplifier() == AMPLIFIER;

        if (!enabled || player.isSpectator() || !player.isAlive()) {
            if (fromStaff) {
                CompoundTag saved = active.save(new CompoundTag());
                player.removeEffect(effect);
                while (saved.contains("HiddenEffect", Tag.TAG_COMPOUND)) {
                    saved = saved.getCompound("HiddenEffect");
                    var restored = MobEffectInstance.load(saved);
                    if (restored != null && (restored.getDuration() > 0 || restored.isInfiniteDuration())) {
                        player.addEffect(restored);
                        break;
                    }
                }
            }
            return;
        }

        if (fromStaff && active.getDuration() > REFRESH_AT) return;
        // A shorter initial instance makes vanilla retain the existing drink as a hidden effect.
        if (active != null && active.getAmplifier() < AMPLIFIER
                && (active.isInfiniteDuration() || active.getDuration() > 1)) {
            player.addEffect(new MobEffectInstance(effect, 1, AMPLIFIER, true, true, true));
        }
        player.addEffect(new MobEffectInstance(effect, DURATION, AMPLIFIER, true, true, true));
    }
}
