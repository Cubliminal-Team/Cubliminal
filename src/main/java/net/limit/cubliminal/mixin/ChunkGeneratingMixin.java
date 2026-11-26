package net.limit.cubliminal.mixin;

import net.limit.cubliminal.world.chunk.BackroomsChunkGenerator;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.collection.BoundedRegionArray;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.*;
import net.minecraft.world.gen.chunk.Blender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.EnumSet;
import java.util.concurrent.CompletableFuture;

@Mixin(ChunkGenerating.class)
public class ChunkGeneratingMixin {
    @Inject(method = "generateFeatures", at = @At("HEAD"), cancellable = true)
    private static void limlib$generateFeatures(ChunkGenerationContext context, ChunkGenerationStep step,
                                                BoundedRegionArray<AbstractChunkHolder> chunks, Chunk chunk,
                                                CallbackInfoReturnable<CompletableFuture<Chunk>> cir) {
        if (context.generator() instanceof BackroomsChunkGenerator generator) {
            Heightmap.populateHeightmaps(
                    chunk, EnumSet.of(Heightmap.Type.MOTION_BLOCKING, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, Heightmap.Type.OCEAN_FLOOR, Heightmap.Type.WORLD_SURFACE)
            );
            ServerWorld world = context.world();
            step = new ChunkGenerationStep(
                    step.targetStatus(),
                    step.directDependencies(),
                    step.accumulatedDependencies(),
                    generator.getPlacementRadius(),
                    step.task()
            );
            ChunkRegion region = new ChunkRegion(world, chunks, step, chunk);
            generator.generateFeatures(region, chunk, world.getStructureAccessor().forRegion(region));
            Blender.tickLeavesAndFluids(region, chunk);
            cir.setReturnValue(CompletableFuture.completedFuture(chunk));
        }
    }
}
