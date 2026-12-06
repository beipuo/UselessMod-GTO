package com.sorrowmist.useless.compat.gtceu;

import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.math.BigInteger;

/** The public settlement methods used by Time Twister in the Dev33 GTOCore release. */
final class GtoWirelessSettlement {
    static final @Nullable GtoWirelessSettlement INSTANCE = load();

    private final Object timeTwister;
    private final Method forPlayer;
    private final Method settle;
    private final Method ok;

    private GtoWirelessSettlement(Object timeTwister, Method forPlayer, Method settle, Method ok) {
        this.timeTwister = timeTwister;
        this.forPlayer = forPlayer;
        this.settle = settle;
        this.ok = ok;
    }

    boolean withdraw(Player player, BigInteger amount) throws ReflectiveOperationException {
        Object port = forPlayer.invoke(null, timeTwister, player);
        return (boolean) ok.invoke(settle.invoke(port, amount, 0, 0));
    }

    private static @Nullable GtoWirelessSettlement load() {
        try {
            var loader = GtoWirelessSettlement.class.getClassLoader();
            var portKind = Class.forName("com.gtolib.\u3164\u08fe\u08e6\u08f4", false, loader);
            var port = Class.forName("com.gtolib.\u3164\u08f7\u08fc\u08e4", false, loader);
            var forPlayer = port.getMethod("\u3164\u08f5\u08e5\u08e6", portKind, Player.class);
            var settle = port.getMethod("\u3164\u08ec\u08fe\u08fa", BigInteger.class, int.class, int.class);
            var ok = settle.getReturnType().getMethod("\u3164\u08f5\u08e5\u08e6");
            return new GtoWirelessSettlement(portKind.getField("TIME_TWISTER").get(null), forPlayer, settle, ok);
        } catch (ReflectiveOperationException | LinkageError exception) {
            LogUtils.getLogger().warn("GTO Dev33 wireless settlement API is unavailable", exception);
            return null;
        }
    }
}
