// Credit: Ludocrypt, author of Limlib
// Check out: https://github.com/LudoCrypt/Liminal-Library

package net.ludocrypt.limlib.api.world.chunk;

import net.ludocrypt.limlib.api.world.*;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.loot.LootTable;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.GenerationSettings;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.chunk.Chunk;

import java.util.Optional;
import java.util.function.Function;

public abstract class AbstractNbtChunkGenerator extends LiminalChunkGenerator {

	public final NbtGroup nbtGroup;
	public final FunctionMap<Identifier, NbtPlacerUtil, ResourceManager> structures;

	public AbstractNbtChunkGenerator(BiomeSource biomeSource, NbtGroup nbtGroup) {
		this(biomeSource, nbtGroup, new FunctionMap<>(NbtPlacerUtil::load));
	}

	public AbstractNbtChunkGenerator(BiomeSource biomeSource, Function<RegistryEntry<Biome>, GenerationSettings> generationSettingsGetter, NbtGroup nbtGroup) {
		this(biomeSource, generationSettingsGetter, nbtGroup, new FunctionMap<>(NbtPlacerUtil::load));
	}

	public AbstractNbtChunkGenerator(BiomeSource biomeSource, NbtGroup nbtGroup,
			FunctionMap<Identifier, NbtPlacerUtil, ResourceManager> structures) {
		super(biomeSource);
		this.nbtGroup = nbtGroup;
		this.structures = structures;
		this.nbtGroup.fill(structures);
	}

	public AbstractNbtChunkGenerator(BiomeSource biomeSource, Function<RegistryEntry<Biome>, GenerationSettings> generationSettingsGetter,
									 NbtGroup nbtGroup, FunctionMap<Identifier, NbtPlacerUtil, ResourceManager> structures) {
		super(biomeSource, generationSettingsGetter);
		this.nbtGroup = nbtGroup;
		this.structures = structures;
		this.nbtGroup.fill(structures);
	}

	public void generateNbt(ChunkRegion region, BlockPos at, Identifier id) {
		generateNbt(region, at, id, Manipulation.NONE);
	}

	public void generateNbt(ChunkRegion region, BlockPos at, Identifier id, Manipulation manipulation) {

		try {
			structures
				.eval(id, region.getServer().getResourceManager())
				.manipulate(manipulation)
				.generateNbt(region, at, (pos, state, nbt) -> this.modifyStructure(region, pos, state, nbt))
				.spawnEntities(region, at, manipulation);
		} catch (Exception e) {
			e.printStackTrace();
			throw new NullPointerException("Attempted to load undefined structure \'" + id + "\'");
		}

	}

	public void generateNbt(ChunkRegion region, BlockPos offset, BlockPos from, BlockPos to, Identifier id) {
		generateNbt(region, offset, from, to, id, Manipulation.NONE);
	}

	public void generateNbt(ChunkRegion region, BlockPos offset, BlockPos from, BlockPos to, Identifier id,
			Manipulation manipulation) {

		try {
			structures
				.eval(id, region.getServer().getResourceManager())
				.manipulate(manipulation)
				.generateNbt(region, offset, from, to, (pos, state, nbt) -> this.modifyStructure(region, pos, state, nbt))
				.spawnEntities(region, offset, from, to, manipulation);
		} catch (Exception e) {
			e.printStackTrace();
			throw new NullPointerException("Attempted to load undefined structure \'" + id + "\'");
		}

	}

	protected void modifyStructure(ChunkRegion region, BlockPos pos, BlockState state, Optional<NbtCompound> blockEntityNbt) {
		this.modifyStructure(region, pos, state, blockEntityNbt, Block.NOTIFY_LISTENERS);
	}

	protected void modifyStructure(ChunkRegion region, BlockPos pos, BlockState state, Optional<NbtCompound> blockEntityNbt, int update) {
		if (state.hasBlockEntity() && blockEntityNbt.isPresent()) {
			region.setBlockState(pos, state, update);
			BlockEntity blockEntity = region.getBlockEntity(pos);
			if (blockEntity != null && state.isOf(blockEntity.getCachedState().getBlock())) {
				this.readBlockEntityNbt(blockEntity, blockEntityNbt.get(), region.getRegistryManager());
				if (blockEntity instanceof LootableContainerBlockEntity lootTable) {
					lootTable.setLootTable(this.getContainerLootTable(lootTable), region.getSeed() + LimlibHelper.blockSeed(pos));
				}
			}
		} else {
			Chunk chunk = region.getChunk(pos);
			chunk.setBlockState(pos, state, false);
		}
	}

	protected void readBlockEntityNbt(BlockEntity blockEntity, NbtCompound blockEntityNbt, RegistryWrapper.WrapperLookup lookup) {
		blockEntity.read(blockEntityNbt, lookup);
	}

	protected RegistryKey<LootTable> getContainerLootTable(LootableContainerBlockEntity container) {
		return container.getLootTable();
	}

}
