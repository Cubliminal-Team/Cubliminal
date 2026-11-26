package net.limit.cubliminal.world.maze;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.SetMultimap;
import io.github.jdiemke.triangulation.DelaunayTriangulator;
import io.github.jdiemke.triangulation.Edge2D;
import io.github.jdiemke.triangulation.NotEnoughPointsException;
import io.github.jdiemke.triangulation.Vector2D;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import net.limit.cubliminal.Cubliminal;
import net.limit.cubliminal.init.CubliminalBiomes;
import net.limit.cubliminal.world.biome.source.LevelOneBiomeSource;
import net.limit.cubliminal.world.connection.ConnectionRegistry;
import net.limit.cubliminal.world.placement.MSTree;
import net.limit.cubliminal.world.placement.PoissonDiskSampler;
import net.limit.cubliminal.world.room.ConnectingRoom;
import net.limit.cubliminal.world.room.Door;
import net.limit.cubliminal.world.room.PaddingType;
import net.limit.cubliminal.world.room.Room;
import net.ludocrypt.limlib.api.world.LimlibHelper;
import net.ludocrypt.limlib.api.world.maze.MazeComponent;
import net.ludocrypt.limlib.api.world.maze.MazeComponent.Vec2i;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.biome.Biome;

import java.util.*;

public class LevelOneMazeRegion extends MazeRegion<LevelOneMaze> {

    private transient RegistryEntry<Biome>[] biomeGrid;
    private transient List<Vec2i> validRoomPos;
    private transient Int2ObjectOpenHashMap<Object2ObjectArrayMap<Vec2i, Room.Instance>> connectionCache;

    public LevelOneMazeRegion(int layerHeight, int floorCount) {
        super(layerHeight, new LevelOneMaze[floorCount]);
    }

    @SuppressWarnings("unchecked")
    public void generateMazes(LevelOneBiomeSource biomeSource, PoissonDiskSampler sampler, ChunkRegion region,
                              BlockPos regionPos, int mazeSizeX, int floors, int mazeSizeZ, int spacingX,
                              int spacingZ, long seedModifier, Random random) {

        // Generate connections and cache biomes + valid room positions
        this.biomeGrid = new RegistryEntry[mazeSizeX * mazeSizeZ];
        this.validRoomPos = new ArrayList<>(mazeSizeX * mazeSizeZ);
        this.connectionCache = new Int2ObjectOpenHashMap<>(floors);

        for (int x = 0; x < mazeSizeX; x++) {
            for (int z = 0; z < mazeSizeZ; z++) {
                BlockPos inWorldPos = new BlockPos(x * spacingX + regionPos.getX(), regionPos.getY(), z * spacingZ + regionPos.getZ());
                RegistryEntry<Biome> biome = biomeSource.calcBiome(inWorldPos);

                // Cache biome
                biomeGrid[z * mazeSizeX + x] = biome;
                if (biome.isIn(CubliminalBiomes.VALID_FOR_ROOMS)) {
                    validRoomPos.add(new Vec2i(x, z));
                }

                // Generate if it's not touching a border
                if (x > 0 && x < mazeSizeX - 1 && z > 0 && z < mazeSizeZ - 1) {
                    int finalX = x;
                    int finalZ = z;
                    biome.getKey().ifPresent(key -> {
                        if (ConnectionRegistry.containsBiome(key)) {
                            ConnectionRegistry.getMappings(key).forEach(connection -> {
                                // Minecraft-like structure placement
                                if (connection.placement().shouldGenerate(Cubliminal.SERVER.getSeed(),
                                        Math.floorDiv(inWorldPos.getX(), spacingX),
                                        Math.floorDiv(inWorldPos.getZ(), spacingZ))) {
                                    this.placeConnection(finalX, finalZ, mazeSizeX, mazeSizeZ, connection.room(), floors, random);
                                }
                            });
                        }
                    });
                }
            }
        }

        // Generate the actual mazes
        for (int floor = 0; floor < floors; floor++) {
            BlockPos mazePos = regionPos.add(0, floor * layerHeight, 0);
            Random mazeRandom = Random.create(LimlibHelper.blockSeed(mazePos) + seedModifier + region.getSeed());
            floorStorage[floor] = floor % 2 == 0
                    ? this.generateHalls(sampler, floor, mazePos, mazeSizeX, mazeSizeZ, spacingX, spacingZ, mazeRandom)
                    : this.generateCorridors(sampler, floor, mazePos, mazeSizeX, mazeSizeZ, spacingX, spacingZ, mazeRandom);
        }

        // Nullify unused variables
        biomeGrid = null;
        validRoomPos = null;
        connectionCache = null;
    }

