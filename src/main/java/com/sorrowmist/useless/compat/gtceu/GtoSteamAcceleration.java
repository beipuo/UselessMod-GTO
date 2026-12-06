package com.sorrowmist.useless.compat.gtceu;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;
import com.mojang.logging.LogUtils;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Charges the steam input used by the machine's current recipe. */
record GtoSteamAcceleration(Class<?> containerType, Field conversionRate, Field steamTank,
                            Field storage, Method keyAt, Method extract) {
    static final @Nullable GtoSteamAcceleration INSTANCE = load();

    boolean isSteam(@Nullable Object container) {
        return containerType.isInstance(container);
    }

    long cost(Object container, long eut, int ticks) throws IllegalAccessException {
        double rate = conversionRate.getDouble(container);
        if (!Double.isFinite(rate) || rate <= 0) throw new ArithmeticException("Invalid steam conversion rate");
        long perTick = (long) (eut * rate);
        // GTO's multiblock steam container clamps each withdrawal to a positive int.
        if (container.getClass() != containerType) {
            perTick = Math.max(1L, Math.min(perTick, Integer.MAX_VALUE));
        }
        return Math.multiplyExact(perTick, ticks);
    }

    boolean withdraw(Object container, long amount) throws ReflectiveOperationException {
        if (amount == 0) return true;
        Object inventory = storage.get(steamTank.get(container));
        // Steam input tanks filter for their configured fluid. GTO hatches can accept other steam grades.
        if (!(keyAt.invoke(inventory, 0) instanceof AEFluidKey key)) return false;
        if ((long) extract.invoke(inventory, key, amount, true) != amount) return false;
        return (long) extract.invoke(inventory, key, amount, false) == amount;
    }

    private static @Nullable GtoSteamAcceleration load() {
        try {
            var type = Class.forName("com.gregtechceu.gtceu.api.machine.steam.SteamEnergyContainer", false,
                    GtoSteamAcceleration.class.getClassLoader());
            Field tank = type.getField("steamTank");
            Field storage = tank.getType().getField("storage");
            Class<?> inventory = storage.getType();
            return new GtoSteamAcceleration(type, type.getField("conversionRate"), tank, storage,
                    inventory.getMethod("keyAt", int.class), inventory.getMethod("extract", AEKey.class, long.class, boolean.class));
        } catch (ReflectiveOperationException | LinkageError exception) {
            LogUtils.getLogger().warn("GTO steam acceleration API is unavailable", exception);
            return null;
        }
    }
}
