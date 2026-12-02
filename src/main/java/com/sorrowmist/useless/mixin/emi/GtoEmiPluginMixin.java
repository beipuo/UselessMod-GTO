package com.sorrowmist.useless.mixin.emi;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.sorrowmist.useless.compat.emi.UselessEmiPlugin;
import dev.emi.emi.registry.EmiPluginContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Runs after GTOLib's overwrite of EMI's Forge plugin discovery method. */
@Pseudo
@Mixin(targets = "dev.emi.emi.forge.EmiForgePlatform", remap = false, priority = 500)
public abstract class GtoEmiPluginMixin {
    @ModifyReturnValue(method = "getPlugins", at = @At("RETURN"))
    private static List<EmiPluginContainer> useless$includePlugin(List<EmiPluginContainer> plugins) {
        return UselessEmiPlugin.includeIn(plugins);
    }
}
