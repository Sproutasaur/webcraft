#!/usr/bin/env python3
"""Materialize a small set of manually reviewed 26.4 patch rebases.

The normal rebase report only emits byte-exact candidates. This tool contains
explicit source anchors for a few low-risk edits whose 26.4 decompilation
changed enough to invalidate the old offsets. Every recipe requires one exact
anchor and writes only to an isolated generated directory.
"""
import argparse
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]


def _once(source, anchor, replacement, name):
    count = source.count(anchor)
    if count != 1:
        raise ValueError(f"{name}: expected one source anchor, found {count}")
    return source.replace(anchor, replacement)


def _level_loading_screen(source):
    anchor = """   public void update(final LevelLoadTracker loadTracker, final LevelLoadingScreen.Reason reason) {
      this.loadTracker = loadTracker;
      this.reason = reason;
   }
"""
    replacement = anchor + """
   public LevelLoadTracker loadTracker() {
      return this.loadTracker;
   }
"""
    return _once(source, anchor, replacement, "LevelLoadingScreen")


def _active_profiler(source):
    anchor = "         this.paths.clear();\n         this.push(\"root\");"
    return _once(source, anchor, "         this.paths.clear();\n         this.startTimes.clear();\n         this.push(\"root\");", "ActiveProfiler")


def _screenshot(source):
    field_anchor = "   public static final String SCREENSHOT_DIR = \"screenshots\";\n"
    fields = field_anchor + """
   @Nullable
   public static SaveHandler saveHandler;

   @FunctionalInterface
   public interface SaveHandler {
      void save(String fileName, NativeImage image, Consumer<Component> callback);
   }
"""
    source = _once(source, field_anchor, fields, "Screenshot fields")
    write_anchor = "                           image.writeToFile(file);\n"
    write_replacement = """                           Screenshot.SaveHandler handler = saveHandler;
                           if (handler != null) {
                              handler.save(file.getName(), image, callback);
                              return;
                           }

                           image.writeToFile(file);
"""
    return _once(source, write_anchor, write_replacement, "Screenshot save hook")


def _death_screen(source):
    anchor = "      this.minecraft.disconnectWithSavingScreen();"
    replacement = """      if (net.minecraft.client.Minecraft.workerWorldHost != null && net.minecraft.client.Minecraft.workerWorldHost.active()) {
         net.minecraft.client.Minecraft.workerWorldHost.requestStop(new TitleScreen());
      } else {
         this.minecraft.disconnectWithSavingScreen();
      }"""
    return _once(source, anchor, replacement, "DeathScreen")


def _util(source):
    anchor = "   private static final Set<String> ALLOWED_UNTRUSTED_LINK_PROTOCOLS = Set.of(\"http\", \"https\");\n"
    return _once(source, anchor, anchor + "   @Nullable\n   public static Predicate<URI> openUriHandler;\n", "Util open URI hook")


def _data_layer(source):
    field_anchor = "   private int defaultValue;\n"
    additions = """   private int defaultValue;
   private static final byte[][] WEB263_HOMOGENOUS_BYTES = new byte[16][];

   public static DataLayer web263FromNetworkBytes(final byte[] src) {
      if (src.length == 2048) {
         byte first = src[0];
         int lo = first & 15;
         if (lo == ((first >>> 4) & 15)) {
            boolean uniform = true;
            for (int i = 1; i < 2048; i++) {
               if (src[i] != first) {
                  uniform = false;
                  break;
               }
            }
            if (uniform) {
               return new DataLayer(lo);
            }
         }
      }
      return new DataLayer((byte[])src.clone());
   }

   public static DataLayer web263FromOwnedBytes(final byte[] src) {
      if (src.length == 2048) {
         byte first = src[0];
         int lo = first & 15;
         if (lo == ((first >>> 4) & 15)) {
            boolean uniform = true;
            for (int i = 1; i < 2048; i++) {
               if (src[i] != first) {
                  uniform = false;
                  break;
               }
            }
            if (uniform) {
               return new DataLayer(lo);
            }
         }
      }
      return new DataLayer(src);
   }

   public byte[] web263ReadOnlyBytes() {
      if (this.data != null) {
         return this.data;
      }
      int val = this.defaultValue & 15;
      byte[] cached = WEB263_HOMOGENOUS_BYTES[val];
      if (cached == null) {
         cached = new byte[2048];
         if (val != 0) {
            Arrays.fill(cached, packFilled(val));
         }
         WEB263_HOMOGENOUS_BYTES[val] = cached;
      }
      return cached;
   }
"""
    source = _once(source, field_anchor, additions, "DataLayer fields")
    set_anchor = """   private void set(final int index, final int val) {
      byte[] data = this.getData();
      int position = getByteIndex(index);
      int nibble = getNibbleIndex(index);
      int mask = ~(15 << 4 * nibble);
      int valueToSet = (val & 15) << 4 * nibble;
      data[position] = (byte)(data[position] & mask | valueToSet);
   }
"""
    set_replacement = """   private void set(final int index, final int val) {
      int clamped = val & 15;
      if (this.data == null && clamped == this.defaultValue) {
         return;
      }
      byte[] data = this.getData();
      int position = getByteIndex(index);
      int nibble = getNibbleIndex(index);
      int mask = ~(15 << 4 * nibble);
      int valueToSet = clamped << 4 * nibble;
      data[position] = (byte)(data[position] & mask | valueToSet);
   }
"""
    return _once(source, set_anchor, set_replacement, "DataLayer set fast path")


