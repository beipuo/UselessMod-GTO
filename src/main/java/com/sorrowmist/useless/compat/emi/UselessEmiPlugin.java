package com.sorrowmist.useless.compat.emi;

import appeng.core.definitions.AEItems;
import com.sorrowmist.useless.UselessMod;
import com.sorrowmist.useless.content.recipe.AlloyFurnaceRecipeCatalog;
import com.sorrowmist.useless.content.recipe.AlloyFurnaceRecipeIdentity;
import com.sorrowmist.useless.content.recipe.EntropyTransmutationRecipe;
import com.sorrowmist.useless.init.ClientSetup;
import com.sorrowmist.useless.init.ModBlocks;
import com.sorrowmist.useless.init.ModTags;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiInitRegistry;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.jemi.JemiRecipe;
import dev.emi.emi.registry.EmiPluginContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

@EmiEntrypoint
public final class UselessEmiPlugin implements EmiPlugin {
    static final String ALLOY_FURNACE = "advanced_alloy_furnace";
    static final String ENTROPY = "entropy_transmutation";
    static final String CATALYST = "catalyst_info";
    private static volatile EmiRecipeCategory alloyFurnaceCategory;

    public static List<EmiPluginContainer> includeIn(List<EmiPluginContainer> plugins) {
        if (plugins.stream().anyMatch(container -> container.plugin() instanceof UselessEmiPlugin)) {
            return plugins;
        }
        // GTO returns an immutable list and retains its own choice of the other plugins.
        var result = new ArrayList<>(plugins);
        result.add(new EmiPluginContainer(new UselessEmiPlugin(), UselessMod.MODID));
        return result;
    }

    @Override
    public void initialize(EmiInitRegistry registry) {
        registry.addIngredientSerializer(NativeAeKeyEmiStack.class, new NativeAeKeyEmiStack.Serializer());
    }

    @Override
    public void register(EmiRegistry registry) {
        var furnace = EmiStack.of(ModBlocks.ADVANCED_ALLOY_FURNACE_BLOCK.get());
        var multiblock = EmiStack.of(ModBlocks.MULTIBLOCK_ALLOY_FURNACE_CORE.get());
        var manipulator = EmiStack.of(AEItems.ENTROPY_MANIPULATOR.stack());
        var alloy = category(ALLOY_FURNACE, furnace, "block.useless_mod.advanced_alloy_furnace_block");
        var entropy = category(ENTROPY, manipulator, "jei.useless_mod.entropy_transmutation.title");
        var catalyst = category(CATALYST, furnace, "jei.useless_mod.catalyst_info");
        var catalystStacks = BuiltInRegistries.ITEM.getTag(ModTags.CATALYSTS)
                .map(tag -> tag.stream().map(holder -> EmiStack.of(holder.value())).toList()).orElse(List.of());
        addCategory(registry, alloy, List.of(furnace, multiblock));
        addCategory(registry, entropy, List.of(manipulator));
        addCategory(registry, catalyst, List.of(furnace, multiblock));
        catalystStacks.forEach(stack -> registry.addWorkstation(catalyst, stack));
        var level = Minecraft.getInstance().level;
        var registeredAlloyRecipes = new HashSet<AlloyFurnaceRecipeIdentity>();
        boolean jeiLoaded = ModList.get().isLoaded("jei");
        if (ClientSetup.prepareRecipeCatalogForViewer(level)) {
            for (var entry : AlloyFurnaceRecipeCatalog.entries(level)) {
                var recipe = UselessEmiRecipe.alloy(alloy, entry);
                if (recipe == null) continue;
                registry.addRecipe(recipe);
                if (jeiLoaded) registeredAlloyRecipes.add(entry.identity());
            }
        }
        for (var recipe : registry.getRecipeManager().getAllRecipesFor(EntropyTransmutationRecipe.TYPE)) {
            registry.addRecipe(UselessEmiRecipe.entropy(entropy, recipe));
        }
        registry.addRecipe(UselessEmiRecipe.catalystGuide(catalyst, catalystStacks));
        alloyFurnaceCategory = alloy;

        // JEMI can also be active in a pack that discovers our JEI plugin. Keep one EMI page.
        if (jeiLoaded) {
            registry.removeRecipes(recipe -> recipe instanceof JemiRecipe<?> imported
                    && ((recipe.getCategory().getId().equals(alloy.getId())
                            && imported.recipe instanceof AlloyFurnaceRecipeCatalog.Entry entry
                            && registeredAlloyRecipes.contains(entry.identity()))
                    || recipe.getCategory().getId().equals(entropy.getId())
                    || recipe.getCategory().getId().equals(catalyst.getId())));
        }
    }

    public static boolean showAlloyFurnaceRecipes() {
        var category = alloyFurnaceCategory;
        if (category == null || !EmiApi.getRecipeManager().getCategories().contains(category)) return false;
        EmiApi.displayRecipeCategory(category);
        return true;
    }

    private static EmiRecipeCategory category(String path, EmiStack icon, String translation) {
        return new EmiRecipeCategory(UselessMod.id(path), icon) {
            @Override public Component getName() { return Component.translatable(translation); }
        };
    }

    private static void addCategory(EmiRegistry registry, EmiRecipeCategory category,
                                    List<? extends EmiIngredient> workstations) {
        registry.addCategory(category);
        workstations.forEach(stack -> registry.addWorkstation(category, stack));
    }
}
