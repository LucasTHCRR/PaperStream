package net.paperstream;

import com.mojang.logging.LogUtils;
import java.io.File;
import java.io.IOException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.slf4j.Logger;

/**
 * Reads paperstream.yml. Every patch has its own switch here.
 */
public final class PaperStreamConfig {

    private static final Logger LOGGER = LogUtils.getClassLogger();
    private static final File FILE = new File("paperstream.yml");

    public static ConfigProfile profile = ConfigProfile.MEDIUM;

    // chunks.region-compression
    public static String regionCompression = "lz4";

    // chunks.directional-loading
    public static boolean directionalLoading = true;
    public static double directionalBias = 0.6D;
    public static int directionalInnerRadius = 2;

    // chunks.prefetch
    public static boolean prefetch = false;
    public static double prefetchMinSpeed = 0.5D;
    public static int prefetchLookahead = 6;
    public static int prefetchMaxPerSecond = 40;
    public static int prefetchTicketTicks = 300;

    // chunks.pregen
    public static int pregenMaxConcurrent = 16;
    public static double pregenPauseAboveMspt = 45.0D;

    // entities.activation-check-interval
    public static int activationCheckInterval = 1;

    // entities.villager-brain-interval
    public static int villagerBrainInterval = 1;

    // entities.tick-throttle
    public static boolean entityThrottle = true;
    public static double entityThrottleNear = 32.0D;
    public static double entityThrottleFar = 56.0D;
    public static double entityThrottleLagMspt = 40.0D;
    // report
    public static boolean reportHint = true;
    public static double reportHintMspt = 50.0D;
    public static String reportUrl = "https://reports.paperstream.dev";
    // updates
    public static boolean updateCheck = true;
    public static boolean updateAutoDownload = false;
    // paperchunks.idle-pregen
    public static boolean idlePregen = false;
    public static int idlePregenRadius = 8;
    public static int idlePregenAhead = 16;
    public static int idlePregenMaxConcurrent = 4;
    public static int idlePregenMaxPerSecond = 40;
    public static double idlePregenMaxMspt = 25.0D;
    // entities.ai-throttle
    public static boolean aiThrottle = true;
    public static double aiThrottleStart = 32.0D;
    public static int aiThrottleMaxInterval = 2;

    // chunks.fast-travel
    public static boolean fastTravelSim = false;
    public static double fastTravelMinSpeed = 1.2D;
    public static int fastTravelSimDistance = 3;
    public static int fastTravelRestoreTicks = 60;

    // chunks.flight
    public static boolean flightNeverWait = true;
    public static boolean flightLookAhead = true;

    // chunks.near-first
    public static boolean nearFirst = true;

    // chunks.send-budget-ms
    public static double chunkSendBudgetMs = 0.0D;

    // chunks.generation-boost
    public static double genBoost = 2.0D;

    // world.lag-protection
    public static boolean lagProtection = true;
    public static double lagProtectionMspt = 45.0D;

    // entities.pathfinding
    public static boolean pathBudget = true;
    public static int pathBudgetPerTick = 80;

    // world.explosions
    public static int explosionsPerChunk = 32;

    // memory
    public static boolean memoryBrake = true;
    public static int memoryBrakePercent = 85;
    public static boolean memoryReleaseEmpty = true;
    public static int memoryReleaseAfterSeconds = 120;
    public static boolean memoryTrim = true;
    public static String garbageCollector = "g1";
    public static int zgcSoftMaxGb = 4;
    public static int zgcMaxGb = 8;
    public static boolean coldCompression = false;
    public static int coldCompressionAfterDays = 3;
    public static int coldCompressionFirstRunMinutes = 2;
    public static int coldCompressionIntervalMinutes = 10;

    // items.guard
    public static boolean itemGuard = true;
    public static int itemGuardMaxSizeKb = 64;
    public static int itemGuardMaxNesting = 3;
    public static boolean itemGuardNotify = true;

    // world.redstone-clocks
    public static boolean redstoneGuard = true;
    public static int redstoneMaxPerSecond = 400;
    public static int redstoneTriggerSeconds = 10;
    public static int redstoneThrottledPerSecond = 40;
    public static int redstoneCooldownSeconds = 60;
    public static boolean redstoneNotifyOps = true;

    // entities.item-piles
    public static boolean itemPiles = true;
    public static int itemPilesMaxPerBlock = 64;
    public static int itemPilesInterval = 20;
    public static int itemPilesSettleTicks = 100;

    // chunks.worker-priority, chunks.lag-generation-factor
    public static int workerNice = 5;
    public static double lagGenerationFactor = 0.5D;

