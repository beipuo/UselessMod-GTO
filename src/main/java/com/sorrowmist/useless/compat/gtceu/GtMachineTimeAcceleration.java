package com.sorrowmist.useless.compat.gtceu;

import com.mojang.logging.LogUtils;
import com.sorrowmist.useless.content.entities.BeefTimeAccelerationEntity;
import com.sorrowmist.useless.utils.RateLimitedLogger;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigInteger;

/** Accelerates GTCEu recipes through the path supported by the installed variant. */
public final class GtMachineTimeAcceleration {
    private static final Logger LOGGER = LogUtils.getLogger();

    private GtMachineTimeAcceleration() {}

    public enum Target {
        OTHER, MACHINE, UNSUPPORTED
    }

    public static Target target(BlockEntity blockEntity) {
        if (!isGtMachine(blockEntity)) return Target.OTHER;
        var api = GtApi.INSTANCE;
        if (api.recipeMachine == null || usesGto()) return Target.UNSUPPORTED;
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
            if (!api.recipeMachine.isInstance(machine)) return;
            Object logic = api.getLogic.invoke(machine);
            if (logic == null) return;
            if (!(boolean) api.available.invoke(machine)) return;
            int extra = multiplier(speed);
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

    private static int multiplier(int speed) {
        return 1 << Math.max(0, Math.min(speed, BeefTimeAccelerationEntity.MAX_TICK_SPEED));
    }

    public static Component accelerateGto(BlockEntity holder, Player player) {
        var api = GtApi.INSTANCE;
        var work = GtoWorkApi.INSTANCE;
        if (work == null) return message("unavailable");
        try {
            Object machine = api.getMachine.invoke(null, holder);
            if (!api.recipeMachine.isInstance(machine)) return message("unavailable");
            Object logic = api.getLogic.invoke(machine);
            if (logic == null || logic.getClass().getMethod("serverTick").getDeclaringClass() != api.serverTick.getDeclaringClass()
                    || machine.getClass().getMethod("handleTickRecipe", work.recipeType).getDeclaringClass()
                            != work.handleTick.getDeclaringClass()) return message("unavailable");
            if (!(boolean) api.available.invoke(machine) || !(boolean) api.working.invoke(logic)) return message("idle");
            Object recipe = work.lastRecipe.invoke(logic);
            if (recipe == null) return message("idle");

            int progress = (int) work.progress.invoke(logic);
            int duration = (int) work.duration.invoke(logic);
            if (progress < 0 || duration <= 0 || progress >= duration - 1) return message("idle");
            long eut = (long) work.inputEut.invoke(recipe);
            if ((long) work.outputEut.invoke(recipe) != 0
                    || ((Object[]) work.tickExtensions.get(work.definition.get(recipe))).length != 0
                    || (eut > 0 && !work.electricMachine.isInstance(machine))) return message("unavailable");
            if (!(boolean) work.matchOutput.invoke(machine, recipe)) return message("output");

            int advance = (duration - progress) / 2;
            Component result;
            if (eut > 0) {
                var steam = GtoSteamAcceleration.INSTANCE;
                // Resolve the real energy source before allowing any withdrawal.
                if (steam == null) return message("unavailable");
                Object container = work.getEnergyContainer.invoke(machine);
                if (steam.isSteam(container)) {
                    long cost = steam.cost(container, eut, advance);
                    if (!steam.withdraw(container, cost)) return message("steam_short", cost);
                    result = message("steam_success", advance, cost);
                } else {
                    BigInteger cost = BigInteger.valueOf(eut).multiply(BigInteger.valueOf(advance));
                    var wireless = GtoWirelessSettlement.INSTANCE;
                    if (wireless == null) return message("unavailable");
                    if (!wireless.withdraw(player, cost)) return message("energy", cost.toString());
                    result = message("success", advance, cost.toString());
                }
            } else {
                result = message("success", advance, "0");
            }
            // GTO refreshes the logic's duration from the running recipe during its work tick.
            // Shorten this round's runtime recipe and its cached duration together.
            int newDuration = duration - advance;
            work.recipeDuration.setInt(recipe, newDuration);
            work.logicDuration.setInt(logic, newDuration);
            holder.setChanged();
            return result;
        } catch (ReflectiveOperationException | LinkageError | ArithmeticException exception) {
            RateLimitedLogger.warn(LOGGER, "Could not accelerate GTO recipe at {}", holder.getBlockPos(), exception);
            return message("unavailable");
        }
    }

    private static Component message(String key, Object... args) {
        return Component.translatable("message.useless_mod.gto_time_acceleration_" + key, args);
    }

    private record GtoWorkApi(Method lastRecipe, Method progress, Method duration, Class<?> recipeType,
                              Field recipeDuration, Field logicDuration,
                              Method inputEut, Method outputEut, Field definition, Field tickExtensions,
                              Method handleTick, Method matchOutput, Class<?> electricMachine, Method getEnergyContainer) {
        private static final @Nullable GtoWorkApi INSTANCE = load();

        private static @Nullable GtoWorkApi load() {
            var gt = GtApi.INSTANCE;
            if (gt.recipeMachine == null) return null;
            try {
                Class<?> logic = gt.getLogic.getReturnType();
                Method lastRecipe = logic.getMethod("getLastRecipe");
                Class<?> recipe = lastRecipe.getReturnType();
                Field definition = recipe.getField("definition");
                var electric = Class.forName("com.gregtechceu.gtceu.api.machine.feature.IElectricMachine", false,
                        logic.getClassLoader());
                Field logicDuration = logic.getDeclaredField("duration");
                logicDuration.setAccessible(true);
                return new GtoWorkApi(lastRecipe, logic.getMethod("getProgress"),
                        logic.getMethod("getMaxProgress"), recipe, recipe.getField("duration"), logicDuration,
                        recipe.getMethod("getInputEUt"),
                        recipe.getMethod("getOutputEUt"), definition, definition.getType().getField("tickRecipeExtensions"),
                        gt.recipeMachine.getMethod("handleTickRecipe", recipe),
                        gt.recipeMachine.getMethod("matchRecipeOutput", recipe), electric,
                        electric.getMethod("getEnergyContainer"));
            } catch (ReflectiveOperationException | LinkageError exception) {
                RateLimitedLogger.warn(LOGGER, "GTO recipe work API is unavailable", exception);
                return null;
            }
        }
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
