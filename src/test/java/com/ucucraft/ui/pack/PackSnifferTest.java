package com.ucucraft.ui.pack;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.ucucraft.ui.session.Overlay;
import com.ucucraft.ui.session.UiConfig;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;

/** The game-port sniffer: web requests get the pack, everything else reaches the game untouched. */
class PackSnifferTest {

    private static final OverlayPack PACK = OverlayPack.build(
            new Overlay(UiConfig.defaults().safe(), UiConfig.defaults().panelAspect(), 14));

    private final AtomicInteger served = new AtomicInteger();

    private EmbeddedChannel channel() {
        return new EmbeddedChannel(new PackSniffer(() -> PACK, served::incrementAndGet));
    }

    private static ByteBuf bytes(byte... b) {
        return Unpooled.wrappedBuffer(b);
    }

    private static ByteBuf text(String s) {
        return Unpooled.wrappedBuffer(s.getBytes(StandardCharsets.ISO_8859_1));
    }

    /** Everything written back to the client. */
    private static byte[] written(EmbeddedChannel channel) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (ByteBuf buf; (buf = channel.readOutbound()) != null; ) {
            byte[] chunk = new byte[buf.readableBytes()];
            buf.readBytes(chunk);
            buf.release();
            out.writeBytes(chunk);
        }
        return out.toByteArray();
    }

    /** Everything that reached the handlers after the sniffer. */
    private static byte[] passed(EmbeddedChannel channel) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (ByteBuf buf; (buf = channel.readInbound()) != null; ) {
            byte[] chunk = new byte[buf.readableBytes()];
            buf.readBytes(chunk);
            buf.release();
            out.writeBytes(chunk);
        }
        return out.toByteArray();
    }

    private static byte[] body(byte[] response) {
        String text = new String(response, StandardCharsets.ISO_8859_1);
        int start = text.indexOf("\r\n\r\n") + 4;
        return Arrays.copyOfRange(response, start, response.length);
    }

    @Test
    void aDownloadGetsThePackAndIsClosed() {
        EmbeddedChannel channel = channel();
        channel.writeInbound(text("GET " + PackServer.PATH + "?v=" + PACK.sha1() + " HTTP/1.1\r\nHost: play.example:25565\r\n\r\n"));
        byte[] response = written(channel);
        assertTrue(new String(response, StandardCharsets.ISO_8859_1).startsWith("HTTP/1.1 200 OK\r\n"));
        assertArrayEquals(PACK.zip(), body(response));
        assertEquals(0, passed(channel).length, "nothing of a web request reaches the game");
        assertFalse(channel.isOpen());
        assertEquals(1, served.get());
    }

    @Test
    void aRequestArrivingInPiecesIsAnswered() {
        EmbeddedChannel channel = channel();
        channel.writeInbound(text("G"));
        channel.writeInbound(text("ET " + PackServer.PATH + " HTTP/1.1\r\n"));
        assertTrue(channel.isOpen(), "waits for the end of the head");
        channel.writeInbound(text("Host: x\r\n\r\n"));
        assertArrayEquals(PACK.zip(), body(written(channel)));
        assertFalse(channel.isOpen());
    }

    @Test
    void otherPathsAndMethodsGetNoPack() {
        EmbeddedChannel other = channel();
        other.writeInbound(text("GET /server.properties HTTP/1.1\r\n\r\n"));
        assertTrue(new String(written(other), StandardCharsets.ISO_8859_1).startsWith("HTTP/1.1 404 "));
        EmbeddedChannel head = channel();
        head.writeInbound(text("HEAD " + PackServer.PATH + " HTTP/1.1\r\n\r\n"));
        byte[] response = written(head);
        assertTrue(new String(response, StandardCharsets.ISO_8859_1).startsWith("HTTP/1.1 200 "));
        assertEquals(0, body(response).length);
        assertEquals(0, served.get());
    }

    @Test
    void anOversizedRequestIsRefused() {
        EmbeddedChannel channel = channel();
        channel.writeInbound(text("GET " + PackServer.PATH + " HTTP/1.1\r\nX: " + "a".repeat(PackHttp.MAX_HEAD)));
        assertTrue(new String(written(channel), StandardCharsets.ISO_8859_1).startsWith("HTTP/1.1 400 "));
        assertFalse(channel.isOpen());
    }

    @Test
    void aGameHandshakePassesUntouched() {
        // length 16, packet 0 (handshake), protocol, host "localhost", port 25565, intent 2, then login start
        byte[] handshake = {16, 0, (byte) 0xF2, 0x05, 9, 'l', 'o', 'c', 'a', 'l', 'h', 'o', 's', 't', 0x63, (byte) 0xDD, 2,
                3, 0, 1, 'A'};
        EmbeddedChannel channel = channel();
        channel.writeInbound(bytes(handshake));
        assertArrayEquals(handshake, passed(channel));
        assertNull(channel.pipeline().get(PackSniffer.class), "the sniffer leaves after the first bytes");
        assertTrue(channel.isOpen());
        assertEquals(0, written(channel).length);
    }

    @Test
    void handshakesThatStartLikeAWebRequestStillPass() {
        // A handshake of length 71 ('G') or 72 ('H') is followed by packet id 0, never 'E'.
        for (byte first : new byte[] {'G', 'H'}) {
            byte[] start = {first, 0, (byte) 0xF2, 0x05, 4};
            EmbeddedChannel whole = channel();
            whole.writeInbound(bytes(start));
            assertArrayEquals(start, passed(whole));

            EmbeddedChannel split = channel();
            split.writeInbound(bytes(first));
            assertEquals(0, passed(split).length, "one byte is not enough to tell");
            split.writeInbound(bytes(0, (byte) 0xF2, 0x05, 4));
            assertArrayEquals(start, passed(split));
            assertTrue(split.isOpen());
        }
    }

    @Test
    void aLegacyPingPassesUntouched() {
        byte[] ping = {(byte) 0xFE, 1, (byte) 0xFA};
        EmbeddedChannel channel = channel();
        channel.writeInbound(bytes(ping));
        assertArrayEquals(ping, passed(channel));
    }

    private static ByteBuf bytes(int... b) {
        byte[] out = new byte[b.length];
        for (int i = 0; i < b.length; i++) {
            out[i] = (byte) b[i];
        }
        return Unpooled.wrappedBuffer(out);
    }
}
