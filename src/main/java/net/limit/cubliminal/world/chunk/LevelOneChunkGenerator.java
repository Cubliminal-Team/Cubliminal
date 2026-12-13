package net.limit.cubliminal.world.chunk;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.limit.cubliminal.block.custom.template.BlockVariantHolder;
import net.limit.cubliminal.init.CubliminalBiomes;
import net.limit.cubliminal.access.ChunkAccessor;
import net.limit.cubliminal.level.Level;
import net.limit.cubliminal.level.LevelWithMaze;
import net.limit.cubliminal.level.Levels;
import net.limit.cubliminal.world.biome.source.LevelOneBiomeSource;
import net.limit.cubliminal.world.maze.*;
import net.limit.cubliminal.world.placement.DensitySampler;
import net.limit.cubliminal.world.maze.TestMazeRegion;
import net.ludocrypt.limlib.api.world.LimlibHelper;
import net.ludocrypt.limlib.api.world.Manipulation;
import net.ludocrypt.limlib.api.world.NbtGroup;
import net.ludocrypt.limlib.api.world.maze.*;
import net.ludocrypt.limlib.api.world.maze.MazeComponent.*;
import net.minecraft.block.*;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.Blender;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.*;
import java.util.concurrent.CompletableFuture;

public class LevelOneChunkGenerator extends BackroomsChunkGenerator {
	public static final MapCodec<LevelOneChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			LevelOneBiomeSource.CODEC.fieldOf("biome_source").stable().forGetter(chunkGenerator -> chunkGenerator.biomeSource),
			NbtGroup.CODEC.fieldOf("group").stable().forGetter(chunkGenerator -> chunkGenerator.nbtGroup)
	).apply(instance, instance.stable(LevelOneChunkGenerator::new)));

	private final LevelOneBiomeSource biomeSource;
	public final MazeRegionGenerator<TestMaze, TestMazeRegion> testMazeGenerator;
	public final DensitySampler densitySampler;
	private final LevelWithMaze level;
	private final int spacingX;
	private final int layerHeight;
	private final int spacingZ;
	private final int layerCount;

	public LevelOneChunkGenerator(LevelOneBiomeSource biomeSource, NbtGroup group) {
		super(biomeSource, group);
		this.biomeSource = biomeSource;
		this.level = Levels.LEVEL_1;
		this.testMazeGenerator = MazeRegionGenerator.create(level);
		this.spacingX = level.spacing_x;
		this.layerHeight = level.layer_height;
		this.spacingZ = level.spacing_z;
		this.layerCount = level.layer_count;
		this.densitySampler = new DensitySampler(level.maze_size_x, level.maze_size_z);
	}

	public static NbtGroup createGroup() {
		return NbtGroup.Builder
				.create(Levels.LEVEL_1.name)
				.with("f", "aquila_sector_f")
				.with("l", "aquila_sector_l")
				.with("n", "aquila_sector_n")
				.with("t", "aquila_sector_t")
				.with("parking", 1, 10)
				.with("ramp", "n_1", "n_2", "n_3", "s_1", "s_2", "s_3", "w_1", "w_2", "w_3", "e_1", "e_2", "e_3")
				.with("entrance")
				.with("room", "room_1_0", "room_2_0", "room_2_1", "room_3_0", "room_3_1", "small", "medium", "pk_0", "pk_1", "pk_2", "pk_3", "test/entity_test")
				.with("connection", "test_connection_0", "test_connection_1", "corridor_connection_1_0", "corridor_connection_1_1")
				.with("c_n_i", 1, 15)
				.with("c_n_l", 1, 15)
				.with("c_n_f", 1, 15)
				.with("c_n_t", 1, 15)
				.with("c_n_n", 1, 15)
				.with("empty", "empty")
				.with("marker", "outskirt", "placement_attempt", "dummy", "empty")
				.with("room/corridors", "bookshelf_0", "bookshelf_1", "bookshelf_2", "tent_cauldrons", "tent_cyan", "tent_gray", "tent_smoker", "computer_room_0", "computer_room_1", "computer_room_2", "computer_room_3")
				.with("test", "big", "medium", "small")
				.build();
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> getCodec() {
		return CODEC;
	}

	public TestMazeRegion testCreateRegion(ChunkRegion region, BlockPos regionPos, int mazeSizeX, int mazeSizeZ, Random random) {
		TestMazeRegion mazeRegion = new TestMazeRegion(layerHeight, layerCount);
		mazeRegion.generateMazes(
				biomeSource, densitySampler, regionPos, mazeSizeX, layerCount,
				mazeSizeZ, spacingX, layerHeight, spacingZ, level.maze_seed_modifier + region.getSeed()
		);
		return mazeRegion;
	}

	public void testDecorateMaze(ChunkRegion region, TestMaze maze, BlockPos mazePos, CellState cellState, BlockPos cellPos, Random random) {
		BlockPos placementPos = cellPos.up();
		if (cellState instanceof SpecialCellState special) {
			special.decorate(manipulation -> generateNbt(region, placementPos, special.nbtId(nbtGroup, random), manipulation));
		} else {
			Pair<MazePiece, Manipulation> piece = MazePiece.getFromCell(cellState, random);
			MazePiece type = piece.getFirst();
			if (type != MazePiece.E) {
				RegistryKey<Biome> biome = biomeSource.calcBiome(placementPos).getKey().orElseThrow();
				if (biome.equals(CubliminalBiomes.HABITABLE_CORRIDORS_BIOME)) {
					generateNbt(region, placementPos, nbtGroup.pick("c_n_" + type.getAsLetter(), random), piece.getSecond());
				}
			}
		}
	}

	@Override
	public void buildSurface(ChunkRegion region, StructureAccessor structureManager, NoiseConfig randomState, Chunk chunk) {
		BlockPos startPos = chunk.getPos().getStartPos();
		int startX = startPos.getX();
		int startY = startPos.getY();
		int startZ = startPos.getZ();
		// Fill air gaps
		Random chunkRandom = Random.create(LimlibHelper.blockSeed(startX, startY, startZ));
		BlockPos.Mutable mutable = startPos.mutableCopy();
		for (int dy = 0; dy < this.getWorldHeight(); dy++) {
			mutable.setY(startY + dy);
			for (int dx = 0; dx < 16; dx++) {
				mutable.setX(startX + dx);
				for (int dz = 0; dz < 16; dz++) {
					mutable.setZ(startZ + dz);
					region.setBlockState(mutable, chunkRandom.nextFloat() < 0.3 ? Blocks.SMOOTH_BASALT.getDefaultState() : Blocks.DEEPSLATE.getDefaultState(), Block.FORCE_STATE, 0);
				}
			}
		}
	}

	@Override
	public void generateFeatures(StructureWorldAccess world, Chunk chunk, StructureAccessor structureAccessor) {
		BlockPos startPos = chunk.getPos().getStartPos();
		this.testMazeGenerator.generateMazeRegion(startPos, (ChunkRegion) world, layerCount, this::testCreateRegion, this::testDecorateMaze);
		super.generateFeatures(world, chunk, structureAccessor);
	}

    @Override
	public CompletableFuture<Chunk> populateBiomes(NoiseConfig noiseConfig, Blender blender, StructureAccessor structureAccessor, Chunk chunk) {
		return CompletableFuture.supplyAsync(() -> {
			((ChunkAccessor) chunk).cubliminal$sectionPopulateBiomes(this.biomeSource);
			return chunk;
		}, Util.getMainWorkerExecutor().named("init_biomes"));
	}

	@Override
	protected void modifyStructure(ChunkRegion region, BlockPos pos, BlockState state, Optional<NbtCompound> blockEntityNbt, int update) {
		super.modifyStructure(region, pos, state, blockEntityNbt, update);
		if (state.getBlock() instanceof BlockVariantHolder holder) {
			holder.changeToVariant(region, state, pos);
		}
	}

	@Override
	public int getPlacementRadius() {
		return 2;
	}

	@Override
	public int getMinimumY() {
		return this.level.min_y;
	}

	@Override
	public int getWorldHeight() {
		return this.level.world_height;
	}

	@Override
	public Level getLevel() {
		return this.level;
	}
}
