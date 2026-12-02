package com.sorrowmist.useless.compat.jei;

import appeng.api.stacks.GenericStack;
import appeng.integration.modules.jeirei.EncodingHelper;
import appeng.menu.me.items.PatternEncodingTermMenu;
import com.sorrowmist.useless.compat.ae.OmniversalPatternViewerTransfer;
import com.sorrowmist.useless.content.recipe.AdvancedAlloyFurnaceRecipe;
import com.sorrowmist.useless.content.recipe.AlloyFurnaceRecipeCatalog;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Transfers an alloy furnace recipe from JEI into AE2's pattern encoding terminal.
 *
 * <p>Registering this for {@link AdvancedAlloyFurnaceRecipeCategory#TYPE} takes precedence over
 * ae2jeiintegration's universal encode handler, which JEI only consults when no category-specific
 * handler matches the open menu. That is what makes the omniversal pattern exclusive to this
 * category: every other JEI page still goes through the universal handler and yields a plain
 * processing pattern.
 *
 * <p>The transfer itself is the same as AE2's — fill the terminal's fake slots and let the player
 * press encode — except that the picked recipe's identity is sent to the server first. Only that
 * identity carries the mold, which no combination of terminal slots can express, and several
 * recipes may share their inputs and outputs while differing only by mold. Recording the click
 * instead of guessing from the slots is what lets the player name the exact recipe they want.
 *
 * <p>JEI looks handlers up by the menu's exact class, so subclassed terminals (ae2wtlib's wireless
 * one) need their own instance; hence the menu class and type are constructor arguments rather than
 * constants, matching how ae2jeiintegration registers its encode handler twice.
 */
public final class OmniversalPatternJeiTransferHandler<T extends PatternEncodingTermMenu>
        implements IRecipeTransferHandler<T, AlloyFurnaceRecipeCatalog.Entry> {
    private final Class<T> menuClass;
    private final MenuType<T> menuType;
    private final IRecipeTransferHandlerHelper helper;

    public OmniversalPatternJeiTransferHandler(
            Class<T> menuClass, MenuType<T> menuType, IRecipeTransferHandlerHelper helper) {
        this.menuClass = menuClass;
        this.menuType = menuType;
        this.helper = helper;
    }

    @Override
    public Class<? extends T> getContainerClass() {
        return menuClass;
    }

    @Override
    public Optional<MenuType<T>> getMenuType() {
        return Optional.of(menuType);
    }

    @Override
    public mezz.jei.api.recipe.RecipeType<AlloyFurnaceRecipeCatalog.Entry> getRecipeType() {
        return AdvancedAlloyFurnaceRecipeCategory.TYPE;
    }

    @Override
    public @Nullable IRecipeTransferError transferRecipe(
            T menu,
            AlloyFurnaceRecipeCatalog.Entry entry,
            IRecipeSlotsView recipeSlots,
            Player player,
            boolean maxTransfer,
            boolean doTransfer) {
        return transferOmniversalRecipe(menu, entry, recipeSlots, player, maxTransfer, doTransfer, this.helper);
    }

    /**
     * Transfers a selected alloy-furnace recipe through any AE2 pattern-encoding menu, including optional terminals
     * that subclass the base menu and register their own exact JEI container type.
     *
     * @param menu active AE2-compatible pattern encoding menu
     * @param recipe exact JEI recipe selection whose identity includes the mold
     * @param recipeSlots displayed JEI slots for the selected recipe
     * @param player player requesting the transfer
     * @param maxTransfer whether JEI requested a maximum transfer
     * @param doTransfer whether JEI is performing rather than simulating the transfer
     * @param helper JEI error factory for the active registration
     * @return a user-facing transfer error, or {@code null} when the transfer succeeds
     */
    public static @Nullable IRecipeTransferError transferOmniversalRecipe(
            PatternEncodingTermMenu menu,
            AlloyFurnaceRecipeCatalog.Entry entry,
            IRecipeSlotsView recipeSlots,
            Player player,
            boolean maxTransfer,
            boolean doTransfer,
            IRecipeTransferHandlerHelper helper) {
        AlloyFurnaceRecipeCatalog.Entry selected = HostileNetworksJeiRecipes.selected(entry, recipeSlots);
        if (selected == null) {
            return helper.createUserErrorWithTooltip(Component.translatable("jei.useless_mod.hnn.invalid_selection"));
        }
        AdvancedAlloyFurnaceRecipe recipe = selected.recipe();
        List<List<GenericStack>> inputs = OmniversalPatternViewerTransfer.inputOptions(recipe);
        List<GenericStack> outputs = OmniversalPatternViewerTransfer.outputs(recipe);
        if (inputs == null || outputs == null || inputs.isEmpty() || outputs.isEmpty()) {
            return helper.createInternalError();
        }
        // AE2 merges repeated inputs before filling the slots, so this can reject a recipe that would
        // just barely have fit. Refusing up front beats transferring a truncated recipe, which the
        // server would reject anyway and leave as a plain pattern with no explanation.
        if (inputs.size() > menu.getProcessingInputSlots().length
                || outputs.size() > menu.getProcessingOutputSlots().length) {
            return helper.createUserErrorWithTooltip(
                    Component.translatable("gui.useless_mod.omniversal_pattern.too_many_slots"));
        }
        if (!doTransfer) {
            return null;
        }

        // Sent before the slot contents so the pick is on record by the time the server sees the
        // encoded pattern, including when a helper mod encodes it automatically on the same tick.
        OmniversalPatternViewerTransfer.selectRecipe(menu, selected, player.level());
        com.sorrowmist.useless.compat.eaep.ExtendedAEPlusJeiCompat.presetAlloyFurnaceSearchKey();
        EncodingHelper.encodeProcessingRecipe(menu, inputs, outputs);
        return null;
    }
}
