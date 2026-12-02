// Credit: Ludocrypt, author of Limlib
// Check out: https://github.com/LudoCrypt/Liminal-Library

package net.ludocrypt.limlib.api.world;

import com.mojang.datafixers.util.Pair;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.painting.PaintingEntity;
import net.minecraft.entity.decoration.painting.PaintingVariant;
import net.minecraft.nbt.*;
import net.minecraft.registry.Registries;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.ChunkRegion;
import org.apache.logging.log4j.util.TriConsumer;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;

public class NbtPlacerUtil {

	public final NbtCompound storedNbt;
	public final HashMap<BlockPos, Pair<BlockState, Optional<NbtCompound>>> positions;
	public final NbtList entities;
	public final BlockPos lowestPos;
	public final int sizeX;
	public final int sizeY;
	public final int sizeZ;
	public final Vec3i sizeVector;

	public NbtPlacerUtil(NbtCompound storedNbt, HashMap<BlockPos, Pair<BlockState, Optional<NbtCompound>>> positions,
			NbtList entities, BlockPos lowestPos, int sizeX, int sizeY, int sizeZ) {
		this.storedNbt = storedNbt;
		this.positions = positions;
		this.entities = entities;
		this.lowestPos = lowestPos;
		this.sizeX = sizeX;
		this.sizeY = sizeY;
		this.sizeZ = sizeZ;
		this.sizeVector = new Vec3i(sizeX, sizeY, sizeZ);
	}

	public NbtPlacerUtil(NbtCompound storedNbt, HashMap<BlockPos, Pair<BlockState, Optional<NbtCompound>>> positions,
			NbtList entities, BlockPos lowestPos, BlockPos sizePos) {
		this(storedNbt, positions, entities, lowestPos, sizePos.getX(), sizePos.getY(), sizePos.getZ());
	}

