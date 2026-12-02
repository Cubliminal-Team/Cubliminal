// Credit: Ludocrypt, author of Limlib
// Check out: https://github.com/LudoCrypt/Liminal-Library

package net.ludocrypt.limlib.api.world.maze;

import net.minecraft.nbt.NbtCompound;

import java.util.Stack;

public abstract class DepthLikeMaze extends MazeComponent {

	public Stack<Vec2i> stack = new Stack<>();

	public int visitedCells = 0;

	public DepthLikeMaze(int width, int height) {
		super(width, height);
	}

	public boolean hasNeighbourUp(Vec2i vec) {
		return fits(vec.up()) && !visited(vec.up());
	}

	public boolean hasNeighbourRight(Vec2i vec) {
		return fits(vec.right()) && !visited(vec.right());
	}

	public boolean hasNeighbourDown(Vec2i vec) {
		return fits(vec.down()) && !visited(vec.down());
	}

	public boolean hasNeighbourLeft(Vec2i vec) {
		return fits(vec.left()) && !visited(vec.left());
	}

	public boolean hasNeighbours(Vec2i vec) {
		return this.hasNeighbourUp(vec) || this.hasNeighbourRight(vec) || this.hasNeighbourDown(vec) || this
			.hasNeighbourLeft(vec);
	}

	public boolean hasNeighbour(Vec2i vec, Face face) {
		return switch (face) {
			case UP -> hasNeighbourUp(vec);
			case DOWN -> hasNeighbourDown(vec);
			case LEFT -> hasNeighbourLeft(vec);
			case RIGHT -> hasNeighbourRight(vec);
		};
	}

	public NbtCompound visit(Vec2i vec) {
		return visit(vec, true);
	}

	public NbtCompound visit(Vec2i vec, boolean visited) {
		NbtCompound appendage = new NbtCompound();
		appendage.putBoolean("visited", visited);
		cellState(vec).getExtra().put("visited", appendage);
		return appendage;
	}

	public boolean visited(Vec2i vec) {
		return cellState(vec).getExtra().containsKey("visited") && cellState(vec).getExtra().get("visited").getBoolean("visited");
	}

}