    // chunks.unload
    public static int unloadDelayTicks = 200;
    public static int unloadMinPerTick = 50;
    public static double unloadFractionPerTick = 0.05D;

    // chunks.fresh-chunks
    public static boolean freshChunks = true;
    public static int freshChunksWarmupTicks = 100;
    public static int freshChunksPlayerRadius = 2;

    // startup.plugin-check
    public static boolean pluginCheck = true;

    // entities.stack-guard
    public static boolean entityStackGuard = true;
    public static int entityStackPerBlock = 8;
    public static int entityStackPerChunk = 96;
    public static String entityStackMessage = "<red>Too many of these in one spot.";

    // beta.sleeping-hoppers
    public static boolean sleepingHoppers = false;
    public static int sleepingHoppersMaxTicks = 20;

    // beta.skip-unchanged-chunk-saves
    public static boolean skipUnchangedChunkSaves = false;

    // world.hide-seed
    public static boolean hideSeed = false;
    public static long hideSeedSecret = 0L;

    // world.idle
    public static boolean idleMode = true;
    public static int idleAfterSeconds = 60;

    public static boolean proxyLink = false;
    public static boolean proxyConfigureForwarding = false;
    public static boolean proxyAllowRestart = false;
    public static boolean proxyAnnounceShutdown = true;
    public static int proxyLinkShutdownWait = 5;
    public static java.util.List<String> proxyExecAllowed = java.util.List.of();

    private PaperStreamConfig() {
    }