    // Chooses a random floor where the room can be placed
    private void placeConnection(int x, int z, int mazeSizeX, int mazeSizeZ, Room room, int floors, Random random) {
        if (room instanceof ConnectingRoom con) {
            PaddingType paddingType = con.paddingType();
            int validFloors = 1 + floors - con.getFloors() - con.padding() * (paddingType.above + paddingType.below);
            if (validFloors > 0) {
                int startFloor = paddingType.below == 1
                        ? con.padding() + random.nextInt(validFloors)
                        : random.nextInt(validFloors);
                byte manipulation = (byte) random.nextInt(8);
                for (int dy = 0; dy < con.getFloors(); dy++) {
                    if (con.hasFloor(dy)) {
                        Room.Instance instance = con.getInstance(dy, manipulation);
                        if (instance.shouldGenerate(x, z, mazeSizeX, mazeSizeZ)) {
                            connectionCache
                                    .computeIfAbsent(startFloor + dy, k -> new Object2ObjectArrayMap<>(2))
                                    .putIfAbsent(new Vec2i(x, z), instance);
                        }
                    }
                }
            }
        } else {
            Room.Instance instance = room.newInstance(random);
            if (instance.shouldGenerate(x, z, mazeSizeX, mazeSizeZ)) {
                connectionCache
                        .computeIfAbsent(random.nextInt(floors), k -> new Object2ObjectArrayMap<>(2))
                        .putIfAbsent(new Vec2i(x, z), instance);
            }
        }
    }

    private LevelOneMaze generateCorridors(PoissonDiskSampler sampler, int floor, BlockPos mazePos, int mazeSizeX,
                                           int mazeSizeZ, int spacingX, int spacingZ, Random random) {

        // Cache previously generated rooms
        boolean[] roomCache = new boolean[mazeSizeX * mazeSizeZ];
        List<Vec2i> cachedPositions = new ArrayList<>(2);
        List<Room.Instance> cachedRooms = new ArrayList<>(2);
        if (connectionCache.containsKey(floor)) {
            Object2ObjectArrayMap<Vec2i, Room.Instance> cache = connectionCache.get(floor);
            cachedPositions.addAll(cache.keySet());
            cachedRooms.addAll(cache.values());
            cache.forEach((cell, room) -> {
                for (int x = 0; x < room.sizeX(); x++) {
                    for (int z = 0; z < room.sizeZ(); z++) {
                        roomCache[(z + cell.y()) * mazeSizeX + x + cell.x()] = true;
                    }
                }
            });
        }

        // Run poisson disk sampler to find a position for each room
        List<Room.Instance> roomInstances = new ArrayList<>();
        List<Vec2i> roomPositions = sampler.generate(roomInstances, roomCache, "habitable_zone_corridors", random);
        roomPositions.addAll(cachedPositions);
        roomInstances.addAll(cachedRooms);
        SetMultimap<Vec2i, Door.Instance> doors = LinkedHashMultimap.create();
        LevelOneMaze maze = new LevelOneMaze(mazeSizeX, mazeSizeZ, roomCache, 0.2f, true, random);

        // Mark room origin cells for generation and add their doors' positions as nodes
        if (roomInstances.size() == roomPositions.size()) {
            for (int i = 0; i < roomInstances.size(); i++) {
                Room.Instance room = roomInstances.get(i);
                Vec2i roomPos = roomPositions.get(i);
                room.place(maze, roomPos.x(), roomPos.y())
                        .forEach(door -> {
                            Door.Instance instance = Door.Instance.of(roomPos, door.facing());
                            Vec2i vec = instance.entry(
                                    door.relativePos().x() + roomPos.x(),
                                    door.relativePos().y() + roomPos.y());
                            doors.put(vec, instance);
                        });
            }
        }

        // Add connections to other mazes in form of doors
        List<Vec2i> connections = this.addConnections(mazePos, mazeSizeX, mazeSizeZ, spacingX, spacingZ, 4);
        for (int i = 0; i < connections.size(); ++i) {
            Vec2i entryPos = connections.get(i);
            if (maze.fits(entryPos)) {
                MazeComponent.Face face = MazeComponent.Face.values()[i];
                doors.put(entryPos, new Door.Instance(entryPos, face.mirror()));
            }
        }

        maze.setDoors(doors);
        maze.generateMaze();

        return maze;
    }

