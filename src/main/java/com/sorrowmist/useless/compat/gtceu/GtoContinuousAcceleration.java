package com.sorrowmist.useless.compat.gtceu;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.HashMap;
import java.util.Map;

/** Keeps one server-side acceleration target per player. */
public final class GtoContinuousAcceleration {
    private static final Map<ServerPlayer, Session> SESSIONS = new HashMap<>();

    private GtoContinuousAcceleration() {}

    public static void start(ServerPlayer player, BlockEntity target) {
        SESSIONS.put(player, new Session(target));
        player.displayClientMessage(Component.translatable("message.useless_mod.gto_time_acceleration_started"), true);
    }

    public static boolean stop(ServerPlayer player) {
        if (SESSIONS.remove(player) == null) return false;
        player.displayClientMessage(Component.translatable("message.useless_mod.gto_time_acceleration_stopped"), true);
        return true;
    }

    public static void forget(ServerPlayer player) {
        SESSIONS.remove(player);
    }

    public static void tick(ServerPlayer player) {
        Session session = SESSIONS.get(player);
        if (session == null) return;
        BlockEntity target = session.target;
        var level = player.serverLevel();
        if (!player.isAlive() || player.isSpectator() || target.isRemoved() || target.getLevel() != level
                || !level.isLoaded(target.getBlockPos()) || level.getBlockEntity(target.getBlockPos()) != target) {
            stop(player);
            return;
        }

        Component result = GtMachineTimeAcceleration.accelerateGto(target, player);
        if (!(result.getContents() instanceof TranslatableContents translated)) return;
        String key = translated.getKey();
        if (key.endsWith("_unavailable")) forget(player);
        // Avoid sending a new action-bar packet for every tick of the same outcome.
        if (!key.equals(session.lastMessageKey)) {
            session.lastMessageKey = key;
            if (!key.endsWith("_idle")) player.displayClientMessage(result, true);
        }
    }

    private static final class Session {
        private final BlockEntity target;
        private String lastMessageKey;

        private Session(BlockEntity target) {
            this.target = target;
        }
    }
}
