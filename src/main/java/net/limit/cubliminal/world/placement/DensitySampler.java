package net.limit.cubliminal.world.placement;

import net.limit.cubliminal.util.Grid2D;
import net.limit.cubliminal.world.maze.TestMaze;
import net.limit.cubliminal.world.room.Room;
import net.limit.cubliminal.world.room.RoomRegistry;
import net.ludocrypt.limlib.api.world.maze.MazeComponent.Vec2i;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Util;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.biome.Biome;

import java.util.List;

public record DensitySampler(int sizeX, int sizeZ) {

    public void generate(TestMaze maze, Grid2D<RegistryKey<Biome>> biomes, List<Vec2i> anchors, Random random) {
        Util.shuffle(anchors, random);

        for (Vec2i anchor : anchors) {
            RegistryKey<Biome> biome = biomes.get(anchor);
            if (!RoomRegistry.contains(biome)) continue;

            final Room.Instance room = RoomRegistry.forBiome(biome, random).newInstance(random);
            final int x = anchor.x(), z = anchor.y();
            final int sx = room.sizeX(), sz = room.sizeZ();

            if (x + sx > sizeX - 1 || z + sz > sizeZ - 1) continue;
            if (isOccupied(x - 1, z - 1, x + sx, z + sz, maze.getOccupied())) continue;
            if (random.nextDouble() >= averageDensity(x, z, sx, sz, biomes)) continue;

            maze.addRoom(anchor, room);
        }
    }

    public void generate(TestMaze maze, String roomsKey, List<Vec2i> anchors, Random random) {
        Util.shuffle(anchors, random);
        if (!RoomRegistry.contains(roomsKey)) return;

        double density = RoomRegistry.getSpacing(roomsKey);
        for (Vec2i anchor : anchors) {
            final Room.Instance room = RoomRegistry.forKey(roomsKey, random).newInstance(random);
            final int x = anchor.x(), z = anchor.y();
            final int sx = room.sizeX(), sz = room.sizeZ();

            if (x + sx > sizeX - 1 || z + sz > sizeZ - 1) continue;
            if (isOccupied(x - 1, z - 1, x + sx, z + sz, maze.getOccupied())) continue;
            if (random.nextDouble() >= density) continue;

            maze.addRoom(anchor, room);
        }
    }

    public static boolean isOccupied(int x0, int z0, int x1, int z1, Grid2D<Boolean> occupied) {
        for (int i = x0; i <= x1; i++)
            for (int j = z0; j <= z1; j++)
                if (occupied.get(i, j)) return true;
        return false;
    }

    public static double averageDensity(int x, int z, int sx, int sz, Grid2D<RegistryKey<Biome>> biomes) {
        double sum = 0;
        for (int i = x; i < x + sx; i++) {
            for (int j = z; j < z + sz; j++) {
                RegistryKey<Biome> biome = biomes.get(i, j);
                if (RoomRegistry.contains(biome)) sum += RoomRegistry.getSpacing(biome);
            }
        }

        return sum / (sx * sz);
    }
}