    private LevelOneMaze generateHalls(PoissonDiskSampler sampler, int floor, BlockPos mazePos, int mazeSizeX,
                                       int mazeSizeZ, int spacingX, int spacingZ, Random random) {

        // Cache previously generated templates
        boolean[] roomCache = new boolean[mazeSizeX * mazeSizeZ];
        List<Vec2i> cachedPositions = new ArrayList<>(2);
        List<Room.Instance> cachedRooms = new ArrayList<>(2);
        if (connectionCache.containsKey(floor)) {
            Object2ObjectArrayMap<Vec2i, Room.Instance> cache = connectionCache.get(floor);
            cachedPositions.addAll(cache.keySet());
            cachedRooms.addAll(cache.values());
            cache.forEach((cell, room) -> {
                for (int x = 0; x < room.sizeX(); x++) {
                    for (int z = 0; z < room.sizeZ(); z++) {
                        roomCache[(z + cell.y()) * mazeSizeX + x + cell.x()] = true;
                    }
                }
            });
        }

        // Run poisson disk sampler to find a position for each room
        Collections.shuffle(validRoomPos, new java.util.Random(random.nextLong()));
        List<Room.Instance> roomInstances = new ArrayList<>();
        List<Vec2i> roomPositions = sampler.generate(roomInstances, roomCache, biomeGrid, validRoomPos, random);
        roomPositions.addAll(cachedPositions);
        roomInstances.addAll(cachedRooms);
        ObjectLinkedOpenHashSet<Vector2D> nodes = new ObjectLinkedOpenHashSet<>();
        SetMultimap<Vec2i, Door.Instance> doors = LinkedHashMultimap.create();
        LevelOneMaze maze = new LevelOneMaze(mazeSizeX, mazeSizeZ, roomCache, 0.2f, false, random);

        // Mark room origin cells for generation and add their doors' positions as nodes
        if (roomInstances.size() == roomPositions.size()) {
            for (int i = 0; i < roomInstances.size(); i++) {
                Room.Instance room = roomInstances.get(i);
                Vec2i roomPos = roomPositions.get(i);
                room.place(maze, roomPos.x(), roomPos.y())
                        .forEach(door -> {
                            Door.Instance instance = Door.Instance.of(roomPos, door.facing());
                            Vec2i vec = instance.entry(
                                    door.relativePos().x() + roomPos.x(),
                                    door.relativePos().y() + roomPos.y());
                            Vector2D entryPos = new Vector2D(vec.x(), vec.y());
                            doors.put(vec, instance);
                            nodes.add(entryPos);
                        });
            }
        }

        // Add connections to other mazes in form of doors
        List<Vector2D> connections = this.addConnections(mazePos, mazeSizeX, mazeSizeZ, spacingX, spacingZ);
        for (int i = 0; i < connections.size(); ++i) {
            MazeComponent.Face face = MazeComponent.Face.values()[i];
            Vector2D vec = connections.get(i);
            Vec2i entryPos = new Vec2i((int) vec.x, (int) vec.y);
            doors.put(entryPos, new Door.Instance(entryPos, face.mirror()));
            nodes.add(vec);
        }

        // Triangulate room positions to create a graph-based layout
        try {
            DelaunayTriangulator triangulator = new DelaunayTriangulator(nodes.stream().toList());
            triangulator.triangulate();
            // Collect all the unique edges
            List<Edge2D> mst = MSTree.buildCorridors(nodes, doors, triangulator.getTriangles(), connections, random);
            maze.setMst(mst);
            maze.setDoors(doors);
            maze.generateMaze();
        } catch (NotEnoughPointsException e) {
            Cubliminal.LOGGER.error(e.getMessage());
        }

        return maze;
    }

    private List<Vector2D> addConnections(BlockPos mazePos, int mazeSizeX, int mazeSizeZ, int spacingX, int spacingZ) {
        long seed = Cubliminal.SERVER.getSeed();
        Random eastRandom = Random.create(LimlibHelper.blockSeed(mazePos.add(mazeSizeX * spacingX - 1, 0, 0)) + seed);
        Random westRandom = Random.create(LimlibHelper.blockSeed(mazePos.add(-1, 0, 0)) + seed);
        Random northRandom = Random.create(LimlibHelper.blockSeed(mazePos) + seed);
        Random southRandom = Random.create(LimlibHelper.blockSeed(mazePos.add(0, 0, mazeSizeZ * spacingZ)) + seed);
        List<Vector2D> connections = new ArrayList<>();
        // East
        connections.add(new Vector2D(mazeSizeX - 1, eastRandom.nextInt(mazeSizeZ)));
        // West
        connections.add(new Vector2D(0, westRandom.nextInt(mazeSizeZ)));
        // North
        connections.add(new Vector2D(northRandom.nextInt(mazeSizeX), 0));
        // South
        connections.add(new Vector2D(southRandom.nextInt(mazeSizeX), mazeSizeZ - 1));
        return connections;
    }

    private List<Vec2i> addConnections(BlockPos mazePos, int mazeSizeX, int mazeSizeZ, int spacingX, int spacingZ, int a) {
        long seed = Cubliminal.SERVER.getSeed();
        Random eastRandom = Random.create(LimlibHelper.blockSeed(mazePos.add(mazeSizeX * spacingX - 1, 0, 0)) + seed);
        Random westRandom = Random.create(LimlibHelper.blockSeed(mazePos.add(-1, 0, 0)) + seed);
        Random northRandom = Random.create(LimlibHelper.blockSeed(mazePos) + seed);
        Random southRandom = Random.create(LimlibHelper.blockSeed(mazePos.add(0, 0, mazeSizeZ * spacingZ)) + seed);
        List<Vec2i> connections = new ArrayList<>();
        // East
        connections.add(new Vec2i(mazeSizeX - 1, eastRandom.nextBetween(-a, mazeSizeZ + a - 1)));
        // West
        connections.add(new Vec2i(0, westRandom.nextBetween(-a, mazeSizeZ + a - 1)));
        // North
        connections.add(new Vec2i(northRandom.nextBetween(-a, mazeSizeX + a - 1), 0));
        // South
        connections.add(new Vec2i(southRandom.nextBetween(-a, mazeSizeX + a - 1), mazeSizeZ - 1));
        return connections;
    }
}