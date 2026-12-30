// 26.2 port: natural mob spawn selection no longer uses an EnvironmentAttribute (that is a 26.3 addition);
// in 26.2 the chunk generator supplies mob spawn lists. Keep this helper as a disabled compatibility shim.
package net.minecraft.server;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.MobSpawnSettings;

public final class Web263SpawnBiomes {
	public static boolean enabled = false;

	private Web263SpawnBiomes() {
	}

	public static void clear() {
	}

	public static MobSpawnSettings naturalMobSpawns(final Level level, final BlockPos pos) {
		return null;
	}
}
