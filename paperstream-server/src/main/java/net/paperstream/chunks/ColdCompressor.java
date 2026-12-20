package net.paperstream.chunks;

import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import net.paperstream.PaperStreamConfig;
import org.slf4j.Logger;

public final class ColdCompressor {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final AtomicBoolean RUNNING = new AtomicBoolean();
    private static long ticks;
    private static long nextRun = -1;

    private ColdCompressor() {
    }

    public static void tick(final MinecraftServer server) {
        if (!PaperStreamConfig.coldCompression) return;
        ticks++;
        if (nextRun < 0) nextRun = Math.max(1, PaperStreamConfig.coldCompressionFirstRunMinutes) * 1200L;
        if (ticks < nextRun) return;
        nextRun = ticks + Math.max(1, PaperStreamConfig.coldCompressionIntervalMinutes) * 1200L;
        if (!server.getPlayerList().getPlayers().isEmpty() || !RUNNING.compareAndSet(false, true)) return;
        final int olderThan = (int) (System.currentTimeMillis() / 1000L) - PaperStreamConfig.coldCompressionAfterDays * 86400;
        final java.util.List<ServerLevel> levels = new java.util.ArrayList<>();
        server.getAllLevels().forEach(levels::add);
        Thread.ofVirtual().name("PaperStream cold compression").start(() -> {
            int files = 0;
            int chunks = 0;
            long saved = 0;
            LOGGER.info("[PaperStream] Cold compression started: packing chunks untouched for {}+ days with zstd", PaperStreamConfig.coldCompressionAfterDays);
            try {
                for (final ServerLevel level : levels) {
                    final int chunksBefore = chunks;
                    final long savedBefore = saved;
                    final RegionFileStorage storage = level.getChunkSource().chunkMap.moonrise$getRegionStorage();
                    for (final Path file : regionFiles(storage.paperstream$folder())) {
                        // abbrechen sobald jemand joint
                        if (!server.getPlayerList().getPlayers().isEmpty() || !server.isRunning()) {
                            LOGGER.info("[PaperStream] Cold compression paused, a player joined. Continues on the next empty run");
                            return;
                        }
                        final String[] parts = file.getFileName().toString().split("\\.");
                        final int rx = Integer.parseInt(parts[1]);
                        final int rz = Integer.parseInt(parts[2]);
                        final long before = Files.size(file);
                        final RegionFile region = storage.moonrise$getRegionFileIfExists(rx << 5, rz << 5);
                        if (region == null) continue;
                        final int done = region.paperstream$repack(RegionFileVersion.VERSION_ZSTD, olderThan, -1);
                        if (done > 0) {
                            files++;
                            chunks += done;
                            saved += before - Files.size(file);
                        }
                    }
                    if (chunks > chunksBefore) {
                        LOGGER.info("[PaperStream] {}: packed {} chunks, saved {} KB", level.getWorld().getName(), chunks - chunksBefore, (saved - savedBefore) / 1024);
                    }
                }
            } catch (final Throwable t) {
                LOGGER.warn("[PaperStream] Cold compression stopped", t);
            } finally {
                RUNNING.set(false);
                LOGGER.info("[PaperStream] Cold compression done: {} chunks in {} region files packed, saved {} KB", chunks, files, saved / 1024);
            }
        });
    }

    // alles zstd zurueck auf das normale Format, damit Paper und Vanilla die Welt lesen koennen
    public static void decompress(final MinecraftServer server, final java.util.function.Consumer<String> reply) {
        if (!RUNNING.compareAndSet(false, true)) {
            reply.accept("A repack is already running, try again in a moment.");
            return;
        }
        final RegionFileVersion target = RegionFileVersion.getSelected() == RegionFileVersion.VERSION_ZSTD ? RegionFileVersion.VERSION_LZ4 : RegionFileVersion.getSelected();
        final java.util.List<ServerLevel> levels = new java.util.ArrayList<>();
        server.getAllLevels().forEach(levels::add);
        reply.accept("Unpacking all zstd chunks (format id " + target.getId() + ")...");
        Thread.ofVirtual().name("PaperStream decompress").start(() -> {
            int chunks = 0;
            try {
                for (final ServerLevel level : levels) {
                    final RegionFileStorage storage = level.getChunkSource().chunkMap.moonrise$getRegionStorage();
                    for (final Path file : regionFiles(storage.paperstream$folder())) {
                        final String[] parts = file.getFileName().toString().split("\\.");
                        final RegionFile region = storage.moonrise$getRegionFileIfExists(Integer.parseInt(parts[1]) << 5, Integer.parseInt(parts[2]) << 5);
                        if (region != null) chunks += Math.max(0, region.paperstream$repack(target, Integer.MAX_VALUE, RegionFileVersion.VERSION_ZSTD.getId()));
                    }
                }
                final String done = "Done: " + chunks + " chunks unpacked. Turn off chunks.cold-compression.enabled before switching to Paper, or new cold chunks get packed again.";
                LOGGER.info("[PaperStream] {}", done);
                reply.accept(done);
            } catch (final Throwable t) {
                LOGGER.warn("[PaperStream] Decompress failed", t);
                reply.accept("Decompress failed, see console.");
            } finally {
                RUNNING.set(false);
            }
        });
    }

    private static java.util.List<Path> regionFiles(final Path dir) throws java.io.IOException {
        if (dir == null || !Files.isDirectory(dir)) return java.util.List.of();
        try (Stream<Path> s = Files.list(dir)) {
            return s.filter(p -> p.getFileName().toString().matches("r\\.-?\\d+\\.-?\\d+\\.mca")).toList();
        }
    }
}