	public NbtPlacerUtil manipulate(Manipulation manipulation) {
		NbtList paletteList = storedNbt.getList("palette", 10);
		HashMap<Integer, BlockState> palette = new HashMap<>(paletteList.size());
		List<NbtCompound> paletteCompoundList = paletteList
				.stream()
				.filter(nbtElement -> nbtElement instanceof NbtCompound)
				.map(element -> (NbtCompound) element)
				.toList();

		for (int i = 0; i < paletteCompoundList.size(); i++) {
			palette.put(i, NbtHelper
					.toBlockState(Registries.BLOCK, paletteCompoundList.get(i))
					.rotate(manipulation.getRotation())
					.mirror(manipulation.getMirror())
			);
		}

		NbtList sizeList = storedNbt.getList("size", 3);
		BlockPos sizeVectorRotated = NbtPlacerUtil
				.mirror(
						new BlockPos(sizeList.getInt(0), sizeList.getInt(1), sizeList.getInt(2)).rotate(manipulation.getRotation()),
						manipulation.getMirror());
		BlockPos sizeVector = new BlockPos(Math.abs(sizeVectorRotated.getX()), Math.abs(sizeVectorRotated.getY()),
				Math.abs(sizeVectorRotated.getZ()));
		NbtList positionsList = storedNbt.getList("blocks", 10);
		BlockPos a = mirror(rotate(BlockPos.ORIGIN, manipulation.getRotation()), manipulation.getMirror());
		BlockPos b = mirror(rotate(new BlockPos(sizeList.getInt(0) - 1, sizeList.getInt(1) - 1, sizeList.getInt(2) - 1),
				manipulation.getRotation()), manipulation.getMirror());
		BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));

		HashMap<BlockPos, Pair<BlockState, Optional<NbtCompound>>> positions = new HashMap<>(positionsList.size());
		positionsList.stream()
				.filter(element -> element instanceof NbtCompound)
				.map(element -> (NbtCompound) element)
				.forEach(compound -> {
					NbtList p = compound.getList("pos", 3);
					BlockPos t = mirror(new BlockPos(p.getInt(0), p.getInt(1), p.getInt(2)).rotate(manipulation.getRotation()),
							manipulation.getMirror());
					positions.put(t.subtract(min),
							Pair.of(palette.get(compound.getInt("state")),
									compound.contains("nbt", NbtElement.COMPOUND_TYPE) ? Optional.of(compound.getCompound("nbt")) : emptyNbt()));
				});
		return new NbtPlacerUtil(storedNbt, positions, storedNbt.getList("entities", 10),
				transformSize(sizeVector, manipulation.getRotation(), manipulation.getMirror()), sizeVector);
	}

	public static Optional<NbtPlacerUtil> loadSafe(Identifier id, ResourceManager manager) {

		try {
			Optional<NbtCompound> nbtOptional = loadNbtSafe(id, manager);

			if (nbtOptional.isPresent()) {
				NbtCompound nbt = nbtOptional.get();
				NbtList paletteList = nbt.getList("palette", 10);
				HashMap<Integer, BlockState> palette = new HashMap<>(paletteList.size());
				List<NbtCompound> paletteCompoundList = paletteList
						.stream()
						.filter(nbtElement -> nbtElement instanceof NbtCompound)
						.map(element -> (NbtCompound) element)
						.toList();

				for (int i = 0; i < paletteCompoundList.size(); i++) {
					palette.put(i, NbtHelper.toBlockState(Registries.BLOCK, paletteCompoundList.get(i)));
				}

				NbtList sizeList = nbt.getList("size", 3);
				BlockPos sizeVectorRotated = new BlockPos(sizeList.getInt(0), sizeList.getInt(1), sizeList.getInt(2));
				BlockPos sizeVector = new BlockPos(Math.abs(sizeVectorRotated.getX()), Math.abs(sizeVectorRotated.getY()),
						Math.abs(sizeVectorRotated.getZ()));
				NbtList positionsList = nbt.getList("blocks", 10);
				HashMap<BlockPos, Pair<BlockState, Optional<NbtCompound>>> positions = new HashMap<>(positionsList.size());
				positionsList.stream()
						.filter(element -> element instanceof NbtCompound)
						.map(element -> (NbtCompound) element)
						.forEach(compound -> {
							NbtList p = compound.getList("pos", 3);
							positions.put(new BlockPos(p.getInt(0), p.getInt(1), p.getInt(2)),
									Pair.of(palette.get(compound.getInt("state")),
											compound.contains("nbt", NbtElement.COMPOUND_TYPE) ? Optional.of(compound.getCompound("nbt")) : emptyNbt()));
						});
				return Optional.of(new NbtPlacerUtil(nbt, positions, nbt.getList("entities", 10), BlockPos.ORIGIN, sizeVector));
			}

			throw new NullPointerException();
		} catch (Exception e) {
			e.printStackTrace();
			return Optional.empty();
		}

	}

	public static NbtPlacerUtil load(Identifier id, ResourceManager manager) {
		return loadSafe(id, manager).get();
	}

	private static Optional<NbtCompound> emptyNbt() {
		return Optional.empty();
	}

	public static Optional<NbtCompound> loadNbtSafe(Identifier id, ResourceManager manager) {

		try {
			return Optional.ofNullable(readStructure(manager.getResource(id).get()));
		} catch (Exception e) {
			e.printStackTrace();
			return Optional.empty();
		}

	}

	public static NbtCompound readStructure(Resource resource) throws IOException {
		InputStream stream = resource.getInputStream();
		NbtCompound nbt = NbtIo.readCompressed(stream, NbtSizeTracker.ofUnlimitedBytes());
		stream.close();
		return nbt;
	}

	public NbtPlacerUtil generateNbt(ChunkRegion region, BlockPos at,
			TriConsumer<BlockPos, BlockState, Optional<NbtCompound>> consumer) {
		return generateNbt(region, BlockPos.ZERO, at, at.add(this.sizeVector), consumer);
	}

	public NbtPlacerUtil generateNbt(ChunkRegion region, Vec3i offset, BlockPos from, BlockPos to,
			TriConsumer<BlockPos, BlockState, Optional<NbtCompound>> consumer) {

		for (int xi = 0; xi < Math.min(to.subtract(from).getX(), this.sizeX); xi++) {

			for (int yi = 0; yi < Math.min(to.subtract(from).getY(), this.sizeY); yi++) {

				for (int zi = 0; zi < Math.min(to.subtract(from).getZ(), this.sizeZ); zi++) {
					BlockPos pos = new BlockPos(xi, yi, zi);
					Pair<BlockState, Optional<NbtCompound>> pair = this.positions.get(pos.add(offset));

					if (pair != null) {
						BlockState state = pair.getFirst();
						Optional<NbtCompound> nbt = pair.getSecond();

						if (state != null) {
							consumer.accept(from.add(pos), state, nbt);
						}

					}

				}

			}

		}

		return this;
	}

	public NbtPlacerUtil spawnEntities(ChunkRegion region, BlockPos pos, net.ludocrypt.limlib.api.world.Manipulation manipulation) {
		return spawnEntities(region, BlockPos.ORIGIN, pos, pos.add(this.sizeX, this.sizeY, this.sizeZ), manipulation);
	}

	public NbtPlacerUtil spawnEntities(ChunkRegion region, BlockPos offset, BlockPos from, BlockPos to,
			net.ludocrypt.limlib.api.world.Manipulation manipulation) {
		this.entities.forEach((nbtElement) -> spawnEntity(nbtElement, region, offset, from, to, manipulation));
		return this;
	}

	public NbtPlacerUtil spawnEntity(NbtElement nbtElement, ChunkRegion region, BlockPos offset,
									 BlockPos from, BlockPos to, Manipulation manipulation) {
		NbtCompound entityCompound = (NbtCompound) nbtElement;
		NbtList nbtPos = entityCompound.getList("pos", 6);
		Vec3d relativeLocation = mirror(rotate(new Vec3d(
				nbtPos.getDouble(0), nbtPos.getDouble(1), nbtPos.getDouble(2)),
						manipulation.getRotation()), manipulation.getMirror()).subtract(Vec3d.of(lowestPos));
		Vec3d realPosition = relativeLocation.add(Vec3d.of(from.subtract(offset)));
        BlockPos max = to.subtract(from).add(offset);

		if (!((relativeLocation.getX() < max.getX() && relativeLocation.getX() >= offset.getX()) && (relativeLocation
				.getY() < max.getY() && relativeLocation
				.getY() >= offset.getY()) && (relativeLocation.getZ() < max.getZ() && relativeLocation.getZ() >= offset.getZ()))) {
			return this;
		}

		NbtCompound nbt = entityCompound.getCompound("nbt").copy();
		nbt.remove("Pos");
		nbt.remove("UUID");
		NbtList posList = new NbtList();
		posList.add(NbtDouble.of(realPosition.x));
		posList.add(NbtDouble.of(realPosition.y));
		posList.add(NbtDouble.of(realPosition.z));
		nbt.put("Pos", posList);
		NbtList rotationList = new NbtList();
		NbtList entityRotationList = nbt.getList("Rotation", 5);
		float yawRotation = applyMirror(applyRotation(entityRotationList.getFloat(0), manipulation.getRotation()),
				manipulation.getMirror());
		rotationList.add(NbtFloat.of(yawRotation));
		rotationList.add(NbtFloat.of(entityRotationList.getFloat(1)));
		nbt.remove("Rotation");
		nbt.put("Rotation", rotationList);

		if (nbt.contains("facing")) {
			Direction dir = mirror(manipulation.getRotation().rotate(Direction
					.fromHorizontal(nbt.getByte("facing"))), manipulation.getMirror());
			nbt.remove("facing");
			nbt.putByte("facing", (byte) dir.getHorizontal());
		}
		if (nbt.contains("Facing")) {
			Direction dir = mirror(manipulation.getRotation().rotate(Direction
					.byId(nbt.getByte("Facing"))), manipulation.getMirror());
			nbt.remove("Facing");
			nbt.putByte("Facing", (byte) dir.getId());
		}

		if (nbt.contains("TileX", 3) && nbt.contains("TileY", 3) && nbt.contains("TileZ", 3)) {
			nbt.remove("TileX");
			nbt.remove("TileY");
			nbt.remove("TileZ");
			nbt.putInt("TileX", MathHelper.floor(realPosition.x));
			nbt.putInt("TileY", MathHelper.floor(realPosition.y));
			nbt.putInt("TileZ", MathHelper.floor(realPosition.z));
		}

		Optional<Entity> optionalEntity = getEntity(region, nbt);

		if (optionalEntity.isPresent()) {
			Entity entity = optionalEntity.get();
			entity.refreshPositionAndAngles(realPosition.x, realPosition.y, realPosition.z, yawRotation, entity.getPitch());

			if (entity instanceof PaintingEntity painting) {
				BlockPos.Mutable pos = new BlockPos.Mutable();
				pos.set(painting.getAttachedBlockPos());
				PaintingVariant variant = painting.getVariant().value();

				if (variant.height() % 2 == 0) {
					pos.move(0, -1, 0);
				}

				Direction direction = painting.getFacing();
				if (variant.width() % 2 == 0 && (direction == Direction.WEST || direction == Direction.SOUTH)) {
					pos.move(direction.rotateYClockwise().getVector());
				}

				painting.setPosition(pos.toCenterPos());
			}

			region.spawnEntity(entity);
		}

		return this;
	}

	@SuppressWarnings("deprecation")
	public static Optional<Entity> getEntity(ChunkRegion region, NbtCompound nbt) {

		try {
			return EntityType.getEntityFromNbt(nbt, region.toServerWorld(), SpawnReason.CHUNK_GENERATION);
		} catch (Exception e) {
			return Optional.empty();
		}

	}

	public static Vec3d rotate(Vec3d in, BlockRotation rotation) {

        return switch (rotation) {
			case NONE -> in;
            case CLOCKWISE_90 -> new Vec3d(-in.getZ(), in.getY(), in.getX());
            case CLOCKWISE_180 -> new Vec3d(-in.getX(), in.getY(), -in.getZ());
            case COUNTERCLOCKWISE_90 -> new Vec3d(in.getZ(), in.getY(), -in.getX());
        };

	}

	public static Vec3d mirror(Vec3d in, BlockMirror mirror) {

        return switch (mirror) {
            case NONE -> in;
            case LEFT_RIGHT -> new Vec3d(in.getX(), in.getY(), -in.getZ());
            case FRONT_BACK -> new Vec3d(-in.getX(), in.getY(), in.getZ());
        };

	}

	public static BlockPos rotate(BlockPos in, BlockRotation rotation) {

        return switch (rotation) {
            case NONE -> in;
            case CLOCKWISE_90 -> new BlockPos(-in.getZ(), in.getY(), in.getX());
            case CLOCKWISE_180 -> new BlockPos(-in.getX(), in.getY(), -in.getZ());
            case COUNTERCLOCKWISE_90 -> new BlockPos(in.getZ(), in.getY(), -in.getX());
        };

	}

	public static BlockPos mirror(BlockPos in, BlockMirror mirror) {

        return switch (mirror) {
            case NONE -> in;
            case LEFT_RIGHT -> new BlockPos(in.getX(), in.getY(), -in.getZ());
            case FRONT_BACK -> new BlockPos(-in.getX(), in.getY(), in.getZ());
        };

	}

	public static BlockPos transformSize(BlockPos in, BlockRotation rotation, BlockMirror mirror) {
		BlockPos origin = BlockPos.ORIGIN;
		BlockPos xPin = mirror(rotate(new BlockPos(in.getX(), 0, 0), rotation), mirror);
		BlockPos zPin = mirror(rotate(new BlockPos(0, 0, in.getZ()), rotation), mirror);
		BlockPos pin = mirror(rotate(new BlockPos(in.getX(), 0, in.getZ()), rotation), mirror);
		return findBottomLeftVertex(origin, xPin, zPin, pin);
	}

	public static BlockPos findBottomLeftVertex(BlockPos v1, BlockPos v2, BlockPos v3, BlockPos v4) {
		BlockPos[] vertices = { v1, v2, v3, v4 };
		Arrays.sort(vertices, Comparator.comparingInt(BlockPos::getX));
		Arrays.sort(vertices, Comparator.comparingInt(BlockPos::getZ));
		return vertices[0];
	}

	public Direction mirror(Direction in, BlockMirror mirror) {

		switch (mirror) {
			case LEFT_RIGHT:
				if (in.getAxis().equals(Direction.Axis.Z)) {
					return in.getOpposite();
				}
				break;
			case FRONT_BACK:
				if (in.getAxis().equals(Direction.Axis.X)) {
					return in.getOpposite();
				}
				break;
			case NONE:
			default:
				break;
		}

		return in;
	}

	public float applyRotation(float in, BlockRotation rotation) {
		float f = MathHelper.wrapDegrees(in);

        return switch (rotation) {
            case CLOCKWISE_180 -> f + 180.0F;
            case COUNTERCLOCKWISE_90 -> f + 270.0F;
            case CLOCKWISE_90 -> f + 90.0F;
            default -> f;
        };

	}

	public float applyMirror(float in, BlockMirror mirror) {
		float f = MathHelper.wrapDegrees(in);

        return switch (mirror) {
            case LEFT_RIGHT -> 180.0F - f;
            case FRONT_BACK -> -f;
            default -> f;
        };

	}

	public static Vec3d abs(Vec3d in) {
		return new Vec3d(Math.abs(in.getX()), Math.abs(in.getY()), Math.abs(in.getZ()));
	}

	public static NbtList createNbtIntList(int... ints) {
		NbtList nbtList = new NbtList();

        for (int i : ints) {
            nbtList.add(NbtInt.of(i));
        }

		return nbtList;
	}

}
