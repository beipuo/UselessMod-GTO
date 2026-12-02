package com.sorrowmist.useless.compat.neoecoae.compact.entity;

import cn.dancingsnow.neoecoae.storage.infinite.ECOInfiniteStorageDomains;
import com.mojang.logging.LogUtils;
import com.sorrowmist.useless.compat.forge1201.OptionalIntegration;
import com.sorrowmist.useless.utils.RateLimitedLogger;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/** Creates a new keyed domain before permitting the controller to advertise it. */
final class CompactInfiniteStorageDomains {
    private static final String FORGE_DOMAINS = "cn.dancingsnow.neoecoae.storage.infinite.ECOInfiniteStorageDomains";
    private static final String GTO_PACKAGE = "cn.dancingsnow.neoecoae.impl.storage.infinite.";

    private CompactInfiniteStorageDomains() {
    }

    static boolean create(ServerLevel level, UUID domainId) {
        return OptionalIntegration.hasClass(FORGE_DOMAINS)
                ? ForgeDomains.create(level, domainId) : GtoDomains.create(level, domainId);
    }

    private static final class ForgeDomains {
        static boolean create(ServerLevel level, UUID domainId) {
            var engine = ECOInfiniteStorageDomains.acquire(level, domainId);
            try {
                return engine.isHealthy() && engine.commit().successful();
            } finally {
                ECOInfiniteStorageDomains.release(level.getServer(), domainId);
            }
        }
    }

    private static final class GtoDomains {
        static boolean create(ServerLevel level, UUID domainId) {
            try {
                var domains = Class.forName(GTO_PACKAGE + "ECOInfiniteStorageDomains");
                var engineType = Class.forName(GTO_PACKAGE + "ECOInfiniteStorageEngine");
                var acquire = domains.getMethod("acquire", ServerLevel.class, UUID.class);
                var release = domains.getMethod("release", MinecraftServer.class, UUID.class);
                var healthy = engineType.getMethod("isHealthy");
                var commit = engineType.getMethod("commit");
                var successful = commit.getReturnType().getMethod("successful");
                var engine = acquire.invoke(null, level, domainId);
                if (engine == null) return false;
                try {
                    return (boolean) healthy.invoke(engine) && (boolean) successful.invoke(commit.invoke(engine));
                } finally {
                    release.invoke(null, level.getServer(), domainId);
                }
            } catch (ReflectiveOperationException | LinkageError exception) {
                RateLimitedLogger.warn(LogUtils.getLogger(), "Could not initialize GTO storage domain {}", domainId,
                        exception);
                return false;
            }
        }
    }
}