    public static void load() {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(FILE);
        if (!yaml.contains("profile")) {
            // New file or one from before profiles: keep every value as it is and call it medium.
            final YamlConfiguration sorted = new YamlConfiguration();
            sorted.set("profile", ConfigProfile.MEDIUM.id);
            sorted.set("profile-applied", ConfigProfile.MEDIUM.id);
            for (final String key : yaml.getKeys(false)) {
                sorted.set(key, yaml.get(key));
            }
            yaml = sorted;
        }
        yaml.options().setHeader(java.util.List.of(
            "PaperStream configuration",
            "Every feature can be switched off on its own."
        ));

        final String profileName = yaml.getString("profile", ConfigProfile.MEDIUM.id);
        ConfigProfile chosen = ConfigProfile.byId(profileName);
        if (chosen == null) {
            LOGGER.warn("Unknown profile '{}' in paperstream.yml, using the values from the file (custom)", profileName);
            chosen = ConfigProfile.CUSTOM;
        }
        if (chosen != ConfigProfile.CUSTOM && !chosen.id.equals(yaml.getString("profile-applied"))) {
            for (final java.util.Map.Entry<String, Object> entry : chosen.settings().entrySet()) {
                yaml.set(entry.getKey(), entry.getValue());
            }
            LOGGER.info("PaperStream profile '{}' applied: {}", chosen.id, chosen.description);
        } else if (chosen != ConfigProfile.CUSTOM) {
            // settings added by an update after the profile was chosen get the profile's value, not the medium default
            for (final java.util.Map.Entry<String, Object> entry : chosen.settings().entrySet()) {
                if (!yaml.contains(entry.getKey())) {
                    yaml.set(entry.getKey(), entry.getValue());
                }
            }
        }
        // Die Villager-Drossel hat Trading Halls kaputt gemacht: alte Profilwerte (20, 40) einmalig auf aus, eigene Werte bleiben.
        final java.util.List<String> fixes = new java.util.ArrayList<>(yaml.getStringList("config-fixes"));
        if (!fixes.contains("villager-brain-off")) {
            final int oldInterval = yaml.getInt("entities.villager-brain-interval", 1);
            if (oldInterval == 20 || oldInterval == 40) {
                yaml.set("entities.villager-brain-interval", 1);
                LOGGER.info("entities.villager-brain-interval {} -> 1: the villager brain throttle is off by default now, it made villagers restock, take job sites and sleep unreliably", oldInterval);
            }
            fixes.add("villager-brain-off");
            yaml.set("config-fixes", fixes);
            yaml.setComments("config-fixes", java.util.List.of("Written by PaperStream, do not change."));
        }
        profile = chosen;
        yaml.set("profile-applied", chosen.id);
        yaml.setComments("profile", java.util.List.of(
            "low = light touch, close to Paper. medium = balanced (default). performance = for weak servers, saves the most CPU.",
            "custom = nothing is changed. Switching writes the profile's values below once, afterwards every value can still be changed by hand.",
            "Switch live with /paperstream profile <name>. The chunk worker threads (when worker-threads is -1 in paper-global.yml) follow after a restart."
        ));
        yaml.setComments("profile-applied", java.util.List.of("Written by PaperStream, do not change."));

        regionCompression = string(yaml, "chunks.region-compression", regionCompression,
            "Compression for newly written chunks: lz4, lz4hc, deflate, none or keep (use server.properties). lz4hc makes the world about 14% smaller than lz4 but generating new chunks is about 10% slower. Old chunks stay readable.");

        directionalLoading = bool(yaml, "chunks.directional-loading.enabled", directionalLoading,
            "Load and send chunks in front of the player before the ones behind.");
        directionalBias = number(yaml, "chunks.directional-loading.bias", directionalBias,
            "0 = plain distance order, 0.9 = strongly prefer the view/movement direction.");
        directionalInnerRadius = integer(yaml, "chunks.directional-loading.inner-radius", directionalInnerRadius,
            "Chunks within this radius always load first, regardless of direction.");

        prefetch = bool(yaml, "chunks.prefetch.enabled", prefetch,
            "Generate chunks ahead of fast moving players (elytra, boats, sprinting).");
        prefetchMinSpeed = number(yaml, "chunks.prefetch.min-speed", prefetchMinSpeed,
            "Minimum horizontal speed in blocks per tick before prefetching starts.");
        prefetchLookahead = integer(yaml, "chunks.prefetch.lookahead-chunks", prefetchLookahead,
            "How many chunks beyond the view distance get prepared.");
        prefetchMaxPerSecond = integer(yaml, "chunks.prefetch.max-per-second", prefetchMaxPerSecond,
            "Upper limit of prefetched chunks per player and second.");
        prefetchTicketTicks = integer(yaml, "chunks.prefetch.keep-loaded-ticks", prefetchTicketTicks,
            "How long a prefetched chunk stays loaded when nobody reaches it.");

        pregenMaxConcurrent = integer(yaml, "chunks.pregen.max-concurrent", pregenMaxConcurrent,
            "Chunks generated at the same time by /paperstream pregen.");
        pregenPauseAboveMspt = number(yaml, "chunks.pregen.pause-above-mspt", pregenPauseAboveMspt,
            "Pregeneration pauses while the average MSPT is above this value.");

        fastTravelSim = bool(yaml, "chunks.fast-travel.enabled", fastTravelSim,
            "Off by default because it changes how the world behaves: while a player flies fast, only a small area around them ticks (mobs, crops, redstone). View distance stays the same.");
        fastTravelMinSpeed = number(yaml, "chunks.fast-travel.min-speed", fastTravelMinSpeed,
            "Horizontal speed in blocks per tick from which a player counts as fast (1.2 = 24 blocks per second).");
        fastTravelSimDistance = integer(yaml, "chunks.fast-travel.simulation-distance", fastTravelSimDistance,
            "Simulation distance in chunks for fast players.");
        fastTravelRestoreTicks = integer(yaml, "chunks.fast-travel.restore-after-ticks", fastTravelRestoreTicks,
            "Ticks a player has to be slow again before the normal simulation distance comes back.");
        flightNeverWait = bool(yaml, "chunks.flight.never-wait-for-chunks", flightNeverWait,
            "A fast player never makes the server wait for a chunk. In creative flight, as spectator or high up with an elytra, a chunk that is not there yet counts as air until it is loaded. Close to the ground with an elytra or in a vehicle, the player is held at the edge until the chunk is there. Plugins still get the real chunk.");
        flightLookAhead = bool(yaml, "chunks.flight.look-ahead", flightLookAhead,
            "While a player flies fast, the chunks on their flight path are generated first, chunks they already passed are dropped, and only as many are started as the machine can finish in time. Needs directional-loading.");
        nearFirst = bool(yaml, "chunks.near-first", nearFirst,
            "New chunks right around a player go before all others (after a teleport, a landing or a join), so the ground under the player is there sooner.");
        chunkSendBudgetMs = number(yaml, "chunks.send-budget-ms", chunkSendBudgetMs,
            "Main thread milliseconds per tick for building chunk packets. Keeps MSPT flat while chunks load fast. 0 = no limit.");
        genBoost = number(yaml, "chunks.generation-boost", genBoost,
            "Fast moving players may generate this many times more chunks at once, as long as the world is not lagging. 1 = off.");

        lagProtection = bool(yaml, "world.lag-protection.enabled", lagProtection,
            "While a world is slow: half pathfinding budget and natural spawning only every 2nd tick, for that world only.");
        lagProtectionMspt = number(yaml, "world.lag-protection.mspt", lagProtectionMspt,
            "5 second average MSPT of a world from which on it counts as lagging.");

        pathBudget = bool(yaml, "entities.pathfinding.budget-enabled", pathBudget,
            "Limit new path calculations per world and tick. Mobs that hit the limit simply retry a moment later.");
        pathBudgetPerTick = integer(yaml, "entities.pathfinding.max-per-tick", pathBudgetPerTick,
            "New paths per world and tick. Mobs chasing an entity get twice this.");

        explosionsPerChunk = integer(yaml, "world.explosions.max-per-chunk-per-tick", explosionsPerChunk,
            "Explosions beyond this in one chunk and tick are dropped (TNT cannons, creeper farms). 0 = no limit.");

        memoryBrake = bool(yaml, "memory.unload-brake.enabled", memoryBrake,
            "While the heap is nearly full, chunks players left are unloaded right away and faster, instead of being kept for chunks.unload.delay-seconds.");
        memoryBrakePercent = integer(yaml, "memory.unload-brake.heap-percent", memoryBrakePercent,
            "Live heap (what is still used after a garbage collection) in percent of -Xmx from which the brake starts. It stops 10 points below.");
        memoryReleaseEmpty = bool(yaml, "memory.release-when-empty.enabled", memoryReleaseEmpty,
            "When nobody is online, clean up the heap once so Java can give unused memory back to the system and the panel shows less RAM. Only works when -Xms is lower than -Xmx.");
        memoryReleaseAfterSeconds = integer(yaml, "memory.release-when-empty.after-seconds", memoryReleaseAfterSeconds,
            "How long the server has to be empty first.");
        memoryTrim = bool(yaml, "memory.trim.enabled", memoryTrim,
            "Gives unused heap back to the system while players are online too: a garbage collection runs at least every 2 minutes and the heap shrinks when more than 40 % is free (Java keeps up to 70 %). Costs a little CPU. Only works with G1 and when -Xms is lower than -Xmx. Settings you set yourself as JVM flags are left alone.");
        garbageCollector = string(yaml, "memory.garbage-collector", garbageCollector,
            "g1 or zgc. zgc keeps garbage collection pauses below about 1 ms instead of 20-50 ms, so the tick spikes from GC go away, but it needs a bit more CPU and RAM. Takes effect after a restart: PaperStream restarts the JVM once with -XX:+UseZGC, so it also works on hosts that do not let you change JVM flags. Another collector you set yourself as JVM flag (not G1) is left alone.");
        zgcSoftMaxGb = integer(yaml, "memory.zgc-soft-max-gb", zgcSoftMaxGb,
            "Only with zgc: the heap size in GB that ZGC tries to stay under, so the panel shows less RAM. It still grows past it when the server really needs more, up to -Xmx. 0 = no limit. Changes apply live.");
        zgcMaxGb = integer(yaml, "memory.zgc-max-gb", zgcMaxGb,
            "Only with zgc: hard heap limit in GB, set as -Xmx when the JVM restarts with ZGC. Without it ZGC can take almost all RAM of the machine on hosts without a memory limit. An -Xmx you set yourself is left alone. Takes effect after a restart.");

        coldCompression = bool(yaml, "chunks.cold-compression.enabled", coldCompression,
            "While nobody is online, region files whose chunks were not saved for a while get packed with zlib instead of lz4, about 25 to 30 % smaller. Paper, vanilla and other forks can read them. A region is never locked while it is packed, joining players do not have to wait. Chunks that 1.4.0 or 1.4.1 packed with zstd are converted too.");
        coldCompressionAfterDays = integer(yaml, "chunks.cold-compression.after-days", coldCompressionAfterDays,
            "Days since the last save before a region file counts as cold.");
        coldCompressionFirstRunMinutes = integer(yaml, "chunks.cold-compression.first-run-minutes", coldCompressionFirstRunMinutes,
            "Minutes after startup before the first run. Only runs while nobody is online.");
        coldCompressionIntervalMinutes = integer(yaml, "chunks.cold-compression.interval-minutes", coldCompressionIntervalMinutes,
            "Minutes between later runs.");

        itemGuard = bool(yaml, "items.guard.enabled", itemGuard,
            "Refuse creative inventory items that carry huge amounts of data (\"server killer\" chests full of filled shulkers). Survival players cannot build such items.");
        itemGuardMaxSizeKb = integer(yaml, "items.guard.max-size-kb", itemGuardMaxSizeKb,
            "Largest item data in KB a creative item may carry. A full shulker of named, enchanted items stays far below.");
        itemGuardMaxNesting = integer(yaml, "items.guard.max-nesting", itemGuardMaxNesting,
            "How deep filled containers may be nested in one item. 1 = shulker with items, 2 = bundle in a shulker, 3 = bundle in a bundle in a shulker.");
        itemGuardNotify = bool(yaml, "items.guard.notify", itemGuardNotify,
            "Tell players with the permission paperstream.notify.items when an item was refused.");

        redstoneGuard = bool(yaml, "world.redstone-clocks.enabled", redstoneGuard,
            "Slow down redstone clocks that run far faster than any farm (lag machines). Nothing gets broken, the chunk only gets fewer redstone updates.");
        redstoneMaxPerSecond = integer(yaml, "world.redstone-clocks.max-per-second", redstoneMaxPerSecond,
            "Redstone component updates (repeaters, comparators, observers, torches, pistons, ...) per chunk and second that still count as normal.");
        redstoneTriggerSeconds = integer(yaml, "world.redstone-clocks.trigger-seconds", redstoneTriggerSeconds,
            "A chunk has to stay above the limit this many seconds in a row before it gets slowed down. Short bursts like a big piston door never trigger.");
        redstoneThrottledPerSecond = integer(yaml, "world.redstone-clocks.throttled-per-second", redstoneThrottledPerSecond,
            "Redstone updates per second a slowed down chunk still gets. The rest waits for the next second.");
        redstoneCooldownSeconds = integer(yaml, "world.redstone-clocks.cooldown-seconds", redstoneCooldownSeconds,
            "How long a chunk stays slowed down. It starts again while the clock keeps running.");
        redstoneNotifyOps = bool(yaml, "world.redstone-clocks.notify", redstoneNotifyOps,
            "Tell players with paperstream.notify.redstone (ops by default) where a clock was slowed down. The console always gets it.");

        workerNice = integer(yaml, "chunks.worker-priority.nice", workerNice,
            "Linux only: how many nice steps the chunk worker threads run below the main thread (0 = same priority, up to 19). With 2 to 4 cores the main thread then gets the CPU first while chunks generate. Needs a restart.");
        lagGenerationFactor = number(yaml, "chunks.lag-generation-factor", lagGenerationFactor,
            "While a world is lagging (world.lag-protection.mspt), players may generate only this share of chunks at once. 1 = no change.");

        unloadDelayTicks = integer(yaml, "chunks.unload.delay-seconds", unloadDelayTicks < 0 ? -1 : unloadDelayTicks / 20,
            "Chunks a player left stay loaded this long, so flying back or turning around does not read them from disk again. Costs some RAM. -1 = use delay-chunk-unloads-by from paper-world-defaults.yml (10 seconds in Paper).");
        unloadDelayTicks = unloadDelayTicks < 0 ? -1 : unloadDelayTicks * 20;
        unloadMinPerTick = integer(yaml, "chunks.unload.min-per-tick", unloadMinPerTick,
            "Chunks unloaded at least per tick. Lower = unloading is spread over more ticks, smoother but RAM is freed slower. Paper: 50.");
        unloadFractionPerTick = number(yaml, "chunks.unload.fraction-per-tick", unloadFractionPerTick,
            "Share of the waiting chunks unloaded per tick when more are waiting. Paper: 0.05.");

        freshChunks = bool(yaml, "chunks.fresh-chunks.enabled", freshChunks,
            "Chunks that were just loaded and have no player close by wait a moment before their block entities, leaf updates and mob spawning run. Mobs loaded from the world file follow the normal activation range right away instead of ticking fully for 10 seconds.");
        freshChunksWarmupTicks = integer(yaml, "chunks.fresh-chunks.warmup-seconds", freshChunksWarmupTicks / 20,
            "Seconds a freshly loaded chunk waits. A player coming close ends the wait at once.") * 20;
        freshChunksPlayerRadius = integer(yaml, "chunks.fresh-chunks.player-radius", freshChunksPlayerRadius,
            "Chunks around a player that always tick right away.");

        pluginCheck = bool(yaml, "startup.plugin-check", pluginCheck,
            "After the start, list plugins that failed to start and plugins that do the same job as a PaperStream feature.");

        itemPiles = bool(yaml, "entities.item-piles.enabled", itemPiles,
            "Dropped items piling up in one block (item lag machines, broken farms) tick only every few ticks. Nothing is removed: picking up, hoppers and despawning work as before. Death drops never reach the limit.");
        itemPilesMaxPerBlock = integer(yaml, "entities.item-piles.max-per-block", itemPilesMaxPerBlock,
            "Dropped items in one block up to which everything ticks normally.");
        itemPilesInterval = integer(yaml, "entities.item-piles.tick-interval", itemPilesInterval,
            "Items in a bigger pile tick only every this many ticks (20 = once per second).");
        itemPilesSettleTicks = integer(yaml, "entities.item-piles.settle-ticks", itemPilesSettleTicks,
            "Freshly dropped items always tick normally for this many ticks (100 = 5 seconds), so they fall, slide and stack like in vanilla. Only what is still lying in a big pile afterwards is slowed down.");

        entityStackGuard = bool(yaml, "entities.stack-guard.enabled", entityStackGuard,
            "Refuse placing armor stands, minecarts or boats once too many are in one spot (lag machines). Existing ones stay, plugins and commands are never limited.");
        entityStackPerBlock = integer(yaml, "entities.stack-guard.max-per-block", entityStackPerBlock,
            "Of one kind (armor stands, minecarts, boats) in a single block. 0 = no limit.");
        entityStackPerChunk = integer(yaml, "entities.stack-guard.max-per-chunk", entityStackPerChunk,
            "Of one kind in a whole chunk. 0 = no limit.");
        entityStackMessage = string(yaml, "entities.stack-guard.message", entityStackMessage,
            "Action bar text for a player whose placement was refused (MiniMessage). Empty = no message.");

        sleepingHoppers = bool(yaml, "beta.sleeping-hoppers.enabled", sleepingHoppers,
            "Beta. Hoppers with nothing to move sleep instead of checking every tick. Their inventory, neighbor blocks, redstone and items or container minecarts coming close wake them right away. Turned on by the profile performance-beta.");
        sleepingHoppersMaxTicks = integer(yaml, "beta.sleeping-hoppers.max-sleep-ticks", sleepingHoppersMaxTicks,
            "Longest sleep in ticks. Covers plugins that change a container without telling the world.");
        skipUnchangedChunkSaves = bool(yaml, "beta.skip-unchanged-chunk-saves.enabled", skipUnchangedChunkSaves,
            "Beta. Chunks loaded from disk that nobody changed are not written again on unload or autosave. Saves main thread time and disk writes when players fly around. Turned on by the profile performance-beta.");
        hideSeed = bool(yaml, "world.hide-seed.enabled", hideSeed,
            "Against seed cracking mods: players get a fake seed hash, and ores and other decorations are placed with a secret seed. A cracked seed then shows wrong ore positions. Only chunks generated from now on are protected.");
        init(yaml, "world.hide-seed.secret", 0L,
            "Secret seed for decorations, created on first start. Changing it changes ores in chunks generated afterwards. Never share it.");
        hideSeedSecret = yaml.getLong("world.hide-seed.secret", 0L);
        if (hideSeedSecret == 0L) {
            hideSeedSecret = new java.security.SecureRandom().nextLong() | 1L;
            yaml.set("world.hide-seed.secret", hideSeedSecret);
        }

        idleMode = bool(yaml, "world.idle.enabled", idleMode,
            "With nobody online, worlds tick only once per second. Plugins keep running normally.");
        idleAfterSeconds = integer(yaml, "world.idle.after-seconds", idleAfterSeconds,
            "Seconds without players before idle mode starts.");

        proxyLink = bool(yaml, "proxy.link", proxyLink,
            "Off by default. Lets this server pair with PaperProxy: /paperproxy link pair <name> on the proxy, then /paperstream pair <proxy-address> <code> here. Each part below is its own switch.");
        proxyAnnounceShutdown = bool(yaml, "proxy.announce-shutdown", proxyAnnounceShutdown,
            "On stop or restart, ask the proxy to move players to another server or its limbo first, so nobody gets kicked. Only with proxy.link on.");
        proxyConfigureForwarding = bool(yaml, "proxy.configure-forwarding", proxyConfigureForwarding,
            "Let pairing set up Velocity forwarding and online-mode by itself. Off: nothing is changed, the console shows what to set in paper-global.yml.");
        proxyAllowRestart = bool(yaml, "proxy.allow-restart", proxyAllowRestart,
            "Allow the proxy to restart this server (/paperproxy link restart, rolling restarts).");
        proxyLinkShutdownWait = integer(yaml, "proxy.shutdown-wait-seconds", proxyLinkShutdownWait,
            "On stop, wait at most this long for the proxy to move players to other servers.");
        init(yaml, "proxy.exec-allowed", proxyExecAllowed,
            "Commands the proxy may run here with /paperproxy link exec. Empty = none (default). Only the first word counts, so \"paperstream\" allows all /paperstream subcommands, \"*\" allows every command.");
        proxyExecAllowed = yaml.getStringList("proxy.exec-allowed").stream()
            .map(s -> s.trim().toLowerCase(java.util.Locale.ROOT)).filter(s -> !s.isEmpty()).toList();

        activationCheckInterval = integer(yaml, "entities.activation-check-interval", activationCheckInterval,
            "Check which entities are near a player (entity activation range) only every this many ticks. 1 = every tick like Paper.");
        villagerBrainInterval = integer(yaml, "entities.villager-brain-interval", villagerBrainInterval,
            "1 = off (default). Villagers that have not moved for 10 seconds run their AI only every this many ticks. Saves CPU in big trading halls, but villagers then restock, take job sites and go to bed unreliably.");

        entityThrottle = bool(yaml, "entities.tick-throttle.enabled", entityThrottle,
            "Idle mobs far from every player tick less often. Fighting, riding, leashed, hurt or falling mobs are never throttled.");
        entityThrottleNear = number(yaml, "entities.tick-throttle.near-distance", entityThrottleNear,
            "Beyond this many blocks idle mobs tick every 2nd tick.");
        entityThrottleFar = number(yaml, "entities.tick-throttle.far-distance", entityThrottleFar,
            "Beyond this many blocks idle mobs tick every 4th tick.");
        entityThrottleLagMspt = number(yaml, "entities.tick-throttle.lag-mspt", entityThrottleLagMspt,
            "If a world averages more MSPT than this, throttled mobs in that world tick half as often again.");

        aiThrottle = bool(yaml, "entities.ai-throttle.enabled", aiThrottle,
            "Mobs far from every player think less often: villagers run their behaviors and fighting mobs recalculate their path only every few ticks. Movement, physics, attack timing, sensors and memories stay at full speed, mobs chasing a player are never slowed.");
        aiThrottleStart = number(yaml, "entities.ai-throttle.start-distance", aiThrottleStart,
            "Closer than this many blocks to a player nothing is throttled.");
        aiThrottleMaxInterval = integer(yaml, "entities.ai-throttle.max-interval", aiThrottleMaxInterval,
            "Beyond start-distance mobs think every 2nd tick, every 16 blocks further one tick less often, up to this value. 1 = off.");
        aiThrottleMaxInterval = Math.max(1, aiThrottleMaxInterval);

        idlePregen = bool(yaml, "paperchunks.idle-pregen.enabled", idlePregen,
            "While the server has spare time it generates the land around players and in the direction they look, so it is ready when they get there. Runs at the lowest priority on the chunk workers, nothing is loaded or ticked.");
        idlePregenRadius = integer(yaml, "paperchunks.idle-pregen.radius", idlePregenRadius,
            "Chunks beyond the view distance to generate all around a player.");
        idlePregenAhead = integer(yaml, "paperchunks.idle-pregen.ahead", idlePregenAhead,
            "Chunks beyond the view distance to generate in the direction a player looks.");
        idlePregenMaxConcurrent = Math.max(1, integer(yaml, "paperchunks.idle-pregen.max-concurrent", idlePregenMaxConcurrent,
            "Chunks generated at the same time."));
        idlePregenMaxPerSecond = Math.max(1, integer(yaml, "paperchunks.idle-pregen.max-per-second", idlePregenMaxPerSecond,
            "Upper limit of chunks started per second."));
        idlePregenMaxMspt = number(yaml, "paperchunks.idle-pregen.max-mspt", idlePregenMaxMspt,
            "Pauses in a world that averages more MSPT than this.");

        reportHint = bool(yaml, "report.console-hint", reportHint,
            "When a world lags for 30 seconds or a tick takes over 2 seconds, the console says that a report can be sent with /paperstream report send. Nothing is ever sent automatically, and a report holds server data only: no world names, player names, addresses or UUIDs.");
        reportHintMspt = number(yaml, "report.hint-mspt", reportHintMspt,
            "MSPT a world has to average for 30 seconds before the console hint appears.");
        reportUrl = string(yaml, "report.url", reportUrl,
            "Where /paperstream report send uploads to.");
        while (reportUrl.endsWith("/")) {
            reportUrl = reportUrl.substring(0, reportUrl.length() - 1);
        }

        updateCheck = bool(yaml, "updates.check", updateCheck,
            "Looks for a new PaperStream release for your Minecraft version at start and every 6 hours and says so in the console. Only the version number is fetched from GitHub, nothing about your server is sent.");
        updateAutoDownload = bool(yaml, "updates.auto-download", updateAutoDownload,
            "Downloads a new release into the paperstream-update folder and puts it in place of the server jar when the server stops. The server is never restarted for it. Needs updates.check.");

        directionalBias = Math.max(0.0D, Math.min(0.95D, directionalBias));
        prefetchLookahead = Math.max(1, Math.min(32, prefetchLookahead));
        prefetchTicketTicks = Math.max(20, prefetchTicketTicks);
        pregenMaxConcurrent = Math.max(1, pregenMaxConcurrent);
        genBoost = Math.max(1.0D, Math.min(8.0D, genBoost));
        pathBudgetPerTick = Math.max(4, pathBudgetPerTick);
        idleAfterSeconds = Math.max(5, idleAfterSeconds);
        proxyLinkShutdownWait = Math.max(0, Math.min(30, proxyLinkShutdownWait));
        activationCheckInterval = Math.max(1, Math.min(10, activationCheckInterval));
        fastTravelSimDistance = Math.max(2, Math.min(32, fastTravelSimDistance));
        fastTravelRestoreTicks = Math.max(20, fastTravelRestoreTicks);
        unloadDelayTicks = unloadDelayTicks < 0 ? -1 : Math.min(20 * 600, unloadDelayTicks);
        unloadMinPerTick = Math.max(1, unloadMinPerTick);
        workerNice = Math.max(0, Math.min(19, workerNice));
        lagGenerationFactor = Math.max(0.1D, Math.min(1.0D, lagGenerationFactor));
        itemPilesMaxPerBlock = Math.max(48, itemPilesMaxPerBlock);
        itemPilesInterval = Math.max(2, Math.min(100, itemPilesInterval));
        unloadFractionPerTick = Math.max(0.0D, Math.min(1.0D, unloadFractionPerTick));
        freshChunksWarmupTicks = Math.max(20, Math.min(1200, freshChunksWarmupTicks));
        freshChunksPlayerRadius = Math.max(0, Math.min(8, freshChunksPlayerRadius));
        redstoneMaxPerSecond = Math.max(20, redstoneMaxPerSecond);
        redstoneTriggerSeconds = Math.max(1, redstoneTriggerSeconds);
        redstoneThrottledPerSecond = Math.max(1, redstoneThrottledPerSecond);
        redstoneCooldownSeconds = Math.max(1, redstoneCooldownSeconds);
        sleepingHoppersMaxTicks = Math.max(1, Math.min(200, sleepingHoppersMaxTicks));

        try {
            yaml.save(FILE);
        } catch (final IOException ex) {
            LOGGER.error("Could not save paperstream.yml", ex);
        }
    }

