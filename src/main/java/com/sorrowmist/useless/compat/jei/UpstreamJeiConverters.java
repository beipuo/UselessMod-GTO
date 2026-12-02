package com.sorrowmist.useless.compat.jei;


import appeng.api.integrations.jei.IngredientConverter;
import appeng.api.integrations.jei.IngredientConverters;
import appeng.api.stacks.GenericStack;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.IIngredientType;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import com.sorrowmist.useless.compat.jei.AEKeyJeiIngredients.KeyIngredient;
import static com.sorrowmist.useless.compat.jei.AEKeyJeiIngredients.TYPE;

final class UpstreamJeiConverters {
    private static final IngredientConverter<KeyIngredient> CONVERTER = new IngredientConverter<>() {
        @Override public IIngredientType<KeyIngredient> getIngredientType() { return TYPE; }
        @Override public KeyIngredient getIngredientFromStack(GenericStack stack) {
            if (stack == null || stack.amount() <= 0 || GenericStackJeiIngredientProviders.resolveNative(stack) != null)
                return null;
            return AEKeyJeiIngredients.remember(stack);
        }
        @Override public GenericStack getStackFromIngredient(KeyIngredient value) { return value.stack(); }
    };
    static void register() { IngredientConverters.register(CONVERTER); }

    static @Nullable GenericStackJeiIngredientProvider.Ingredient resolve(GenericStack stack) {
        for (var converter : IngredientConverters.getConverters()) {
            if (converter == CONVERTER) continue;
            var converted = convert(stack, converter);
            if (converted != null) return converted;
        }
        return null;
    }

    /** Read the live addon converters: AppMek installs its four types at JEI runtime creation. */
    public static @Nullable GenericStack fromJei(IIngredientType<?> type, Object ingredient) {
        if (type == null || ingredient == null || !type.getIngredientClass().isInstance(ingredient)) return null;
        for (var converter : IngredientConverters.getConverters()) {
            var stack = fromJei(type, ingredient, converter);
            if (valid(stack)) return stack;
        }
        return null;
    }

    private static <T> @Nullable GenericStack fromJei(
            IIngredientType<?> type, Object ingredient, IngredientConverter<T> converter) {
        try {
            if (converter.getIngredientType() != type) return null;
            return converter.getStackFromIngredient(converter.getIngredientType().getIngredientClass().cast(ingredient));
        } catch (RuntimeException | LinkageError exception) {
            return null;
        }
    }

    private static boolean valid(GenericStack stack) {
        return stack != null && stack.what() != null && stack.amount() > 0;
    }

    private static <T> @Nullable GenericStackJeiIngredientProvider.Ingredient convert(
            GenericStack stack, IngredientConverter<T> converter) {
        try {
            var type = converter.getIngredientType();
            T ingredient = converter.getIngredientFromStack(stack);
            if (type == null || ingredient == null || !type.getIngredientClass().isInstance(ingredient)) return null;
            // A custom slot renderer cannot fix bookmark identity, so reject wrapped fallback items.
            if (type == VanillaTypes.ITEM_STACK && ingredient instanceof ItemStack item
                    && (item.isEmpty() || GenericStack.isWrapped(item))) return null;
            return new GenericStackJeiIngredientProvider.Ingredient(type, ingredient);
        } catch (RuntimeException | LinkageError exception) {
            return null;
        }
    }
}
