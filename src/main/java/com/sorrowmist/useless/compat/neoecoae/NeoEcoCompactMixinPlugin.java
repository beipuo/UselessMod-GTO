package com.sorrowmist.useless.compat.neoecoae;

import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/** Selects the host integrations supported by the installed ECO release. */
public final class NeoEcoCompactMixinPlugin implements IMixinConfigPlugin {
    public static boolean hasRequiredApi() {
        return ecoClass("storage/infinite/ECOInfiniteStorageDomains") != null
                || ecoClass("impl/storage/infinite/ECOInfiniteStorageDomains") != null;
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".NeoEcoFastPathProviderMixin")) {
            var facade = ecoClass("api/me/ECOFastPathFacade");
            if (facade == null || ecoClass("api/me/provider/ECOFastPathDispatchProvider") == null) return false;
            var type = new ClassNode();
            try (var stream = Files.newInputStream(facade)) {
                new ClassReader(stream).accept(type, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            } catch (IOException exception) {
                throw new IllegalStateException("Could not inspect NeoECOAE's fast path API", exception);
            }
            return type.methods.stream().noneMatch(method -> method.name.equals("registerProvider")
                    && method.desc.equals("(Ljava/lang/Class;Ljava/util/function/Function;Z)V"));
        }
        return hasRequiredApi();
    }

    private static Path ecoClass(String name) {
        var mods = LoadingModList.get();
        var eco = mods == null ? null : mods.getModFileById("neoecoae");
        if (eco == null) return null;
        var path = eco.getFile().findResource("cn/dancingsnow/neoecoae/" + name + ".class");
        return Files.isRegularFile(path) ? path : null;
    }

    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
