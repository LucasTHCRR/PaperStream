package net.paperstream.world;

import ca.spottedleaf.moonrise.common.util.TickThread;
import java.util.Collections;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.paperstream.PaperStreamConfig;

public final class FlightGuard {

    // weit genug für mehrere Bewegungen in einem Tick, Teleportziele weiter weg laden normal
    private static final int RANGE = 16;
    // Elytra nur ab dieser Höhe, tiefer ist zu nah am Gelände
    private static final int ELYTRA_HEIGHT = 63 + 40;

    // nur vom Haupt-Thread geschrieben
    private static ServerPlayer flyer;
    private static ServerLevel flyerLevel;
    private static boolean paused;

    private FlightGuard() {
    }

    public static boolean begin(final ServerPlayer player) {
        if (!PaperStreamConfig.flightNeverWait || flyer != null || player.isPassenger()) {
            return false;
        }
        if (!player.getAbilities().flying && !player.isFallFlying() && !player.isSpectator() && !player.psBlindFlight) {
            return false;
        }
        flyer = player;
        flyerLevel = player.level();
        paused = false;
        return true;
    }

    public static void end() {
        flyer = null;
        flyerLevel = null;
    }

    // Plugins und das Chunk-System bekommen immer den echten Chunk
    public static boolean pause() {
        if (flyer == null || paused) {
            return false;
        }
        paused = true;
        return true;
    }

    public static void resume() {
        paused = false;
    }

    public static boolean skipsLoad(final ServerLevel level, final int chunkX, final int chunkZ) {
        final ServerPlayer player = flyer;
        if (player == null || paused || level != flyerLevel || !TickThread.isTickThread()) {
            return false;
        }
        final int distance = Math.max(Math.abs(chunkX - (Mth.floor(player.getX()) >> 4)), Math.abs(chunkZ - (Mth.floor(player.getZ()) >> 4)));
        if (distance > RANGE) {
            return false;
        }
        if (distance == 0) {
            player.psBlindFlight = true;
        }
        return true;
    }

    public static EmptyLevelChunk voidChunk(final ServerLevel level, final EmptyLevelChunk[] cache, final int chunkX, final int chunkZ) {
        final int index = (chunkX & 3) | (chunkZ & 3) << 2;
        final EmptyLevelChunk cached = cache[index];
        if (cached != null && cached.getPos().x() == chunkX && cached.getPos().z() == chunkZ) {
            return cached;
        }
        final Holder<Biome> biome = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.THE_VOID);
        return cache[index] = new EmptyLevelChunk(level, new ChunkPos(chunkX, chunkZ), biome);
    }

    // zu tief zum Durchfliegen: der Spieler wartet am Rand auf den Chunk, nicht der Server
    public static boolean holdsBack(final ServerPlayer player) {
        return PaperStreamConfig.flightNeverWait && (player.isFallFlying() || player.psBlindFlight) && !mayPassUnloaded(player);
    }

    private static boolean mayPassUnloaded(final ServerPlayer player) {
        if (player.getAbilities().flying || player.isSpectator()) {
            return true;
        }
        if (!player.isFallFlying()) {
            return false;
        }
        final ServerLevel level = player.level();
        final int safeHeight = level.dimensionType().hasCeiling() ? level.getMinY() + level.getLogicalHeight() : Math.max(ELYTRA_HEIGHT, level.getSeaLevel() + 40);
        return player.getY() > safeHeight;
    }

    // Ist das Gelände jetzt da und der Spieler steckt drin, kommt er an die Oberfläche
    public static void leaveTerrain(final ServerPlayer player) {
        final ServerLevel level = player.level();
        final AABB box = player.getBoundingBox();
        if (!isLoaded(level, box)) {
            return;
        }
        player.psBlindFlight = false;
        if (player.noPhysics || player.isPassenger() || player.isDeadOrDying() || isFree(level, player, box)) {
            return;
        }
        final Vec3 spot = findSpot(level, player);
        if (spot != null) {
            player.connection.internalTeleport(
                new PositionMoveRotation(spot, Vec3.ZERO, player.getYRot(), player.getXRot()), Collections.emptySet()
            );
        }
    }

    private static Vec3 findSpot(final ServerLevel level, final ServerPlayer player) {
        final Vec3 above = findSpot(level, player, player.getX(), player.getZ());
        if (above != null) {
            return above;
        }
        final int startX = Mth.floor(player.getX()) & ~15;
        final int startZ = Mth.floor(player.getZ()) & ~15;
        for (int dx = 2; dx < 16; dx += 4) {
            for (int dz = 2; dz < 16; dz += 4) {
                final Vec3 spot = findSpot(level, player, startX + dx + 0.5D, startZ + dz + 0.5D);
                if (spot != null) {
                    return spot;
                }
            }
        }
        return null;
    }

    private static Vec3 findSpot(final ServerLevel level, final ServerPlayer player, final double x, final double z) {
        final Vec3 pos = player.position();
        final AABB box = player.getBoundingBox();
        final int start = Mth.floor(pos.y);
        final int top;
        if (level.dimensionType().hasCeiling()) {
            top = level.getMinY() + level.getLogicalHeight() - 3;
        } else {
            top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)) + 2;
            for (int y = Math.max(start, top - 2); y <= top; ++y) {
                if (isFree(level, player, box.move(x - pos.x, y - pos.y, z - pos.z))) {
                    return new Vec3(x, y, z);
                }
            }
        }
        for (int y = start + 1; y <= top; ++y) {
            if (isFree(level, player, box.move(x - pos.x, y - pos.y, z - pos.z))) {
                return new Vec3(x, y, z);
            }
        }
        for (int y = Math.min(start, top); y > level.getMinY(); --y) {
            if (isFree(level, player, box.move(x - pos.x, y - pos.y, z - pos.z))) {
                return new Vec3(x, y, z);
            }
        }
        return null;
    }

    private static boolean isFree(final ServerLevel level, final ServerPlayer player, final AABB box) {
        return level.noBlockCollision(player, box.deflate(1.0E-5D));
    }

    private static boolean isLoaded(final ServerLevel level, final AABB box) {
        final int minX = Mth.floor(box.minX) >> 4;
        final int maxX = Mth.floor(box.maxX) >> 4;
        final int minZ = Mth.floor(box.minZ) >> 4;
        final int maxZ = Mth.floor(box.maxZ) >> 4;
        for (int x = minX; x <= maxX; ++x) {
            for (int z = minZ; z <= maxZ; ++z) {
                if (level.getChunkIfLoaded(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }
}
