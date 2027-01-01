package net.paperstream.chunks;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import net.paperstream.PaperStreamConfig;
import net.paperstream.chunk.WorkerPriority;
import org.slf4j.Logger;

public final class ColdCompressor {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final AtomicBoolean RUNNING = new AtomicBoolean();
    // zlib: fast so klein wie zstd, aber Paper und Vanilla koennen es lesen
    private static final RegionFileVersion TARGET = RegionFileVersion.VERSION_DEFLATE;
    private static final int ZSTD = RegionFileVersion.VERSION_ZSTD.getId();
    private static final long EMPTY_MILLIS = 60_000L;
    private static final int MAX_FAILURES = 5;

    private record Seen(long modified, int newestSave, boolean done) {
    }

    // alles ab hier nur im eigenen Thread
    private static final Map<Path, Seen> SEEN = new HashMap<>();
    private static ScheduledExecutorService executor;
    private static long nextRun;
    private static long emptySince;
    private static boolean firstRun = true;

    private ColdCompressor() {
    }

    // eigener Takt statt Server-Ticks: ein leerer Server darf pausieren (pause-when-empty-seconds)
    public static void tick(final MinecraftServer server) {
        if (!PaperStreamConfig.coldCompression || executor != null) {
            return;
        }
        nextRun = System.currentTimeMillis() + Math.max(1, PaperStreamConfig.coldCompressionFirstRunMinutes) * 60_000L;
        executor = Executors.newSingleThreadScheduledExecutor(run -> {
            final Thread thread = new Thread(WorkerPriority.wrap(run), "PaperStream cold compression");
            thread.setDaemon(true);
            return thread;
        });
        executor.scheduleWithFixedDelay(() -> check(server), 10, 10, TimeUnit.SECONDS);
    }

    private static void check(final MinecraftServer server) {
        final long now = System.currentTimeMillis();
        if (!PaperStreamConfig.coldCompression || !isEmpty(server)) {
            emptySince = 0;
            return;
        }
        if (emptySince == 0) {
            emptySince = now;
        }
        if (now < nextRun || now - emptySince < EMPTY_MILLIS || !RUNNING.compareAndSet(false, true)) {
            return;
        }
        boolean finished = true;
        try {
            finished = run(server);
        } catch (final Throwable t) {
            LOGGER.warn("[PaperStream] Cold compression stopped", t);
        } finally {
            RUNNING.set(false);
            // abgebrochen: geht weiter, sobald wieder eine Minute niemand da ist
            nextRun = finished ? System.currentTimeMillis() + Math.max(1, PaperStreamConfig.coldCompressionIntervalMinutes) * 60_000L : 0;
        }
    }

    private static boolean run(final MinecraftServer server) {
        final int olderThan = (int) (System.currentTimeMillis() / 1000L) - PaperStreamConfig.coldCompressionAfterDays * 86400;
        final BooleanSupplier abort = () -> !isEmpty(server);
        int checked = 0;
        int files = 0;
        int chunks = 0;
        int failures = 0;
        long saved = 0;
        for (final ServerLevel level : levels(server)) {
            final RegionFileStorage storage = level.getChunkSource().chunkMap.moonrise$getRegionStorage();
            int levelChunks = 0;
            long levelSaved = 0;
            for (final Path file : regionFiles(storage.paperstream$folder())) {
                if (abort.getAsBoolean()) {
                    if (server.isRunning()) {
                        LOGGER.info("[PaperStream] Cold compression paused after {} chunks, a player joined. It goes on when nobody is online", chunks + levelChunks);
                    }
                    return false;
                }
                checked++;
                long modified = 0;
                try {
                    modified = Files.getLastModifiedTime(file).toMillis();
                    final Seen seen = SEEN.get(file);
                    if (seen != null && seen.modified == modified && (seen.done || seen.newestSave > olderThan)) {
                        continue;
                    }
                    final int newestSave = newestSave(file);
                    if (newestSave > olderThan) {
                        SEEN.put(file, new Seen(modified, newestSave, false));
                        continue;
                    }
                    final long before = Files.size(file);
                    final int packed = repack(storage, file, olderThan, -1, abort);
                    if (packed < 0) {
                        continue;
                    }
                    if (packed > 0) {
                        files++;
                        levelChunks += packed;
                        levelSaved += before - Files.size(file);
                    }
                    SEEN.put(file, new Seen(Files.getLastModifiedTime(file).toMillis(), newestSave, true));
                } catch (final IOException | RuntimeException e) {
                    LOGGER.warn("[PaperStream] Could not pack {}, it stays as it is", file, e);
                    SEEN.put(file, new Seen(modified, 0, true));
                    if (++failures >= MAX_FAILURES) {
                        LOGGER.warn("[PaperStream] Too many errors, cold compression tries again later");
                        return true;
                    }
                }
            }
            if (levelChunks > 0) {
                LOGGER.info("[PaperStream] {}: packed {} chunks, saved {} KB", level.getWorld().getName(), levelChunks, levelSaved / 1024);
            }
            chunks += levelChunks;
            saved += levelSaved;
        }
        if (chunks > 0 || firstRun) {
            LOGGER.info("[PaperStream] Cold compression done: {} of {} region files packed, {} chunks, saved {} KB", files, checked, chunks, saved / 1024);
        }
        firstRun = false;
        return true;
    }

