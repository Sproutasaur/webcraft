// minecraft-web by chiikabu (https://github.com/chiikabu)

package com.mojang.renderpearl.frontend;

import com.mojang.blaze3d.systems.CommandEncoder;

public final class Web263FrontendRecovery {
	private Web263FrontendRecovery() {
	}

	/**
	 * Closes a dangling render pass left open after a mid-frame JS/WASM trap or exception so
	 * subsequent surface presents and frames are not permanently blocked by {@code isInRenderPass}.
	 */
	public static boolean closeOpenRenderPass(CommandEncoder encoder) {
		// 26.2 OpenGL backend has no dangling FrontendCommandEncoder render pass to recover.
		return false;
	}
}
