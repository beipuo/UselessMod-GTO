package com.sorrowmist.useless.compat.emi;

import com.sorrowmist.useless.UselessMod;
import com.sorrowmist.useless.compat.ae.OmniversalPatternViewerTransfer;
import com.sorrowmist.useless.content.recipe.AlloyFurnaceRecipeCatalog;
import com.sorrowmist.useless.content.recipe.EntropyTransmutationRecipe;
import com.sorrowmist.useless.content.recipe.MoldRequirementDisplay;
import com.sorrowmist.useless.core.config.AlloyFurnaceTierRules;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

public final class UselessEmiRecipe extends BasicEmiRecipe {
    private static final int INPUT_COLUMNS = 4;
    private static final int OUTPUT_COLUMNS = 2;
    private static final int GUIDE_COLUMNS = 7;
    private static final int SLOT_SIZE = 18;
    private final @Nullable AlloyFurnaceRecipeCatalog.Entry entry;
    private final List<Component> details;
    private final boolean guide;

    private UselessEmiRecipe(EmiRecipeCategory category, ResourceLocation id,
                             List<EmiIngredient> inputs, List<EmiIngredient> catalysts, List<EmiStack> outputs,
                             List<Component> details, @Nullable AlloyFurnaceRecipeCatalog.Entry entry,
                             boolean guide) {
        super(category, id, 134, Math.max(rows(inputs.size() + catalysts.size(),
                guide ? GUIDE_COLUMNS : INPUT_COLUMNS), rows(outputs.size(), OUTPUT_COLUMNS)) * SLOT_SIZE
                + (guide ? SLOT_SIZE : 0));
        this.inputs = inputs;
        this.catalysts = catalysts;
        this.outputs = outputs;
        this.details = details;
        this.entry = entry;
        this.guide = guide;
    }

    static @Nullable UselessEmiRecipe alloy(EmiRecipeCategory category, AlloyFurnaceRecipeCatalog.Entry entry) {
        var recipe = entry.recipe();
        var options = OmniversalPatternViewerTransfer.inputOptions(recipe);
        var results = OmniversalPatternViewerTransfer.outputs(recipe);
        if (options == null || results == null || results.isEmpty()) return null;
        var inputs = new ArrayList<EmiIngredient>(options.size());
        for (var group : options) {
            inputs.add(EmiIngredient.of(group.stream().map(NativeAeKeyEmiStack::of).toList(), group.get(0).amount()));
        }
        var catalysts = new ArrayList<EmiIngredient>();
        for (var mold : MoldRequirementDisplay.group(recipe.molds())) {
            catalysts.add(EmiIngredient.of(mold.ingredient(), mold.count()));
        }
        if (!recipe.catalyst().isEmpty()) catalysts.add(EmiIngredient.of(recipe.catalyst()));
        var id = entry.identity().recipeId();
        var emiId = UselessMod.id("/advanced_alloy_furnace/" + entry.sourceId() + "/" + id.getNamespace()
                + "/" + id.getPath() + "/" + entry.identity().fingerprint());
        return new UselessEmiRecipe(category, emiId, inputs, catalysts,
                results.stream().map(NativeAeKeyEmiStack::of).toList(), List.of(
                Component.translatable("tooltip.useless_mod.furnace_tier",
                        AlloyFurnaceTierRules.requiredTier(recipe.id(), recipe.tier())),
                Component.translatable("jei.useless_mod.tooltip.energy.base", Long.toString(recipe.energy())),
                Component.translatable("jei.useless_mod.tooltip.process_time", recipe.processTime())), entry, false);
    }

    static UselessEmiRecipe entropy(EmiRecipeCategory category, EntropyTransmutationRecipe recipe) {
        var ingredients = recipe.inputs().stream()
                .map(input -> EmiIngredient.of(input.ingredient(), input.count())).toList();
        return new UselessEmiRecipe(category, recipe.id(), ingredients, List.of(),
                List.of(EmiStack.of(recipe.output())),
                List.of(Component.translatable("jei.useless_mod.entropy_transmutation.hint")), null, false);
    }

    static UselessEmiRecipe catalystGuide(EmiRecipeCategory category, List<EmiStack> stacks) {
        return new UselessEmiRecipe(category, UselessMod.id("/catalyst_info"), List.of(),
                List.copyOf(stacks), List.of(), IntStream.rangeClosed(1, 8)
                .<Component>mapToObj(i -> Component.translatable("jei.useless_mod.catalyst_info.desc" + i))
                .toList(), null, true);
    }

    public @Nullable AlloyFurnaceRecipeCatalog.Entry alloyEntry() {
        return entry;
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        int columns = guide ? GUIDE_COLUMNS : INPUT_COLUMNS;
        for (int i = 0; i < inputs.size(); i++) {
            widgets.addSlot(inputs.get(i), i % columns * SLOT_SIZE, i / columns * SLOT_SIZE);
        }
        for (int i = 0; i < catalysts.size(); i++) {
            int slot = inputs.size() + i;
            widgets.addSlot(catalysts.get(i), slot % columns * SLOT_SIZE, slot / columns * SLOT_SIZE).catalyst(true);
        }
        if (!outputs.isEmpty()) {
            widgets.addTexture(EmiTexture.EMPTY_ARROW, 74, 1);
            widgets.addTooltipText(details, 74, 1, 24, 17);
        }
        for (int i = 0; i < outputs.size(); i++) {
            widgets.addSlot(outputs.get(i), 98 + i % OUTPUT_COLUMNS * SLOT_SIZE, i / OUTPUT_COLUMNS * SLOT_SIZE)
                    .recipeContext(this);
        }
        if (guide) {
            int y = rows(catalysts.size(), columns) * SLOT_SIZE;
            widgets.addText(Component.translatable("jei.useless_mod.catalyst_info"), 2, y + 4, 0x404040, false);
            widgets.addTooltipText(details, 0, y, width, SLOT_SIZE);
        }
    }

    private static int rows(int size, int columns) {
        return (size + columns - 1) / columns;
    }
}