    // alte zstd-Chunks (1.4.0/1.4.1) auf zlib umstellen, damit Paper und Vanilla die Welt lesen koennen
    public static void decompress(final MinecraftServer server, final Consumer<String> reply) {
        if (RegionFileVersion.getSelected() == RegionFileVersion.VERSION_ZSTD) {
            reply.accept("New chunks are still saved as zstd. Set chunks.region-compression to lz4 first.");
            return;
        }
        if (!RUNNING.compareAndSet(false, true)) {
            reply.accept("Cold compression is running right now, try again in a moment.");
            return;
        }
        reply.accept("Converting all zstd chunks to zlib, players can keep playing...");
        final Thread thread = new Thread(() -> {
            int chunks = 0;
            int left = 0;
            try {
                for (final ServerLevel level : levels(server)) {
                    final RegionFileStorage storage = level.getChunkSource().chunkMap.moonrise$getRegionStorage();
                    for (final Path file : regionFiles(storage.paperstream$folder())) {
                        if (zstdChunks(file) == 0) {
                            continue;
                        }
                        chunks += convert(server, storage, file);
                        left += zstdChunks(file);
                    }
                }
                final String done = left == 0
                    ? "Done: " + chunks + " chunks converted, no zstd chunks left. Paper and vanilla can open this world."
                    : "Converted " + chunks + " chunks, but " + left + " are still zstd. Do NOT switch to Paper yet, run /paperstream decompress again.";
                LOGGER.info("[PaperStream] {}", done);
                reply.accept(done);
            } catch (final Throwable t) {
                LOGGER.warn("[PaperStream] Converting zstd chunks failed", t);
                reply.accept("Failed, do NOT switch to Paper yet. See the console.");
            } finally {
                RUNNING.set(false);
            }
        }, "PaperStream decompress");
        thread.setDaemon(true);
        thread.start();
    }

    private static int convert(final MinecraftServer server, final RegionFileStorage storage, final Path file) throws IOException {
        for (int attempt = 0; attempt < 10 && server.isRunning(); attempt++) {
            final RegionFile region = region(storage, file);
            if (region == null) {
                return 0;
            }
            final int done;
            if (attempt < 5) {
                done = region.paperstream$repack(TARGET, Integer.MAX_VALUE, ZSTD, () -> !server.isRunning());
            } else {
                // hier wird staendig gespeichert, dann eben mit Lock
                synchronized (region) {
                    done = region.paperstream$repack(TARGET, Integer.MAX_VALUE, ZSTD, () -> !server.isRunning());
                }
            }
            if (done >= 0) {
                return done;
            }
        }
        return 0;
    }

    private static int repack(final RegionFileStorage storage, final Path file, final int olderThan, final int onlyFrom, final BooleanSupplier abort) throws IOException {
        final RegionFile region = region(storage, file);
        return region == null ? 0 : region.paperstream$repack(TARGET, olderThan, onlyFrom, abort);
    }

    private static RegionFile region(final RegionFileStorage storage, final Path file) throws IOException {
        final String[] parts = file.getFileName().toString().split("\\.");
        return storage.moonrise$getRegionFileIfExists(Integer.parseInt(parts[1]) << 5, Integer.parseInt(parts[2]) << 5);
    }

    private static boolean isEmpty(final MinecraftServer server) {
        return server.isRunning() && server.getPlayerList().getPlayers().isEmpty();
    }

    private static List<ServerLevel> levels(final MinecraftServer server) {
        final List<ServerLevel> levels = new ArrayList<>();
        server.getAllLevels().forEach(levels::add);
        return levels;
    }

    private static int newestSave(final Path file) throws IOException {
        final ByteBuffer header = header(file);
        int newest = 0;
        for (int i = 0; header != null && i < 1024; i++) {
            if (header.getInt(i * 4) != 0) {
                newest = Math.max(newest, header.getInt(4096 + i * 4));
            }
        }
        return newest;
    }

    private static int zstdChunks(final Path file) throws IOException {
        final ByteBuffer header = header(file);
        if (header == null) {
            return 0;
        }
        int found = 0;
        try (FileChannel in = FileChannel.open(file, StandardOpenOption.READ)) {
            for (int i = 0; i < 1024; i++) {
                final int offset = header.getInt(i * 4);
                if (offset == 0) {
                    continue;
                }
                final ByteBuffer version = ByteBuffer.allocate(1);
                in.read(version, (offset >>> 8) * 4096L + 4L);
                if ((version.get(0) & 0x7F) == ZSTD) {
                    found++;
                }
            }
        }
        return found;
    }

    private static ByteBuffer header(final Path file) throws IOException {
        try (FileChannel in = FileChannel.open(file, StandardOpenOption.READ)) {
            final ByteBuffer header = ByteBuffer.allocate(8192);
            while (header.hasRemaining() && in.read(header, header.position()) > 0) {
                // bis der Kopf voll ist
            }
            return header.hasRemaining() ? null : header;
        }
    }

    // raeumt nebenbei Reste eines abgebrochenen Laufs weg, es laeuft immer nur einer
    private static List<Path> regionFiles(final Path folder) {
        final List<Path> files = new ArrayList<>();
        if (folder == null || !Files.isDirectory(folder)) {
            return files;
        }
        try (Stream<Path> list = Files.list(folder)) {
            for (final Path path : (Iterable<Path>) list::iterator) {
                final String name = path.getFileName().toString();
                if (name.matches("r\\.-?\\d+\\.-?\\d+\\.mca")) {
                    files.add(path);
                } else if (name.endsWith(".mca.pstmp") || name.endsWith(".mca.psbak.tmp")) {
                    Files.deleteIfExists(path);
                }
            }
        } catch (final IOException e) {
            LOGGER.warn("[PaperStream] Could not list {}", folder, e);
        }
        return files;
    }
}
