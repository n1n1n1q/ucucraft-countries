package com.ucucraft.ui.pack;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Serves the overlay pack over HTTP from the game server, at {@link #PATH}. Anybody on the
 * internet can reach it, so every step is bounded: a few downloads at once with a short queue,
 * a time limit for sending the request and for each read and write, a cap on the request's size
 * and on connections per address. The pack is a few kilobytes, so none of this costs players.
 */
public final class PackServer implements AutoCloseable {

    public static final String PATH = "/countries-ui.zip";
    static final int WORKERS = 4;
    static final int QUEUE = 64;
    static final int PER_ADDRESS = 4;
    static final int TIMEOUT_MS = 10_000;

    private final ServerSocket socket;
    private final ThreadPoolExecutor workers;
    private final Map<InetAddress, AtomicInteger> perAddress = new ConcurrentHashMap<>();
    private final Supplier<OverlayPack> pack;
    private final Logger logger;
    private final AtomicInteger served = new AtomicInteger();

    /** Listens on bind:port, every address when bind is blank; port 0 picks a free one. */
    public PackServer(String bind, int port, Supplier<OverlayPack> pack, Logger logger) throws IOException {
        this.pack = pack;
        this.logger = logger;
        socket = new ServerSocket();
        socket.setReuseAddress(true);
        try {
            socket.bind(bind == null || bind.isBlank() ? new InetSocketAddress(port) : new InetSocketAddress(bind, port), 64);
        } catch (IOException e) {
            socket.close();
            throw e;
        }
        workers = new ThreadPoolExecutor(WORKERS, WORKERS, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(QUEUE),
                r -> daemon(r, "Countries-pack"), new ThreadPoolExecutor.AbortPolicy());
        workers.allowCoreThreadTimeOut(true);
        Thread accept = daemon(this::accept, "Countries-pack-accept");
        accept.start();
    }

    private static Thread daemon(Runnable r, String name) {
        Thread thread = new Thread(r, name);
        thread.setDaemon(true);
        return thread;
    }

    public int port() {
        return socket.getLocalPort();
    }

    /** Downloads answered so far. */
    public int served() {
        return served.get();
    }

    @Override
    public void close() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // closing anyway
        }
        workers.shutdownNow();
    }

    private void accept() {
        while (!socket.isClosed()) {
            Socket client;
            try {
                client = socket.accept();
            } catch (IOException e) {
                if (!socket.isClosed()) {
                    logger.log(Level.FINE, "Pack server accept failed", e);
                }
                continue;
            }
            InetAddress address = client.getInetAddress();
            boolean counted = !(address.isLoopbackAddress() || address.isSiteLocalAddress());
            if (counted && perAddress.computeIfAbsent(address, a -> new AtomicInteger()).incrementAndGet() > PER_ADDRESS) {
                release(address, true);
                quietly(client);
                continue;
            }
            try {
                workers.execute(() -> {
                    try {
                        serve(client);
                    } finally {
                        release(address, counted);
                        quietly(client);
                    }
                });
            } catch (RejectedExecutionException e) {
                release(address, counted);
                quietly(client);
            }
        }
    }

    private void release(InetAddress address, boolean counted) {
        if (!counted) {
            return;
        }
        perAddress.computeIfPresent(address, (a, n) -> n.decrementAndGet() <= 0 ? null : n);
    }

    private static void quietly(Socket client) {
        try {
            client.close();
        } catch (IOException ignored) {
            // already closed
        }
    }

    private void serve(Socket client) {
        try {
            client.setSoTimeout(TIMEOUT_MS);
            String line = requestLine(client.getInputStream());
            PackHttp.Answer answer = PackHttp.answer(line, pack.get());
            OutputStream out = client.getOutputStream();
            out.write(answer.bytes());
            out.flush();
            if (answer.download()) {
                served.incrementAndGet();
            }
        } catch (SocketTimeoutException e) {
            // a client that sent nothing: dropped
        } catch (IOException e) {
            logger.log(Level.FINE, "Pack download failed", e);
        }
    }

    /** The first line of the request, after reading the whole head, or null when it is too long or cut off. */
    private static String requestLine(InputStream in) throws IOException {
        byte[] head = new byte[PackHttp.MAX_HEAD];
        int length = 0;
        while (length < PackHttp.MAX_HEAD) {
            int b = in.read();
            if (b < 0) {
                return null;
            }
            head[length++] = (byte) b;
            if (length >= 4 && head[length - 4] == '\r' && head[length - 3] == '\n'
                    && head[length - 2] == '\r' && head[length - 1] == '\n') {
                return PackHttp.requestLine(new String(head, 0, length, StandardCharsets.ISO_8859_1));
            }
        }
        return null;
    }
}