    /** Chunk worker threads for chunk-system.worker-threads: -1, read before the rest of the config is loaded. */
    public static int autoWorkerThreads(final int cores) {
        final ConfigProfile fromFile = ConfigProfile.byId(YamlConfiguration.loadConfiguration(FILE).getString("profile", ConfigProfile.MEDIUM.id));
        return (fromFile == null ? ConfigProfile.MEDIUM : fromFile).workerThreads(cores);
    }

    /** Nice value for chunk worker threads, read before the rest of the config is loaded (workers start early). */
    public static int workerNiceFromFile() {
        final YamlConfiguration yaml = YamlConfiguration.loadConfiguration(FILE);
        if (yaml.contains("chunks.worker-priority.nice")) {
            return Math.max(0, Math.min(19, yaml.getInt("chunks.worker-priority.nice")));
        }
        final ConfigProfile fromFile = ConfigProfile.byId(yaml.getString("profile", ConfigProfile.MEDIUM.id));
        final Object value = (fromFile == null ? ConfigProfile.MEDIUM : fromFile).settings().get("chunks.worker-priority.nice");
        return value instanceof Number n ? n.intValue() : workerNice;
    }

    /** Switches the profile in paperstream.yml and loads it. */
    public static void switchProfile(final ConfigProfile target) {
        final YamlConfiguration yaml = YamlConfiguration.loadConfiguration(FILE);
        yaml.set("profile", target.id);
        try {
            yaml.save(FILE);
        } catch (final IOException ex) {
            LOGGER.error("Could not save paperstream.yml", ex);
        }
        load();
    }

    private static String string(final YamlConfiguration yaml, final String path, final String def, final String comment) {
        init(yaml, path, def, comment);
        return yaml.getString(path, def);
    }

    private static boolean bool(final YamlConfiguration yaml, final String path, final boolean def, final String comment) {
        init(yaml, path, def, comment);
        return yaml.getBoolean(path, def);
    }

    private static int integer(final YamlConfiguration yaml, final String path, final int def, final String comment) {
        init(yaml, path, def, comment);
        return yaml.getInt(path, def);
    }

    private static double number(final YamlConfiguration yaml, final String path, final double def, final String comment) {
        init(yaml, path, def, comment);
        return yaml.getDouble(path, def);
    }

    private static void init(final YamlConfiguration yaml, final String path, final Object def, final String comment) {
        if (!yaml.contains(path)) {
            yaml.set(path, def);
        }
        yaml.setComments(path, java.util.List.of(comment));
    }
}
