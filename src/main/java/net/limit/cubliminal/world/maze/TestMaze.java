package net.limit.cubliminal.world.maze;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Lists;
import com.google.common.collect.SetMultimap;
import com.mojang.datafixers.util.Pair;
import io.github.jdiemke.triangulation.DelaunayTriangulator;
import io.github.jdiemke.triangulation.Edge2D;
import io.github.jdiemke.triangulation.NotEnoughPointsException;
import io.github.jdiemke.triangulation.Vector2D;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import net.limit.cubliminal.Cubliminal;
import net.limit.cubliminal.util.Grid2D;
import net.limit.cubliminal.world.placement.MSTree;
import net.limit.cubliminal.world.room.Door;
import net.limit.cubliminal.world.room.Room;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

public class TestMaze extends SpecialMaze {

    private final float bias;
    private final boolean simple;
    private final Grid2D<Boolean> occupied;
    private final SetMultimap<Vec2i, Door.Instance> doors;
    private final ObjectLinkedOpenHashSet<Vector2D> nodes;
    private final List<Vector2D> connections;
    private List<Edge2D> mst;
    private Random random;

    public TestMaze(int sizeX, int sizeZ, float bias, boolean simple) {
        super(sizeX, sizeZ);
        this.bias = bias;
        this.simple = simple;
        this.occupied = new Grid2D<>(sizeX, sizeZ, false);
        this.doors = LinkedHashMultimap.create();
        this.nodes = new ObjectLinkedOpenHashSet<>();
        this.connections = new ArrayList<>(4);
    }

    @Override
    public void create() {
        if (simple) {
            this.generateCorridors();
        } else {
            this.solveGraph();
            this.generateHalls();
        }
    }

    private void generateCorridors() {
        // Generate maze using dfs (copy of Limlib's DepthFirstMaze)
        visit(Vec2i.ZERO);
        this.visitedCells++;
        this.stack.push(Vec2i.ZERO);

        while (!this.stack.isEmpty() && visitedCells < this.width * this.height) {
            List<Face> neighbours = Lists.newArrayList();

            for (Face face : Face.values()) {
                if (this.hasNeighbour(this.stack.peek(), face)) {
                    neighbours.add(face);
                }
            }

            if (!neighbours.isEmpty()) {
                Face nextFace = neighbours.get(random.nextInt(neighbours.size()));

                this.cellState(this.stack.peek()).go(nextFace);
                this.cellState(this.stack.peek().go(nextFace)).go(nextFace.mirror());
                this.visit(this.stack.peek().go(nextFace));
                this.stack.push(this.stack.peek().go(nextFace));

                this.visitedCells++;

            } else {
                this.stack.pop();
            }
        }
    }

    private void generateHalls() {
        if (mst == null) return;

        for (Edge2D edge : mst) {
            generateHall(
                    new Vec2i((int) edge.a.x, (int) edge.a.y),
                    new Vec2i((int) edge.b.x, (int) edge.b.y)
            );
        }
    }

    private void generateHall(Vec2i start, Vec2i end) {
        visitedCells++;
        visit(start);

        Stack<Vec2i> corridor = new Stack<>();
        stack.push(start);
        corridor.push(start);

        while (!corridor.isEmpty()) {
            Vec2i current = corridor.peek();

            if (current.equals(end)) {
                resetVisited();
                break;
            }

            Face next = getNextDirection(current, end);

            if (next == null) {
                stack.pop();
                corridor.pop();
                continue;
            }

            moveTo(current, next, corridor);
        }
    }

    private Face getNextDirection(Vec2i cell, Vec2i end) {
        List<Face> options = new ArrayList<>();
        List<Face> preferred = new ArrayList<>();

        int smallestDistance = Integer.MAX_VALUE;
        boolean followingPath = false;

        for (Face face : Face.values()) {
            if (!hasNeighbour(cell, face)) continue;

            int distance = manhattanDistance(cell.go(face), end);
            boolean visited = stack.contains(cell.go(face));

            if (distance <= smallestDistance) {
                if (distance < smallestDistance || (!followingPath && visited)) {
                    smallestDistance = distance;
                    preferred.clear();
                    preferred.add(face);
                    followingPath = visited;
                } else if (visited == followingPath) {
                    preferred.add(face);
                }
            }

            options.add(face);
        }

        if (options.isEmpty()) return null;

        if (followingPath || random.nextInt(8) > 0) {
            options = preferred;
        }

        return chooseDirection(cell, options);
    }

    private Face chooseDirection(Vec2i cell, List<Face> options) {
        Face direction = dir(cell);

        if (random.nextFloat() > bias && options.contains(direction)) {
            return direction;
        }

        return options.get(random.nextInt(options.size()));
    }

    private void moveTo(Vec2i cell, Face direction, Stack<Vec2i> corridor) {
        Vec2i next = cell.go(direction);

        cellState(cell).go(direction);
        cellState(next).go(direction.mirror());

        visit(next);

        stack.push(next);
        corridor.push(next);
        visitedCells++;
    }

    private void resetVisited() {
        for (CellState cellState : maze) {
            visit(cellState.getPosition(), false);
        }
    }

    @Override
    public boolean hasNeighbour(Vec2i vec, Face face) {
        Vec2i adj = vec.go(face);
        return super.hasNeighbour(vec, face) && !occupied.get(adj);
    }

    private void solveGraph() {
        // Triangulate room positions to create a graph-based layout
        try {
            DelaunayTriangulator triangulator = new DelaunayTriangulator(nodes.stream().toList());
            triangulator.triangulate();
            // Collect all the unique edges
            mst = MSTree.buildCorridors(nodes, doors, triangulator.getTriangles(), connections, random);
        } catch (NotEnoughPointsException e) {
            Cubliminal.LOGGER.error(e.getMessage());
        }
    }

    public void addRoom(Vec2i pos, Room.Instance room) {
        room.place(this, pos.x(), pos.y()).forEach(door -> this.addDoor(pos, door));
        for (int x = 0; x < room.sizeX(); x++) {
            for (int z = 0; z < room.sizeZ(); z++) {
                occupied.put(true, pos.x() + x, pos.y() + z);
            }
        }
    }

    public void addDoor(Vec2i roomPos, Door door) {
        Door.Instance instance = Door.Instance.of(roomPos, door.facing());
        Vec2i entryPos = instance.entry(
                door.relativePos().x() + roomPos.x(),
                door.relativePos().y() + roomPos.y());
        this.addDoorInstance(entryPos, instance);
    }

    public void addDoorInstance(Vec2i entryPos, Door.Instance instance) {
        this.cellState(entryPos).go(instance.facing().mirror());
        this.doors.put(entryPos, instance);
        this.nodes.add(new Vector2D(entryPos.x(), entryPos.y()));
    }

    public void addConnection(Pair<Face, Vec2i> pair) {
        Vec2i entryPos = pair.getSecond();
        Door.Instance instance = new Door.Instance(entryPos, pair.getFirst());
        this.cellState(entryPos).go(instance.facing());
        this.doors.put(entryPos, instance);
        // Using the same vector instance is necessary because even with same x y different instances aren't recognized as equal
        Vector2D vec = new Vector2D(entryPos.x(), entryPos.y());
        this.nodes.add(vec);
        this.connections.add(vec);
    }

    public Grid2D<Boolean> getOccupied() {
        return this.occupied;
    }

    public void setRandom(Random random) {
        this.random = random;
    }
}
