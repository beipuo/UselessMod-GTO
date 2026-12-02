package com.sorrowmist.useless.compat.ae;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.menu.me.items.PatternEncodingTermMenu;
import com.sorrowmist.useless.compat.forge1201.network.PacketDistributor;
import com.sorrowmist.useless.content.recipe.AdapterUtils;
import com.sorrowmist.useless.content.recipe.AdvancedAlloyFurnaceRecipe;
import com.sorrowmist.useless.content.recipe.AlloyFurnaceRecipeCatalog;
import com.sorrowmist.useless.content.recipe.AlloyFurnaceRecipeFingerprint;
import com.sorrowmist.useless.content.recipe.CountedIngredient;
import com.sorrowmist.useless.content.recipe.LongSizedFluidIngredient;
import com.sorrowmist.useless.network.SelectOmniversalPatternRecipePacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class OmniversalPatternViewerTransfer {
    private OmniversalPatternViewerTransfer() { }

    /** Records an explicit recipe-viewer selection before AE2 fills the terminal slots. */
    public static void selectRecipe(
            PatternEncodingTermMenu menu, AlloyFurnaceRecipeCatalog.Entry entry,
            Level level) {
        PacketDistributor.sendToServer(new SelectOmniversalPatternRecipePacket(
                menu.containerId, entry.recipe().id(),
                AlloyFurnaceRecipeFingerprint.create(entry.recipe(), level.registryAccess()),
                entry.sourceId()));
    }

    /**
     * One entry per input, each listing the interchangeable stacks that satisfy it so AE2 can encode
     * whichever the player's network actually stocks. Ordered like
     * {@link com.sorrowmist.useless.content.machines.advanced_alloy_furnace.ae.OmniversalPatternEncoding#createProcessingPattern}
     * so the encoded slots line up with the recipe the server validates them against.
     */
    @Nullable
    public static List<List<GenericStack>> inputOptions(AdvancedAlloyFurnaceRecipe recipe) {
        if (recipe == null) return null;
        List<List<GenericStack>> inputs = new ArrayList<>();
        for (CountedIngredient input : recipe.inputs()) {
            if (input == null || input.count() <= 0 || input.ingredient() == null) return null;
            List<GenericStack> options = new ArrayList<>();
            for (ItemStack option : input.ingredient().getItems()) {
                if (option == null || option.isEmpty()) continue;
                AEItemKey key = AEItemKey.of(option);
                if (key != null) options.add(new GenericStack(key, input.count()));
            }
            if (options.isEmpty()) {
                ItemStack representative = AdapterUtils.itemRepresentative(input.ingredient());
                AEItemKey key = representative == null ? null : AEItemKey.of(representative);
                if (key != null) options.add(new GenericStack(key, input.count()));
            }
            if (options.isEmpty()) return null;
            inputs.add(List.copyOf(options));
        }
        for (LongSizedFluidIngredient input : recipe.inputFluids()) {
            if (input == null || input.ingredient() == null || input.ingredient().isEmpty()
                    || input.amount() <= 0) return null;
            List<GenericStack> options = new ArrayList<>();
            for (FluidStack option : input.getRepresentatives()) {
                if (option == null || option.isEmpty()) continue;
                AEFluidKey key = AEFluidKey.of(option);
                if (key != null) options.add(new GenericStack(key, input.amount()));
            }
            if (options.isEmpty()) {
                FluidStack representative = AdapterUtils.fluidRepresentative(
                        input.ingredient(), 1);
                AEFluidKey key = representative == null ? null : AEFluidKey.of(representative);
                if (key != null) options.add(new GenericStack(key, input.amount()));
            }
            if (options.isEmpty()) return null;
            inputs.add(List.copyOf(options));
        }
        for (GenericStack stack : recipe.keyInputs()) {
            if (stack == null || stack.what() == null || stack.amount() <= 0L) return null;
            inputs.add(List.of(stack));
        }
        return inputs;
    }

    /** Canonical item, fluid and AE-key outputs, also used by the native EMI encoder. */
    @Nullable
    public static List<GenericStack> outputs(AdvancedAlloyFurnaceRecipe recipe) {
        if (recipe == null) return null;
        List<GenericStack> outputs = new ArrayList<>();
        for (ItemStack stack : recipe.outputs()) {
            if (stack == null || stack.isEmpty() || stack.getCount() <= 0) return null;
            GenericStack output = GenericStack.fromItemStack(stack);
            if (output == null || output.what() == null || output.amount() <= 0L) return null;
            outputs.add(output);
        }
        for (FluidStack stack : recipe.outputFluids()) {
            if (stack == null || stack.isEmpty() || stack.getAmount() <= 0) return null;
            GenericStack output = GenericStack.fromFluidStack(stack);
            if (output == null || output.what() == null || output.amount() <= 0L) return null;
            outputs.add(output);
        }
        for (GenericStack stack : recipe.keyOutputs()) {
            if (stack == null || stack.what() == null || stack.amount() <= 0L) return null;
            outputs.add(stack);
        }
        return outputs;
    }
}
