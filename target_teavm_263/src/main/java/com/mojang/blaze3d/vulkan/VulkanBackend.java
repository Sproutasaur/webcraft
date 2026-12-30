package com.mojang.blaze3d.vulkan;

import com.mojang.blaze3d.GLFWErrorCapture;
import com.mojang.blaze3d.shaders.GpuDebugOptions;
import com.mojang.blaze3d.shaders.ShaderSource;
import com.mojang.blaze3d.systems.BackendCreationException;
import com.mojang.blaze3d.systems.GpuBackend;
import com.mojang.blaze3d.systems.GpuDevice;

public class VulkanBackend implements GpuBackend {
	private static final BackendCreationException UNAVAILABLE = new BackendCreationException(
		"Vulkan is not available in a browser", BackendCreationException.Reason.VULKAN_LOADER_MISSING
	);

	public static BackendCreationException checkBackendAvailable() {
		return UNAVAILABLE;
	}

	@Override
	public String getName() {
		return "Vulkan";
	}

	@Override
	public void setWindowHints() {
	}

	@Override
	public void handleWindowCreationErrors(final GLFWErrorCapture.Error error) throws BackendCreationException {
		throw UNAVAILABLE;
	}

	@Override
	public GpuDevice createDevice(final long window, final ShaderSource shaderSource, final GpuDebugOptions debugOptions, final Runnable onError) throws BackendCreationException {
		throw UNAVAILABLE;
	}
}
