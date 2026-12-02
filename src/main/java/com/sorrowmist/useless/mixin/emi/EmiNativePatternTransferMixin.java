package com.sorrowmist.useless.mixin.emi;

import appeng.integration.modules.emi.EmiEncodePatternHandler;
import appeng.integration.modules.jeirei.EncodingHelper;
import appeng.menu.me.items.PatternEncodingTermMenu;
import com.sorrowmist.useless.compat.ae.OmniversalPatternViewerTransfer;
import com.sorrowmist.useless.compat.ae.TianshuPatternEmiCompat;
import com.sorrowmist.useless.compat.emi.UselessEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** GTO AE2 inherits craft from the base handler. */
@Pseudo
@Mixin(targets = "appeng.integration.modules.emi.AbstractRecipeHandler", remap = false)
public abstract class EmiNativePatternTransferMixin {
    @Inject(method = "craft(Ldev/emi/emi/api/recipe/EmiRecipe;Ldev/emi/emi/api/recipe/handler/EmiCraftContext;)Z",
            at = @At("HEAD"), cancellable = true)
    private void useless$encodeNativeAlloyRecipe(EmiRecipe recipe, EmiCraftContext<?> context,
                                                CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof EmiEncodePatternHandler<?>)
                || !(recipe instanceof UselessEmiRecipe nativeRecipe)
                || !(context.getScreenHandler() instanceof PatternEncodingTermMenu menu)) return;
        var entry = nativeRecipe.alloyEntry();
        if (entry == null) return;

        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            cir.setReturnValue(false);
            return;
        }
        var tianshu = TianshuPatternEmiCompat.transferRecipe(menu, entry);
        if (tianshu != null) {
            if (tianshu) minecraft.setScreen(context.getScreen());
            cir.setReturnValue(tianshu);
            return;
        }
        var inputs = OmniversalPatternViewerTransfer.inputOptions(entry.recipe());
        var outputs = OmniversalPatternViewerTransfer.outputs(entry.recipe());
        if (inputs == null || outputs == null || inputs.isEmpty() || outputs.isEmpty()) {
            cir.setReturnValue(false);
            return;
        }
        if (inputs.size() > menu.getProcessingInputSlots().length
                || outputs.size() > menu.getProcessingOutputSlots().length) {
            menu.getPlayer().displayClientMessage(
                    Component.translatable("gui.useless_mod.omniversal_pattern.too_many_slots"), true);
            cir.setReturnValue(false);
            return;
        }
        OmniversalPatternViewerTransfer.selectRecipe(menu, entry, minecraft.level);
        EncodingHelper.encodeProcessingRecipe(menu, inputs, outputs);
        minecraft.setScreen(context.getScreen());
        cir.setReturnValue(true);
    }
}
