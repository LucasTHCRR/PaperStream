package net.paperstream.chunk;

import ca.spottedleaf.moonrise.common.util.CoordinateUtils;
import ca.spottedleaf.moonrise.patches.chunk_system.level.ChunkSystemServerLevel;
import ca.spottedleaf.moonrise.patches.chunk_system.player.ChunkSystemServerPlayer;
import ca.spottedleaf.moonrise.patches.chunk_system.player.RegionizedPlayerChunkLoader;
import ca.spottedleaf.moonrise.patches.chunk_system.scheduling.ChunkHolderManager;
import ca.spottedleaf.moonrise.patches.chunk_system.ticket.ChunkSystemTicketType;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.paperstream.PaperStreamConfig;

public final class PlayerChunkPrefetch {

    public static final TicketType PREFETCH_TICKET = ChunkSystemTicketType.create(
        "paperstream:prefetch", Long::compareTo, 300L, TicketType.FLAG_LOADING
    );
    private static final Long TICKET_ID = 0L;

    // Ticks zwischen zwei Neusortierungen, wenn sich nur die Richtung ändert
    private static final int DIRECTION_RESORT_INTERVAL = 20;
    // cos(45 Grad)
    private static final double DIRECTION_RESORT_DOT = 0.707D;
    private static final double TELEPORT_DISTANCE_SQ = 64.0D * 64.0D;
    private static final double MOVING_SPEED = 0.15D;

    // Schnellflug ab so vielen Blöcken pro Tick, erst darunter wieder aus
    private static final double FAST_SPEED = 1.0D;
    private static final double FAST_SPEED_OFF = 0.8D;
    // erzeugt wird dort, wo der Spieler nach so vielen Ticks ist
    private static final double LEAD_TICKS = 20.0D;
    private static final int WINDOW_INTERVAL = 10;
    private static final double WINDOW_MIN = 8.0D;
    private static final double WINDOW_PROBE = 16.0D;
    private static final int PROBE_TICKS = 30;
    private static final int PAUSE_MIN = 40;
    private static final int PAUSE_MAX = 200;
    // damit 5x5 Chunks gesendet werden können, müssen 7x7 fertig sein
    private static final int NEAR_RADIUS = 3;
    // im Schnellflug kommt die Flugbahn zuerst, zur Seite hin zählt der Abstand mehr
    private static final double PATH_HALF_WIDTH = 1.5D;
    private static final double SIDE_WEIGHT = 4.0D;

    private final ServerPlayer player;

    private double lastX = Double.NaN;
    private double lastZ = Double.NaN;
    private double velX;
    private double velZ;

    private double dirX;
    private double dirZ = 1.0D;
    // danach sind die Warteschlangen gerade sortiert
    private double sortedDirX;
    private double sortedDirZ = 1.0D;
    private int ticksSinceSort;

    private boolean fast;
    private boolean resort;
    private double lead;
    private double sortedLead;
    private boolean sortedFast;
    private boolean sortedNear;
    // wie viele Chunks im Schnellflug gleichzeitig entstehen dürfen, -1 = keine eigene Grenze
    private double window = -1.0D;
    private int windowTicks;
    private int inTime;
    private int tooLate;
    private int pause;
    private int nextPause = PAUSE_MIN;
    private final LongOpenHashSet started = new LongOpenHashSet();
    private final LongOpenHashSet urgent = new LongOpenHashSet();

    private double budget;
    private int ticksSinceClear;
    private final LongOpenHashSet prefetched = new LongOpenHashSet();
    private long totalPrefetched;

    public PlayerChunkPrefetch(final ServerPlayer player) {
        this.player = player;
    }

    public static void applyConfig() {
        ((ChunkSystemTicketType)(Object)PREFETCH_TICKET).moonrise$setTimeout(PaperStreamConfig.prefetchTicketTicks);
    }

