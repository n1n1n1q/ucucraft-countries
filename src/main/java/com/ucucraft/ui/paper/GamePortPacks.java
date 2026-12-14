package com.ucucraft.ui.paper;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import org.bukkit.plugin.Plugin;

import com.ucucraft.ui.pack.OverlayPack;
import com.ucucraft.ui.pack.PackSniffer;

import io.netty.channel.Channel;
import net.kyori.adventure.key.Key;

/**
 * Puts a {@link PackSniffer} in front of every new connection to the game port, through Paper's
 * channel initialisation hook. The hook lives in the server rather than the API, so it is
 * reached by name; on a server without it, {@link #install} fails and the caller falls back.
 */
final class GamePortPacks implements AutoCloseable {

    private static final String HOLDER = "io.papermc.paper.network.ChannelInitializeListenerHolder";
    private static final String LISTENER = "io.papermc.paper.network.ChannelInitializeListener";
    private static final Key KEY = Key.key("countries", "menu_pack");

    private final Method remove;
    private final AtomicInteger served = new AtomicInteger();

    private GamePortPacks(Method remove) {
        this.remove = remove;
    }

    /** Starts answering pack downloads on the game port for connections made from now on. */
    static GamePortPacks install(Plugin plugin, Supplier<OverlayPack> pack) throws ReflectiveOperationException {
        ClassLoader server = plugin.getServer().getClass().getClassLoader();
        Class<?> holder = Class.forName(HOLDER, true, server);
        Class<?> listener = Class.forName(LISTENER, true, server);
        Method add = holder.getMethod("addListener", Key.class, listener);
        Method remove = holder.getMethod("removeListener", Key.class);
        GamePortPacks packs = new GamePortPacks(remove);
        Object hook = Proxy.newProxyInstance(listener.getClassLoader(), new Class<?>[] {listener}, (proxy, method, args) ->
                switch (method.getName()) {
                    case "afterInitChannel" -> {
                        ((Channel) args[0]).pipeline().addFirst(PackSniffer.NAME,
                                new PackSniffer(pack, packs.served::incrementAndGet));
                        yield null;
                    }
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    case "toString" -> "Countries menu pack";
                    default -> null;
                });
        remove.invoke(null, KEY);
        add.invoke(null, KEY, hook);
        return packs;
    }

    /** Downloads answered so far. */
    int served() {
        return served.get();
    }

    @Override
    public void close() {
        try {
            remove.invoke(null, KEY);
        } catch (ReflectiveOperationException ignored) {
            // the server is going away anyway
        }
    }
}
