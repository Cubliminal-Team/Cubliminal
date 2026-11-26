package net.limit.cubliminal.util;

import net.ludocrypt.limlib.api.world.maze.MazeComponent.Vec2i;

public class Grid2D<T> {

    private final int sizeX, sizeY;
    private final T[] array;

    @SuppressWarnings("unchecked")
    public Grid2D(int sizeX, int sizeY) {
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.array = (T[]) new Object[sizeX * sizeY];
    }

    public Grid2D(int sizeX, int sizeY, T defaultValue) {
        this(sizeX, sizeY);
        for (int x = 0; x < sizeX; x++) {
            for (int y = 0; y < sizeY; y++) {
                this.put(defaultValue, x, y);
            }
        }
    }

    public int size() {
        return sizeX * sizeY;
    }

    public int sizeX() {
        return sizeX;
    }

    public int sizeY() {
        return sizeY;
    }

    public T get(int x, int y) {
        return array[y * sizeX + x];
    }

    public T get(Vec2i xy) {
        return array[xy.y() * sizeX + xy.x()];
    }

    public void put(T element, int x, int y) {
        array[y * sizeX + x] = element;
    }

    public void put(T element, Vec2i xy) {
        array[xy.y() * sizeX + xy.x()] = element;
    }
}
