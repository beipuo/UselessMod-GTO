package com.sorrowmist.useless.compat.neoecoae.compact.entity;

import cn.dancingsnow.neoecoae.util.LongFluidTank;
import com.sorrowmist.useless.compat.forge1201.OptionalIntegration;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.NotNull;

/** 紧凑 F9 对外的流体接口：填充进入冷却液输入仓，抽取来自冷却副产物输出仓。 */
public final class CompactF9FluidHandler implements IFluidHandler {

    static FluidTank createFleetTank(int hosts, Runnable contentsChanged) {
        return new FluidTank(Math.multiplyExact(16_000, hosts)) {
            @Override
            protected void onContentsChanged() {
                contentsChanged.run();
            }
        };
    }

    private static final boolean HAS_LONG_TANK =
            OptionalIntegration.hasClass("cn.dancingsnow.neoecoae.util.LongFluidTank");
    private final FluidTank input;
    private final FluidTank output;

    public CompactF9FluidHandler(FluidTank input, FluidTank output) {
        this.input = input;
        this.output = output;
    }

    @Override
    public int getTanks() {
        return 2;
    }

    @Override
    public @NotNull FluidStack getFluidInTank(int tank) {
        return switch (tank) {
            case 0 -> input.getFluid();
            case 1 -> output.getFluid();
            default -> FluidStack.EMPTY;
        };
    }

    @Override
    public int getTankCapacity(int tank) {
        return switch (tank) {
            case 0, 1 -> output.getCapacity();
            default -> 0;
        };
    }

    @Override
    public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
        return switch (tank) {
            case 0 -> input.isFluidValid(stack);
            case 1 -> output.isFluidValid(stack);
            default -> false;
        };
    }

    @Override
    public int fill(@NotNull FluidStack resource, @NotNull FluidAction action) {
        if (!HAS_LONG_TANK || !LongTank.isNative(input)) return input.fill(resource, action);
        return LongTank.fill(input, output.getCapacity(), resource, action);
    }

    private static final class LongTank {
        static boolean isNative(FluidTank tank) {
            return tank instanceof LongFluidTank;
        }

        static int fill(FluidTank tank, int capacity, FluidStack resource, FluidAction action) {
            var input = (LongFluidTank) tank;
            // The native hatch derives capacity from its cluster tier. Keep the compact pool's own limit.
            if (resource.isEmpty() || !input.isFluidValid(resource)
                    || (!input.isEmpty() && !input.getFluid().isFluidEqual(resource))) return 0;
            int accepted = (int) Math.min(resource.getAmount(), Math.max(0, capacity - input.getStoredAmount()));
            if (accepted > 0 && action.execute()) input.add(resource, accepted);
            return accepted;
        }
    }

    @Override
    public @NotNull FluidStack drain(@NotNull FluidStack resource, @NotNull FluidAction action) {
        return output.drain(resource, action);
    }

    @Override
    public @NotNull FluidStack drain(int maxDrain, @NotNull FluidAction action) {
        return output.drain(maxDrain, action);
    }

    /** Player-only recovery view for coolant accidentally left in the input pool. */
    private final IFluidHandler inputRecovery = new IFluidHandler() {
        @Override
        public int getTanks() { return 1; }

        @Override
        public @NotNull FluidStack getFluidInTank(int tank) {
            return tank == 0 ? input.getFluid() : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? output.getCapacity() : 0;
        }

        @Override
        public boolean isFluidValid(int tank, @NotNull FluidStack stack) { return false; }

        @Override
        public int fill(@NotNull FluidStack resource, @NotNull FluidAction action) { return 0; }

        @Override
        public @NotNull FluidStack drain(@NotNull FluidStack resource, @NotNull FluidAction action) {
            return input.drain(resource, action);
        }

        @Override
        public @NotNull FluidStack drain(int maxDrain, @NotNull FluidAction action) {
            return input.drain(maxDrain, action);
        }
    };

    public IFluidHandler inputRecoveryHandler() {
        return inputRecovery;
    }
}
