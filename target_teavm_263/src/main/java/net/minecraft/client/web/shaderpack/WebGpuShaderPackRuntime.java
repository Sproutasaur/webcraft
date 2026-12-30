// 26.2 port: WebGPU shader-pack runtime deferred (was written against 26.3 WebGPU bridge).
// Only the static GLSL helpers and a non-functional ShaderPackBackend stub remain so the WebGL2
// runtime (ShaderPackRuntime) compiles and runs on the 26.2 OpenGL backend.
package net.minecraft.client.web.shaderpack;

import com.mojang.blaze3d.textures.GpuTexture;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class WebGpuShaderPackRuntime implements ShaderPackBackend {
	static final boolean AVAILABLE = false;

	WebGpuShaderPackRuntime(final ShaderPack.Directives directives) {
	}

	// ---- static helpers still used by ShaderPackRuntime ----

	static boolean sameBufferSize(final ShaderPack.BufferSize a, final ShaderPack.BufferSize b) {
		if (a == b) {
			return true;
		}
		if (a == null || b == null) {
			return false;
		}
		return a.relative == b.relative
			&& Float.floatToRawIntBits(a.width) == Float.floatToRawIntBits(b.width)
			&& Float.floatToRawIntBits(a.height) == Float.floatToRawIntBits(b.height);
	}

	static boolean fullscreenWriteNeedsAlt(final int targetIdx, final int drawBufSlot, final int sampledColorMask,
		final int flipMask, final int flipValue, final int outputLocMask, final boolean partialOrMismatch) {
		int bit = 1 << targetIdx;
		if ((sampledColorMask & bit) != 0) {
			return true;
		}
		if ((flipMask & bit) != 0 && (flipValue & bit) == 0) {
			return true;
		}
		if (partialOrMismatch || (outputLocMask & (1 << drawBufSlot)) == 0) {
			return true;
		}
		return false;
	}

	static boolean hasDiscardStatement(final String src) {
		if (src == null || src.isEmpty()) {
			return false;
		}
		int n = src.length();
		boolean inLineComment = false;
		boolean inBlockComment = false;
		for (int i = 0; i < n; i++) {
			char c = src.charAt(i);
			if (inLineComment) {
				if (c == '\n') {
					inLineComment = false;
				}
				continue;
			}
			if (inBlockComment) {
				if (c == '*' && i + 1 < n && src.charAt(i + 1) == '/') {
					inBlockComment = false;
					i++;
				}
				continue;
			}
			if (c == '/' && i + 1 < n) {
				char nxt = src.charAt(i + 1);
				if (nxt == '/') {
					inLineComment = true;
					i++;
					continue;
				}
				if (nxt == '*') {
					inBlockComment = true;
					i++;
					continue;
				}
			}
			if (c == 'd' && i + 7 <= n && src.regionMatches(i, "discard", 0, 7)) {
				boolean before = i == 0 || !Character.isJavaIdentifierPart(src.charAt(i - 1));
				boolean after = i + 7 == n || !Character.isJavaIdentifierPart(src.charAt(i + 7));
				if (before && after) {
					return true;
				}
			}
		}
		return false;
	}

	// ---- ShaderPackBackend stub ----

	@Override public void setCustomShadowResolution(final boolean custom) {}
	@Override public void setCachedPassSources(final Map<String, CachedPassSource> sources) {}
	@Override public Map<String, CachedPassSource> exportFinalPassSources() { return Collections.emptyMap(); }
	@Override public void refreshBlockIds() {}
	@Override public boolean buildBegin(final PackPrograms programs, final Map<String, byte[]> customTextureImages, final Map<String, Integer> customTextureFlags) { return false; }
	@Override public boolean buildBeginStreaming(final PackPrograms programs, final Map<String, byte[]> customTextureImages, final Map<String, Integer> customTextureFlags) { return false; }
	@Override public void submitBuiltEntry(final PackPrograms.BuiltEntry entry) {}
	@Override public void submitRemainingPrelinkLayouts() {}
	@Override public boolean buildStep() { return false; }
	@Override public int buildStepsDone() { return 0; }
	@Override public int buildStepsTotal() { return 0; }
	@Override public int linksStarted() { return 0; }
	@Override public int linksDone() { return 0; }
	@Override public boolean repairStep() { return false; }
	@Override public boolean buildFinish() { return false; }
	@Override public boolean warmupStep() { return false; }
	@Override public int warmupDone() { return 0; }
	@Override public int warmupTotal() { return 0; }
	@Override public Set<String> collectActiveUniformNames() { return Collections.emptySet(); }
	@Override public boolean broken() { return true; }
	@Override public List<String> log() { return Collections.emptyList(); }
	@Override public long targetBytes() { return 0L; }
	@Override public boolean hasWorldProgram() { return false; }
	@Override public boolean hasShadowPass() { return false; }
	@Override public boolean isShadowMode() { return false; }
	@Override public int shadowResolution() { return 0; }
	@Override public float shadowDistance() { return 0.0F; }
	@Override public boolean reuseShadowThisFrame() { return false; }
	@Override public boolean isCurrentWorldProgramMultiDrawReady() { return false; }
	@Override public String describe(final String passName, final ShaderUniforms uniforms) { return "WebGPU backend unavailable in 26.2"; }
	@Override public void beginWorld(final GpuTexture mainColor, final GpuTexture mainDepth, final int width, final int height, final ShaderUniforms uniforms) {}
	@Override public void endWorldPass() {}
	@Override public boolean beginShadow() { return false; }
	@Override public void endShadow() {}
	@Override public boolean beginDepthPrepass() { return false; }
	@Override public void endDepthPrepass() {}
	@Override public void endOpaqueTerrain() {}
	@Override public boolean beforeTranslucent() { return false; }
	@Override public void render(final GpuTexture mainColor, final GpuTexture mainDepth, final int width, final int height, final ShaderUniforms uniforms) {}
	@Override public void close() {}
}
