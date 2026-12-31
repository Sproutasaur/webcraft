// minecraft-web by chiikabu (https://github.com/chiikabu)

package io.netty.handler.codec;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;

public abstract class MessageToByteEncoder<I> extends ChannelOutboundHandlerAdapter {
	protected MessageToByteEncoder() {
	}

	protected MessageToByteEncoder(final Class<? extends I> outboundMessageType) {
	}

	protected MessageToByteEncoder(final boolean preferDirect) {
	}

	protected abstract void encode(ChannelHandlerContext ctx, I msg, ByteBuf out) throws Exception;

	@SuppressWarnings("unchecked")
	public final void callEncodeDirectly(final ChannelHandlerContext ctx, final Object msg, final ByteBuf out) throws Exception {
		this.encode(ctx, (I)msg, out);
	}

	public boolean acceptOutboundMessage(final Object msg) throws Exception {
		return true;
	}

	@Override
	@SuppressWarnings("unchecked")
	public void write(final ChannelHandlerContext ctx, final Object msg, final ChannelPromise promise) throws Exception {
		System.out.println("[26.3-me] write " + this.getClass().getName() + " msg=" + (msg == null ? "null" : msg.getClass().getName()));
		if (msg instanceof net.minecraft.network.UnconfiguredPipelineHandler.InboundConfigurationTask
				|| msg instanceof net.minecraft.network.UnconfiguredPipelineHandler.OutboundConfigurationTask) {
			System.out.println("[26.3-me] config task pass-through " + msg.getClass().getName());
			ctx.write(msg, promise);
			return;
		}
		if (!this.acceptOutboundMessage(msg)) {
			System.out.println("[26.3-me] not accepted");
			ctx.write(msg, promise);
			return;
		}
		ByteBuf out = ctx.alloc().buffer();
		try {
			System.out.println("[26.3-me] encode begin");
			this.encode(ctx, (I)msg, out);
			System.out.println("[26.3-me] encode end bytes=" + out.readableBytes());
		} catch (ClassCastException var6) {
			System.out.println("[26.3-me] CCE bytes=" + out.readableBytes());
			if (out.readableBytes() != 0) {
				out.release();
				throw var6;
			}
			out.release();
			ctx.write(msg, promise);
			System.out.println("[26.3-me] passed through after CCE");
			return;
		} catch (Throwable t) {
			System.out.println("[26.3-me] encode threw " + t);
			out.release();
			throw t;
		}
		ctx.write(out, promise);
	}
}
