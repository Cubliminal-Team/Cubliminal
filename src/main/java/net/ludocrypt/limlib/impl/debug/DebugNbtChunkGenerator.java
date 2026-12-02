// Credit: Ludocrypt, author of Limlib
// Check out: https://github.com/LudoCrypt/Liminal-Library

package net.ludocrypt.limlib.impl.debug;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.ludocrypt.limlib.api.world.NbtGroup;
import net.ludocrypt.limlib.api.world.NbtPlacerUtil;
import net.ludocrypt.limlib.api.world.chunk.AbstractNbtChunkGenerator;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.StructureBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.StructureBlockBlockEntity;
import net.minecraft.block.enums.StructureBlockMode;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.BuiltinRegistries;
import net.minecraft.registry.RegistryOps;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.collection.BoundedRegionArray;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.biome.source.FixedBiomeSource;
import net.minecraft.world.chunk.AbstractChunkHolder;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkGenerationContext;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.*;
import java.util.concurrent.CompletableFuture;

public class DebugNbtChunkGenerator extends AbstractNbtChunkGenerator {

	public static final MapCodec<DebugNbtChunkGenerator> CODEC = RecordCodecBuilder.mapCodec((instance) -> {
		return instance
			.group(RegistryOps.getEntryCodec(BiomeKeys.THE_VOID))
			.apply(instance, instance.stable(DebugNbtChunkGenerator::new));
	});
	BidirectionalMap<Identifier, BlockPos> positions = new BidirectionalMap<>();

	public DebugNbtChunkGenerator(RegistryEntry.Reference<Biome> reference) {
		super(new FixedBiomeSource(reference), new DebugNbtGroup());
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> getCodec() {
		return CODEC;
	}

	@Override
	public int getPlacementRadius() {
		return 4;
	}

	@Override
	public CompletableFuture<Chunk> populateNoise(ChunkRegion chunkRegion, ChunkGenerationContext context, BoundedRegionArray<AbstractChunkHolder> chunks, Chunk chunk) {
		if (chunk.getPos().getStartPos().getX() < 0 || chunk.getPos().getStartPos().getZ() < 0) {
			return CompletableFuture.completedFuture(chunk);
		}

		ResourceManager resourceManager = context.world().getServer().getResourceManager();

		if (positions.isEmpty()) {
			Map<Identifier, List<Resource>> ids = resourceManager
					.findAllResources("structure/nbt", (id) -> id.getPath().endsWith(".nbt"));
			Map<Identifier, NbtPlacerUtil> nbts = new LinkedHashMap<>();

			for (Identifier id : ids.keySet()) {
				NbtPlacerUtil nbt = NbtPlacerUtil.load(id, resourceManager);
				nbts.put(id, nbt);
			}

			List<Map.Entry<Identifier, NbtPlacerUtil>> sortedNbts = new ArrayList<>(nbts.entrySet());
			sortedNbts.sort(Map.Entry.comparingByKey());
			int maxSizeZ = 0;

			for (int i = 0; i < sortedNbts.size(); i++) {
				Map.Entry<Identifier, NbtPlacerUtil> entry = sortedNbts.get(i);
				BlockPos prevPos;
				BlockPos prevSize;

				if (i == 0) {
					prevPos = BlockPos.ORIGIN;
					prevSize = BlockPos.ORIGIN.add(-2, 0, 0);
				} else {
					prevPos = positions.get(sortedNbts.get(i - 1).getKey());
					prevSize = new BlockPos(sortedNbts.get(i - 1).getValue().sizeX, sortedNbts.get(i - 1).getValue().sizeY,
							sortedNbts.get(i - 1).getValue().sizeZ);
				}

				if (prevPos.getX() > 160) {
					prevPos = BlockPos.ORIGIN.add(-prevSize.getX() - 2, 0, prevPos.getZ() + maxSizeZ + 2);
					maxSizeZ = 0;
				}

				if (entry.getValue().sizeZ > maxSizeZ) {
					maxSizeZ = entry.getValue().sizeZ;
				}

				positions.put(entry.getKey(), prevPos.add(prevSize.getX() + 2, 0, 0));
				this.nbtGroup
						.getGroups()
						.computeIfAbsent("debug", (s) -> Lists.newArrayList())
						.add(entry.getKey().toString());
			}

			this.nbtGroup.fill(this.structures);
		}

		for (int x = 0; x < 16; x++) {

			for (int z = 0; z < 16; z++) {
				BlockPos pos = chunk.getPos().getStartPos().add(x, 10, z);

				if (positions.reverseMap.containsKey(pos.add(0, -10, 0))) {
					Identifier id = positions.reverseMap.get(pos.add(0, -10, 0));
					this.generateNbt(chunkRegion, pos, id);
					chunkRegion
							.setBlockState(pos.add(-1, -1, -1),
									Blocks.STRUCTURE_BLOCK.getDefaultState().with(StructureBlock.MODE, StructureBlockMode.SAVE),
									Block.FORCE_STATE);
					BlockEntity be = chunkRegion.getBlockEntity(pos.add(-1, -1, -1));

					if (be instanceof StructureBlockBlockEntity blockEntity) {
						blockEntity
								.setSize(new Vec3i(this.structures.eval(id, resourceManager).sizeX,
										this.structures.eval(id, resourceManager).sizeY,
										this.structures.eval(id, resourceManager).sizeZ));
						blockEntity
								.setTemplateName(
										id.toString().substring(0, id.toString().length() - 4).replaceFirst("structure/", ""));
						blockEntity.setOffset(new BlockPos(1, 1, 1));
						blockEntity.setIgnoreEntities(false);
					}

				}

				chunkRegion.setBlockState(pos.add(0, -10, 0), Blocks.BARRIER.getDefaultState(), Block.FORCE_STATE);
			}

		}

		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public int getWorldHeight() {
		return 448;
	}

	@Override
	public void appendDebugHudText(List<String> text, NoiseConfig noiseConfig, BlockPos pos) {

	}

	@Override
	protected void modifyStructure(ChunkRegion region, BlockPos pos, BlockState state, Optional<NbtCompound> blockEntityNbt,
			int update) {
		region.setBlockState(pos, state, update, 1);
		blockEntityNbt.ifPresent((nbt) -> {
			if (region.getBlockEntity(pos) != null)
				region.getBlockEntity(pos).read(nbt, BuiltinRegistries.createWrapperLookup());
		});
	}

	public static class DebugNbtGroup extends NbtGroup {

		public DebugNbtGroup() {
			super(Identifier.of("debug"), Maps.newHashMap());
		}

		@Override
		public Identifier nbtId(String group, String nbt) {
			return Identifier.of(nbt);
		}

	}

	public static class BidirectionalMap<K, V> {

		private final Map<K, V> forwardMap = new HashMap<>();
		private final Map<V, K> reverseMap = new HashMap<>();

		public void put(K key, V value) {
			forwardMap.put(key, value);
			reverseMap.put(value, key);
		}

		public V get(K key) {
			return forwardMap.get(key);
		}

		public K invertGet(V value) {
			return reverseMap.get(value);
		}

		public boolean isEmpty() {
			return forwardMap.isEmpty() || reverseMap.isEmpty();
		}

	}

}
