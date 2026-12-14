package com.ucucraft.ui.pack;

import java.nio.charset.StandardCharsets;
import java.util.function.Supplier;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;

/**
 * Serves the overlay pack on the game port, so players download it from the address they
 * joined with and no extra port has to be opened. Sits first in each new connection's
 * pipeline and looks at the first two bytes: a Minecraft client starts with a packet length
 * and then packet id 0, a legacy ping with 0xFE, so "GE" (GET) or "HE" (HEAD) can only be a
 * web request. Anything else is handed on untouched and the sniffer leaves the pipeline; a
 * web request gets its answer and the connection is closed. The game's read timeout further
 * down the pipeline still closes a request that never finishes.
 */
public final class PackSniffer extends ChannelInboundHandlerAdapter {

    public static final String NAME = "countries_pack";

    private final Supplier<OverlayPack> pack;
    private final Runnable served;
    private ByteBuf held;
    private boolean http;
    private boolean answered;

    /** served runs once per download, on the network thread. */
    public PackSniffer(Supplier<OverlayPack> pack, Runnable served) {
        this.pack = pack;
        this.served = served;
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        if (!(msg instanceof ByteBuf in)) {
            ctx.fireChannelRead(msg);
            return;
        }
        if (answered) {
            in.release();
            return;
        }
        if (held == null) {
            held = in;
        } else {
            held = Unpooled.wrappedBuffer(held, in);
        }
        if (http) {
            answerWhenComplete(ctx);
            return;
        }
        if (!held.isReadable()) {
            return;
        }
        int start = held.readerIndex();
        byte first = held.getByte(start);
        if (first != 'G' && first != 'H') {
            passOn(ctx);
            return;
        }
        if (held.readableBytes() < 2) {
            return;
        }
        if (held.getByte(start + 1) != 'E') {
            passOn(ctx);
            return;
        }
        http = true;
        answerWhenComplete(ctx);
    }

    private void passOn(ChannelHandlerContext ctx) {
        ByteBuf bytes = held;
        held = null;
        ctx.fireChannelRead(bytes);
        ctx.pipeline().remove(this);
    }

    private void answerWhenComplete(ChannelHandlerContext ctx) {
        int length = held.readableBytes();
        String head = held.toString(held.readerIndex(), Math.min(length, PackHttp.MAX_HEAD), StandardCharsets.ISO_8859_1);
        int end = head.indexOf("\r\n\r\n");
        if (end < 0 && length < PackHttp.MAX_HEAD) {
            return;
        }
        PackHttp.Answer answer = PackHttp.answer(end < 0 ? null : PackHttp.requestLine(head), pack.get());
        release();
        answered = true;
        ctx.channel().config().setAutoRead(false);
        ctx.writeAndFlush(Unpooled.wrappedBuffer(answer.bytes())).addListener(ChannelFutureListener.CLOSE);
        if (answer.download()) {
            served.run();
        }
    }

    private void release() {
        if (held != null) {
            held.release();
            held = null;
        }
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        release();
        ctx.fireChannelInactive();
    }

    @Override
    public void handlerRemoved(ChannelHandlerContext ctx) {
        release();
    }
}
