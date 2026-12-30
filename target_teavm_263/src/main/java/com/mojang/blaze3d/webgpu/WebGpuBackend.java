// 26.2 port: WebGPU backend is deferred (written against 26.3 renderpearl/SPIRV/WGSL architecture).
// 26.2 uses the browser-ported OpenGL backend (com.mojang.blaze3d.opengl.* over GlApi/WebGL2).
package com.mojang.blaze3d.webgpu;

import com.mojang.blaze3d.textures.GpuTexture;
import org.teavm.jso.typedarrays.Int8Array;

public class WebGpuBackend {
	public static final boolean DEFAULT_ON = false;
	public static final int PROBE_TIMEOUT_MS = 2500;
	public static final int STARTUP_FRAMES = 300;
	public static final int SUSTAINED_ERROR_STREAK = 15;

	public static boolean live() {
		return false;
	}

	public static String reason() {
		return "WebGPU backend is not available in the 26.2 port yet (using WebGL2)";
	}

	public static int override() {
		return 0;
	}

	public static boolean wanted() {
		return false;
	}

	public static boolean claimCanvas() {
		return false;
	}

	public static void fallBackToGl(final String why) {
	}

	public static void startProbe() {
	}

	public static void whenReady(final Runnable next) {
		next.run();
	}

	public static boolean deviceReady() {
		return false;
	}

	public static boolean deviceLost() {
		return false;
	}

	public static void recoverAfterFrameFailure() {
	}

	public static boolean startupHealthy(final int frames) {
		return true;
	}

	public static void reloadWithWebGl(final String why) {
	}

	public static boolean writeTextureDirectJs(final GpuTexture destination, final int x, final int y,
			final int w, final int h, final Int8Array rgba) {
		return false;
	}

	public static boolean writeTextureDirectBytes(final GpuTexture destination, final int x, final int y,
			final int w, final int h, final byte[] rgba) {
		return false;
	}
}
