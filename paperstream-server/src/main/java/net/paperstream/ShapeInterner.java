package net.paperstream;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

// Viele Blockzustaende haben geometrisch gleiche Formen; jede Form nur einmal samt Moonrise-Caches halten
public final class ShapeInterner {

    private static final Map<List<AABB>, VoxelShape> SHAPES = new ConcurrentHashMap<>();
    private static final boolean ENABLED = Boolean.parseBoolean(System.getProperty("paperstream.intern-shapes", "true"));

    private ShapeInterner() {
    }

    public static VoxelShape intern(final VoxelShape shape) {
        if (!ENABLED || shape == null) {
            return shape;
        }
        if (shape.isEmpty()) {
            return Shapes.empty();
        }
        final List<AABB> key = shape.toAabbs();
        if (key.size() == 1 && key.get(0).equals(Shapes.block().bounds())) {
            return Shapes.block();
        }
        return SHAPES.computeIfAbsent(key, k -> shape);
    }

    public static int size() {
        return SHAPES.size();
    }
}
