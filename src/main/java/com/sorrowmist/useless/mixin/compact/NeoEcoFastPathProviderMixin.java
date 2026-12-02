package com.sorrowmist.useless.mixin.compact;

import appeng.api.networking.crafting.ICraftingProvider;
import cn.dancingsnow.neoecoae.api.me.provider.ECOBatchDispatchContext;
import cn.dancingsnow.neoecoae.api.me.provider.ECOFastPathDispatchProvider;
import com.sorrowmist.useless.compat.neoecoae.NeoEcoCompat;
import com.sorrowmist.useless.content.blockentities.AdvancedAlloyFurnaceBlockEntity;
import com.sorrowmist.useless.content.blockentities.multiblock.MePatternAssemblyBlockEntity;
import org.spongepowered.asm.mixin.Mixin;

import java.math.BigInteger;

/** ECO 20.5.8 discovers fast paths through the provider's native interface. */
@Mixin(value = {AdvancedAlloyFurnaceBlockEntity.class, MePatternAssemblyBlockEntity.class}, remap = false)
public abstract class NeoEcoFastPathProviderMixin implements ECOFastPathDispatchProvider {
    @Override
    public Preparation eco$prepareFastPath(ECOBatchDispatchContext context) {
        return NeoEcoCompat.fastPathProvider((ICraftingProvider) this).eco$prepareFastPath(context);
    }

    @Override
    public ExactPreparation eco$prepareExactFastPath(ECOBatchDispatchContext context, BigInteger requested) {
        return NeoEcoCompat.fastPathProvider((ICraftingProvider) this).eco$prepareExactFastPath(context, requested);
    }
}
