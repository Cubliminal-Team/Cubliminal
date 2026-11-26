package net.limit.cubliminal.world.maze;

import com.mojang.datafixers.util.Pair;
import net.limit.cubliminal.Cubliminal;
import net.limit.cubliminal.init.CubliminalBiomes;
import net.limit.cubliminal.util.Grid2D;
import net.limit.cubliminal.world.biome.source.LevelOneBiomeSource;
import net.limit.cubliminal.world.connection.Connection;
import net.limit.cubliminal.world.connection.ConnectionRegistry;
import net.limit.cubliminal.world.placement.DensitySampler;
import net.limit.cubliminal.world.room.ConnectingRoom;
import net.limit.cubliminal.world.room.PaddingType;
import net.limit.cubliminal.world.room.Room;
import net.ludocrypt.limlib.api.world.LimlibHelper;
import net.ludocrypt.limlib.api.world.Manipulation;
import net.ludocrypt.limlib.api.world.maze.MazeComponent.*;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.biome.Biome;

import java.util.ArrayList;
import java.util.List;

public class TestMazeRegion extends MazeRegion<TestMaze> {

    private Grid2D<RegistryKey<Biome>> biomes;
    private List<Vec2i> anchors;
    private List<Vec2i> corridorsAnchors;

    public TestMazeRegion(int layerHeight, int floors) {
        super(layerHeight, new TestMaze[floors]);
    }

    public void generateMazes(LevelOneBiomeSource source, DensitySampler sampler, BlockPos startPos,
                              int sizeX, int sizeY, int sizeZ, int spacingX, int spacingY, int spacingZ,
                              long seed) {
        biomes = new Grid2D<>(sizeX, sizeZ);
        anchors = new ArrayList<>(sizeX * sizeZ);
        corridorsAnchors = new ArrayList<>(sizeX * sizeZ);
        for (int floor = 0; floor < floorStorage.length; floor++) {
            floorStorage[floor] = new TestMaze(sizeX, sizeZ, 0.2f, floor % 2 != 0);
        }

        Random regionRandom = Random.create(LimlibHelper.blockSeed(startPos) + seed);
        for (int z = 0; z < sizeZ; z++) {
            for (int x = 0; x < sizeX; x++) {
                // Biomes
                BlockPos worldPos = startPos.add(x * spacingX, 0, z * spacingZ);
                RegistryEntry<Biome> biome = source.calcBiome(worldPos);
                RegistryKey<Biome> key = biome.getKey().orElseThrow();
                biomes.put(key, x, z);

                if (x > 0 && x < sizeX - 1 && z > 0 && z < sizeZ - 1) {
                    final Vec2i relPos = new Vec2i(x, z);
                    if (biome.isIn(CubliminalBiomes.VALID_FOR_ROOMS)) anchors.add(relPos);
                    corridorsAnchors.add(relPos);

                    // Connections
                    if (ConnectionRegistry.containsBiome(key)) {
                        ConnectionRegistry.getMappings(key).forEach(connection -> {
                            // Minecraft-like structure placement
                            if (connection.placement().shouldGenerate(Cubliminal.SERVER.getSeed(),
                                    Math.floorDiv(worldPos.getX(), spacingX),
                                    Math.floorDiv(worldPos.getZ(), spacingZ))) {
                                this.placeConnection(relPos, sizeX, sizeY, sizeZ, connection, regionRandom);
                            }
                        });
                    }
                }
            }
        }

        for (int floor = 0; floor < sizeY; floor++) {
            BlockPos mazePos = startPos.up(floor * spacingY);
            Random mazeRandom = Random.create(LimlibHelper.blockSeed(mazePos) + seed);
            if (floor % 2 == 0) {
                this.generateHalls(sampler, mazePos, floor, sizeX, sizeZ, spacingX, spacingZ, mazeRandom);
            } else {
                this.generateCorridors(sampler, mazePos, floor, sizeX, sizeZ, spacingX, spacingZ, mazeRandom);
            }
        }

    }

    private void placeConnection(Vec2i pos, int sizeX, int sizeY, int sizeZ, Connection connection, Random random) {
        Room room = connection.room();
        if (room instanceof ConnectingRoom con) {
            PaddingType paddingType = con.paddingType();
            int validFloors = 1 + sizeY - con.getFloors() - con.padding() * (paddingType.above + paddingType.below);
            if (validFloors > 0) {
                int startFloor = paddingType.below == 1
                        ? con.padding() + random.nextInt(validFloors)
                        : random.nextInt(validFloors);
                byte manipulation = Manipulation.random(random).pack();
                for (int dy = 0; dy < con.getFloors(); dy++) {
                    if (con.hasFloor(dy)) {
                        Room.Instance instance = con.getInstance(dy, manipulation);
                        if (instance.shouldGenerate(pos.x(), pos.y(), sizeX, sizeZ)) {
                            floorStorage[startFloor + dy].addRoom(pos, instance);
                        }
                    }
                }
            }
        } else {
            Room.Instance instance = room.newInstance(random);
            if (instance.shouldGenerate(pos.x(), pos.y(), sizeX, sizeZ)) {
                floorStorage[random.nextInt(sizeY)].addRoom(pos, instance);
            }
        }
    }

    public void generateHalls(DensitySampler sampler, BlockPos mazePos, int floor,
                              int sizeX, int sizeZ, int spacingX, int spacingZ, Random random) {
        TestMaze maze = floorStorage[floor];
        maze.setRandom(random);
        sampler.generate(maze, biomes, anchors, random);
        generateConnections(mazePos, sizeX, sizeZ, spacingX, spacingZ).forEach(maze::addConnection);
        maze.generateMaze();
    }

    public void generateCorridors(DensitySampler sampler, BlockPos mazePos, int floor,
                                  int sizeX, int sizeZ, int spacingX, int spacingZ, Random random) {
        TestMaze maze = floorStorage[floor];
        maze.setRandom(random);
        sampler.generate(maze, "habitable_zone_corridors", corridorsAnchors, random);
        generateConnections(mazePos, sizeX, sizeZ, spacingX, spacingZ).forEach(maze::addConnection);
        maze.generateMaze();
    }

    public static List<Pair<Face, Vec2i>> generateConnections(BlockPos mazePos, int mazeSizeX, int mazeSizeZ, int spacingX, int spacingZ) {
        long seed = Cubliminal.SERVER.getSeed();
        Random eastRandom = Random.create(LimlibHelper.blockSeed(mazePos.add(mazeSizeX * spacingX - 1, 0, 0)) + seed);
        Random westRandom = Random.create(LimlibHelper.blockSeed(mazePos.add(-1, 0, 0)) + seed);
        Random northRandom = Random.create(LimlibHelper.blockSeed(mazePos) + seed);
        Random southRandom = Random.create(LimlibHelper.blockSeed(mazePos.add(0, 0, mazeSizeZ * spacingZ)) + seed);
        List<Pair<Face, Vec2i>> connections = new ArrayList<>();
        // East
        connections.add(Pair.of(Face.UP, new Vec2i(mazeSizeX - 1, eastRandom.nextInt(mazeSizeZ))));
        // West
        connections.add(Pair.of(Face.DOWN, new Vec2i(0, westRandom.nextInt(mazeSizeZ))));
        // North
        connections.add(Pair.of(Face.LEFT, new Vec2i(northRandom.nextInt(mazeSizeX), 0)));
        // South
        connections.add(Pair.of(Face.RIGHT, new Vec2i(southRandom.nextInt(mazeSizeX), mazeSizeZ - 1)));
        return connections;
    }
}