def _particle_engine(source):
    field_anchor = "   private final RandomSource random = RandomSource.create();\n"
    fields = field_anchor + """
   public interface WebParticleAddHook {
      boolean onParticleAdd(ParticleOptions options, double x, double y, double z, double vx, double vy, double vz);
   }
   public static @Nullable WebParticleAddHook webParticleAddHook;
"""
    source = _once(source, field_anchor, fields, "ParticleEngine hook")
    create_anchor = """   ) {
      Particle particle = this.makeParticle(options, x, y, z, xa, ya, za);
"""
    create_replacement = """   ) {
      if (webParticleAddHook != null && webParticleAddHook.onParticleAdd(options, x, y, z, xa, ya, za)) {
         return null;
      }
      Particle particle = this.makeParticle(options, x, y, z, xa, ya, za);
"""
    return _once(source, create_anchor, create_replacement, "ParticleEngine add hook")


def _sound_engine(source):
    anchor = """   public void requestPreload(final Sound sound) {
      this.preloadQueue.add(sound);
   }
"""
    replacement = anchor + """
   public void web263FlushPreloadQueue() {
      if (this.loaded && !this.preloadQueue.isEmpty()) {
         this.soundBuffers.preload(this.preloadQueue).thenRun(this.preloadQueue::clear);
      }
   }
"""
    return _once(source, anchor, replacement, "SoundEngine preload hook")


def _chunk_status_tasks(source):
    """Reapply the generation debug seam at the 26.4 full-chunk boundary.

    The 26.3 patch records a chunk hash immediately after a proto chunk is
    promoted to a level chunk.  26.4 retained this lifecycle boundary while
    changing the surrounding generation stages, so an explicit anchor is
    safer than carrying the old numeric edit offset forward.
    """
    anchor = "            holder.replaceProtoChunk(new ImposterProtoChunk(levelChunk));\n"
    replacement = anchor + """            if (net.minecraft.server.network.PlayerChunkSender.chunkTransportDebug()) {
               ChunkPos debugPos = levelChunk.getPos();
               System.out.println(\"[DEBUG-chunk-hash] chunk=\" + debugPos.x() + \",\" + debugPos.z() + \" hash=\" + net.minecraft.server.network.PlayerChunkSender.web263SectionHash(levelChunk));
            }
"""
    return _once(source, anchor, replacement, "ChunkStatusTasks full-chunk debug hook")


RECIPES = {
    "net/minecraft/client/gui/screens/LevelLoadingScreen": _level_loading_screen,
    "net/minecraft/util/profiling/ActiveProfiler": _active_profiler,
    "net/minecraft/client/Screenshot": _screenshot,
    "net/minecraft/client/gui/screens/DeathScreen": _death_screen,
    "net/minecraft/util/Util": _util,
    "net/minecraft/world/level/chunk/DataLayer": _data_layer,
    "net/minecraft/client/particle/ParticleEngine": _particle_engine,
    "net/minecraft/client/sounds/SoundEngine": _sound_engine,
    "net/minecraft/world/level/chunk/status/ChunkStatusTasks": _chunk_status_tasks,
}


def materialize(raw_dir, output_dir, names=None):
    raw_dir, output_dir = Path(raw_dir), Path(output_dir)
    selected = names or tuple(RECIPES)
    emitted = []
    for name in selected:
        if name not in RECIPES:
            raise ValueError(f"unknown manual recipe {name}")
        source_path = raw_dir / (name + ".java")
        if not source_path.is_file():
            raise FileNotFoundError(source_path)
        generated = RECIPES[name](source_path.read_text(encoding="utf-8"))
        destination = output_dir / ("port264/java/" + name + ".java")
        destination.parent.mkdir(parents=True, exist_ok=True)
        destination.write_text(generated, encoding="utf-8", newline="")
        emitted.append(str(destination).replace("\\", "/"))
    return emitted


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--raw-dir", default=str(ROOT / "build" / "raw264"))
    parser.add_argument("--output-dir", default=str(ROOT / "build" / "rebased264-manual"))
    parser.add_argument("--class", dest="classes", action="append", choices=sorted(RECIPES))
    args = parser.parse_args(argv)
    emitted = materialize(args.raw_dir, args.output_dir, args.classes)
    print(f"MANUAL_REBASE264: emitted {len(emitted)} files under {args.output_dir}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
