package net.limit.cubliminal.world.chunk;

import net.limit.cubliminal.level.Level;
import net.ludocrypt.limlib.api.world.FunctionMap;
import net.ludocrypt.limlib.api.world.LimlibHelper;
import net.ludocrypt.limlib.api.world.NbtGroup;
import net.ludocrypt.limlib.api.world.NbtPlacerUtil;
import net.ludocrypt.limlib.api.world.chunk.AbstractNbtChunkGenerator;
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
    public void appendDebugHudText(List<String> text, NoiseConfig noiseConfig, BlockPos pos) {
    }

    public abstract Level getLevel();

    public static Random blockSeed(ChunkRegion region, BlockPos pos) {
        return Random.create(region.getSeed() + LimlibHelper.blockSeed(pos));
    }
}