    public void tick(final ServerLevel world, final int loadViewDistance) {
        final double x = this.player.getX();
        final double z = this.player.getZ();
        if (Double.isNaN(this.lastX)) {
            this.lastX = x;
            this.lastZ = z;
        }
        final double dx = x - this.lastX;
        final double dz = z - this.lastZ;
        this.lastX = x;
        this.lastZ = z;

        if (dx * dx + dz * dz > TELEPORT_DISTANCE_SQ) {
            // Teleport oder Weltwechsel
            this.velX = 0.0D;
            this.velZ = 0.0D;
            this.prefetched.clear();
        } else {
            this.velX = this.velX * 0.7D + dx * 0.3D;
            this.velZ = this.velZ * 0.7D + dz * 0.3D;
        }

        final double speed = Math.sqrt(this.velX * this.velX + this.velZ * this.velZ);
        if (speed > MOVING_SPEED) {
            this.dirX = this.velX / speed;
            this.dirZ = this.velZ / speed;
        } else {
            final double yaw = Math.toRadians(this.player.getYRot());
            this.dirX = -Math.sin(yaw);
            this.dirZ = Math.cos(yaw);
        }
        ++this.ticksSinceSort;
        this.updateFlight(speed, loadViewDistance);
        this.updateFastTravelSimulation(speed);

        if (++this.ticksSinceClear >= 600) {
            // Tickets laufen von selbst ab
            this.ticksSinceClear = 0;
            this.prefetched.clear();
        }

        if (!PaperStreamConfig.prefetch || speed < PaperStreamConfig.prefetchMinSpeed || loadViewDistance < 0) {
            this.budget = 0.0D;
            return;
        }

        final double perTick = PaperStreamConfig.prefetchMaxPerSecond / 20.0D;
        this.budget = Math.min(this.budget + perTick, Math.max(1.0D, perTick * 20.0D));
        if (this.budget < 1.0D) {
            return;
        }

        final ChunkHolderManager holderManager = ((ChunkSystemServerLevel)world).moonrise$getChunkTaskScheduler().chunkHolderManager;
        final int centerX = this.player.chunkPosition().x();
        final int centerZ = this.player.chunkPosition().z();
        final int lookahead = PaperStreamConfig.prefetchLookahead;

        for (int step = 1; step <= lookahead && this.budget >= 1.0D; ++step) {
            final double dist = loadViewDistance + step;
            final int px = centerX + (int)Math.round(this.dirX * dist);
            final int pz = centerZ + (int)Math.round(this.dirZ * dist);
            // 3 Chunks breit, reicht auch für schräge Flüge
            for (int ox = -1; ox <= 1 && this.budget >= 1.0D; ++ox) {
                for (int oz = -1; oz <= 1 && this.budget >= 1.0D; ++oz) {
                    final long key = CoordinateUtils.getChunkKey(px + ox, pz + oz);
                    if (!this.prefetched.add(key)) {
                        continue;
                    }
                    holderManager.addTicketAtLevel(PREFETCH_TICKET, key, ChunkHolderManager.FULL_LOADED_TICKET_LEVEL, TICKET_ID);
                    this.budget -= 1.0D;
                    ++this.totalPrefetched;
                }
            }
        }
    }

    private void updateFlight(final double speed, final int loadViewDistance) {
        final boolean now = PaperStreamConfig.flightLookAhead && PaperStreamConfig.directionalLoading && speed >= (this.fast ? FAST_SPEED_OFF : FAST_SPEED);
        if (now != this.fast) {
            this.fast = now;
            this.resort = true;
            this.window = -1.0D;
            this.windowTicks = this.inTime = this.tooLate = this.pause = 0;
            this.nextPause = PAUSE_MIN;
            this.started.clear();
            this.urgent.clear();
        }
        this.lead = now ? Math.min(speed * LEAD_TICKS / 16.0D, Math.max(0, loadViewDistance - 2)) : 0.0D;
        if (!now || this.window < 0.0D) {
            return;
        }
        if (this.pause > 0) {
            if (--this.pause == 0) {
                this.window = WINDOW_PROBE;
                this.windowTicks = -PROBE_TICKS;
                this.inTime = this.tooLate = 0;
            }
            return;
        }
        if (++this.windowTicks < WINDOW_INTERVAL) {
            return;
        }
        if (this.inTime > 0) {
            this.nextPause = PAUSE_MIN;
        }
        if (this.inTime == 0 && this.tooLate > 0 && this.window <= WINDOW_PROBE) {
            // nichts wird rechtzeitig fertig: nur noch ab und zu versuchen, sonst rechnen die Kerne für niemanden
            this.window = 0.0D;
            this.pause = this.nextPause + java.util.concurrent.ThreadLocalRandom.current().nextInt(PAUSE_MIN);
            this.nextPause = Math.min(PAUSE_MAX, this.nextPause * 2);
        } else if (this.tooLate * 4 > this.inTime) {
            // kommen Chunks zu spät, weniger gleichzeitig, dann werden die vorderen eher fertig
            this.window = Math.max(WINDOW_MIN, Math.min(this.window, this.started.size() + this.tooLate) * 0.7D);
        } else {
            this.window += Math.max(2.0D, this.inTime * 0.25D);
        }
        this.windowTicks = this.inTime = this.tooLate = 0;
    }

    public boolean isFast() {
        return this.fast;
    }

    // muss zur Sortierung passen, sonst blockiert ein passierter Chunk die Warteschlange
    public boolean isBehind(final int dx, final int dz) {
        return this.sortedFast && dx * this.sortedDirX + dz * this.sortedDirZ < -1.0D;
    }

