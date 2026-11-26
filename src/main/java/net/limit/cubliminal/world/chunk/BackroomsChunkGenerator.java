package net.limit.cubliminal.world.chunk;

import net.limit.cubliminal.level.Level;
import net.ludocrypt.limlib.api.world.FunctionMap;
import net.ludocrypt.limlib.api.world.LimlibHelper;
import net.ludocrypt.limlib.api.world.NbtGroup;
import net.ludocrypt.limlib.api.world.NbtPlacerUtil;
import net.ludocrypt.limlib.api.world.chunk.AbstractNbtChunkGenerator;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.loot.LootTable;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.collection.BoundedRegionArray;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.GenerationSettings;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.chunk.AbstractChunkHolder;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkGenerationContext;
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

public abstract class BackroomsChunkGenerator extends AbstractNbtChunkGenerator {

    public BackroomsChunkGenerator(BiomeSource source, NbtGroup group) {
        super(source, group);
    }

    public BackroomsChunkGenerator(BiomeSource source,
                                   Function<RegistryEntry<Biome>, GenerationSettings> settings,
                                   NbtGroup group) {
        super(source, settings, group);
    }

    public BackroomsChunkGenerator(BiomeSource source, NbtGroup group,
                                   FunctionMap<Identifier, NbtPlacerUtil, ResourceManager> structures) {
        super(source, group, structures);
    }

    public BackroomsChunkGenerator(BiomeSource source, Function<RegistryEntry<Biome>, GenerationSettings> settings,
                                     NbtGroup group, FunctionMap<Identifier, NbtPlacerUtil, ResourceManager> structures) {
        super(source, settings, group, structures);
    }

    @Override
    public CompletableFuture<Chunk> populateNoise(ChunkRegion region, ChunkGenerationContext context,
                                                  BoundedRegionArray<AbstractChunkHolder> chunks, Chunk chunk) {
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    protected void modifyStructure(ChunkRegion region, BlockPos pos, BlockState state, Optional<NbtCompound> blockEntityNbt, int update) {
        if (state.isAir()) return;

        if (state.hasBlockEntity() && blockEntityNbt.isPresent()) {
            region.setBlockState(pos, state, update, Block.NOTIFY_LISTENERS);
            BlockEntity blockEntity = region.getBlockEntity(pos);
            if (blockEntity != null && state.isOf(blockEntity.getCachedState().getBlock())) {
                this.readBlockEntityNbt(blockEntity, blockEntityNbt.get(), region.getRegistryManager());
                if (blockEntity instanceof LootableContainerBlockEntity lootTable) {
                    lootTable.setLootTable(this.getContainerLootTable(lootTable), region.getSeed() + LimlibHelper.blockSeed(pos));
                }
            }

        } else {
            Chunk chunk = region.getChunk(pos);
            chunk.setBlockState(pos, state.isOf(Blocks.BARRIER) ? Blocks.AIR.getDefaultState() : state, false);
        }
    }

    @Override
    protected RegistryKey<LootTable> getContainerLootTable(LootableContainerBlockEntity container) {
        return container.getLootTable();
    }

    @Override
    protected void readBlockEntityNbt(BlockEntity blockEntity, NbtCompound blockEntityNbt, RegistryWrapper.WrapperLookup lookup) {
        blockEntity.read(blockEntityNbt, lookup);
    }

    @Override
    public void appendDebugHudText(List<String> text, NoiseConfig noiseConfig, BlockPos pos) {
    }

    public abstract Level getLevel();

    public static Random blockSeed(ChunkRegion region, BlockPos pos) {
        return Random.create(region.getSeed() + LimlibHelper.blockSeed(pos));
    }
}
