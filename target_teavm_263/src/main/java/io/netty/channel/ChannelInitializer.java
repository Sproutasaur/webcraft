// minecraft-web by chiikabu (https://github.com/chiikabu)

package io.netty.channel;

public abstract class ChannelInitializer<C extends Channel> extends ChannelInboundHandlerAdapter {
	protected abstract void initChannel(C channel) throws Exception;

	@Override
	@SuppressWarnings("unchecked")
	public void handlerAdded(ChannelHandlerContext ctx) throws Exception {
		System.out.println("[26.3-pl] initializer init begin");
		try {
			this.initChannel((C)ctx.channel());
			System.out.println("[26.3-pl] initializer init end");
		} finally {
			ctx.pipeline().remove(this);
			System.out.println("[26.3-pl] initializer removed");
		}
	}
}