    // diese Chunks bekommen bei den Worker-Threads Vorrang, true nur beim ersten Mal
    public boolean becomesUrgent(final long chunk, final int dx, final int dz) {
        final boolean urgent = this.fast
            ? Math.abs(dx * this.dirZ - dz * this.dirX) <= PATH_HALF_WIDTH
            : PaperStreamConfig.nearFirst && Math.max(Math.abs(dx), Math.abs(dz)) <= NEAR_RADIUS;
        return urgent && this.urgent.add(chunk);
    }

    public void chunkStarted(final long chunk) {
        if (this.fast) {
            this.started.add(chunk);
        }
    }

    public void chunkFinished(final long chunk, final int dx, final int dz) {
        this.urgent.remove(chunk);
        if (!this.started.remove(chunk)) {
            return;
        }
        if (this.isBehind(dx, dz)) {
            ++this.tooLate;
        } else {
            ++this.inTime;
        }
    }

    // passiert oder aus der Sichtweite gefallen, bevor der Chunk fertig war
    public void chunkTooLate(final long chunk) {
        this.urgent.remove(chunk);
        if (this.started.remove(chunk)) {
            ++this.tooLate;
        }
    }

    public void requestResort() {
        this.resort = true;
    }

    public long generationLimit(final ServerLevel world, final long limit) {
        final long boosted = (long)(limit * this.generationBoost(world));
        if (!this.fast) {
            return boosted;
        }
        if (this.window < 0.0D) {
            this.window = limit;
        }
        this.window = Math.min(this.window, boosted);
        return (long)this.window;
    }

    private boolean simReduced;
    private int simSavedDistance;
    private int slowTicks;

    // nur die Simulation wird kleiner, geladen wird weiter bis zur vollen Sichtweite
    private void updateFastTravelSimulation(final double speed) {
        final RegionizedPlayerChunkLoader.ViewDistanceHolder holder =
            ((ChunkSystemServerPlayer)this.player).moonrise$getViewDistanceHolder();
        if (!PaperStreamConfig.fastTravelSim) {
            if (this.simReduced) {
                holder.setTickViewDistance(this.simSavedDistance);
                this.simReduced = false;
            }
            return;
        }
        if (speed >= PaperStreamConfig.fastTravelMinSpeed) {
            this.slowTicks = 0;
            if (!this.simReduced) {
                this.simSavedDistance = holder.getViewDistances().tickViewDistance();
                holder.setTickViewDistance(PaperStreamConfig.fastTravelSimDistance);
                this.simReduced = true;
            }
        } else if (this.simReduced && ++this.slowTicks >= PaperStreamConfig.fastTravelRestoreTicks) {
            holder.setTickViewDistance(this.simSavedDistance);
            this.simReduced = false;
        }
    }

    public boolean isSimulationReduced() {
        return this.simReduced;
    }

    public boolean shouldResort() {
        if (this.resort) {
            return true;
        }
        if (!PaperStreamConfig.directionalLoading || this.ticksSinceSort < DIRECTION_RESORT_INTERVAL) {
            return false;
        }
        if (this.dirX * this.sortedDirX + this.dirZ * this.sortedDirZ >= DIRECTION_RESORT_DOT) {
            return false;
        }
        this.markSorted();
        return true;
    }

    public void markSorted() {
        this.sortedDirX = this.dirX;
        this.sortedDirZ = this.dirZ;
        this.sortedLead = this.lead;
        this.sortedFast = this.fast;
        this.sortedNear = PaperStreamConfig.nearFirst;
        this.ticksSinceSort = 0;
        this.resort = false;
    }

    // kleiner = kommt zuerst dran
    public double priority(final int offsetX, final int offsetZ) {
        final double along = offsetX * this.sortedDirX + offsetZ * this.sortedDirZ;
        if (this.sortedFast) {
            final double side = Math.abs(offsetX * this.sortedDirZ - offsetZ * this.sortedDirX);
            return side * SIDE_WEIGHT + Math.abs(along - this.sortedLead) + (this.isBehind(offsetX, offsetZ) ? 1.0E3D : 0.0D);
        }
        final double dist = Math.sqrt(offsetX * offsetX + offsetZ * offsetZ);
        if (dist <= PaperStreamConfig.directionalInnerRadius || (this.sortedNear && Math.max(Math.abs(offsetX), Math.abs(offsetZ)) <= NEAR_RADIUS)) {
            return dist - 1.0E6D;
        }
        return dist - PaperStreamConfig.directionalBias * along;
    }

    public double generationBoost(final ServerLevel world) {
        if (world.psLimits.isLagging()) {
            return PaperStreamConfig.lagGenerationFactor;
        }
        if (PaperStreamConfig.genBoost <= 1.0D) {
            return 1.0D;
        }
        final double speed = Math.sqrt(this.velX * this.velX + this.velZ * this.velZ);
        return speed >= PaperStreamConfig.prefetchMinSpeed ? PaperStreamConfig.genBoost : 1.0D;
    }

    public long getTotalPrefetched() {
        return this.totalPrefetched;
    }
}
