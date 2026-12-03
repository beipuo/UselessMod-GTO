package com.sorrowmist.useless.compat.gtceu;

import com.mojang.logging.LogUtils;
import com.sorrowmist.useless.content.entities.BeefTimeAccelerationEntity;
import com.sorrowmist.useless.utils.RateLimitedLogger;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.lang.reflect.Method;

/** Accelerates GTCEu recipes through the path supported by the installed variant. */
public final class GtMachineTimeAcceleration {
    private static final Logger LOGGER = LogUtils.getLogger();

    private GtMachineTimeAcceleration() {}

    public enum Target {
        OTHER, MACHINE, UNSUPPORTED
    }

    public static Target target(BlockEntity blockEntity) {
        if (!isGtMachine(blockEntity)) return Target.OTHER;
        if (usesGto()) return Target.UNSUPPORTED;
        var api = GtApi.INSTANCE;
        if (api.recipeMachine == null) return Target.UNSUPPORTED;
        try {
            return api.logic(blockEntity) != null ? Target.MACHINE : Target.UNSUPPORTED;
        } catch (ReflectiveOperationException | LinkageError exception) {
            RateLimitedLogger.warn(LOGGER, "Could not resolve GTCEu recipe logic", exception);
            return Target.UNSUPPORTED;
        }
    }

    public static boolean isGtMachine(@Nullable BlockEntity blockEntity) {
        if (blockEntity == null) return false;
        var mods = ModList.get();
        return mods != null && mods.isLoaded("gtceu") && GtApi.INSTANCE.holder.isInstance(blockEntity);
    }

    public static void tick(BlockEntity blockEntity, int speed) {
        var api = GtApi.INSTANCE;
        if (api.recipeMachine == null || usesGto()) return;
        try {
            Object machine = api.getMachine.invoke(null, blockEntity);
            if (!api.recipeMachine.isInstance(machine) || !(boolean) api.available.invoke(machine)) return;
            Object logic = api.getLogic.invoke(machine);
            if (logic == null) return;
            int extra = 1 << Math.max(0, Math.min(speed, BeefTimeAccelerationEntity.MAX_TICK_SPEED));
            for (int i = 0; i < extra && !blockEntity.isRemoved() && (boolean) api.working.invoke(logic); i++) {
                api.serverTick.invoke(logic);
            }
        } catch (ReflectiveOperationException | LinkageError exception) {
            RateLimitedLogger.warn(LOGGER, "Could not accelerate GTCEu recipe logic at {}", blockEntity.getBlockPos(),
                    exception);
        }
    }

    public static boolean usesGto() {
        var mods = ModList.get();
        return mods != null && mods.isLoaded("gtocore") && mods.isLoaded("gtceu");
    }

    private record GtApi(Class<?> holder, @Nullable Class<?> recipeMachine, Method getMachine, Method getLogic,
                         Method available, Method working, Method serverTick) {
        private static final GtApi INSTANCE = load();

        private static GtApi load() {
            Class<?> holder = Void.class;
            try {
                var loader = GtMachineTimeAcceleration.class.getClassLoader();
                holder = Class.forName("com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity", false, loader);
                var machine = Class.forName("com.gregtechceu.gtceu.api.machine.MetaMachine", false, loader);
                var recipeMachine = Class.forName(
                        "com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine", false, loader);
                var getLogic = recipeMachine.getMethod("getRecipeLogic");
                var logic = getLogic.getReturnType();
                return new GtApi(holder, recipeMachine, machine.getMethod("getMachine", BlockEntity.class), getLogic,
                        recipeMachine.getMethod("isRecipeLogicAvailable"), logic.getMethod("isWorking"),
                        logic.getMethod("serverTick"));
            } catch (ReflectiveOperationException | LinkageError exception) {
                RateLimitedLogger.warn(LOGGER, "GTCEu recipe acceleration API is unavailable", exception);
                return new GtApi(holder, null, null, null, null, null, null);
            }
        }

        private @Nullable Object logic(BlockEntity blockEntity) throws ReflectiveOperationException {
            Object machine = getMachine.invoke(null, blockEntity);
            return recipeMachine.isInstance(machine) ? getLogic.invoke(machine) : null;
        }
    }
}
