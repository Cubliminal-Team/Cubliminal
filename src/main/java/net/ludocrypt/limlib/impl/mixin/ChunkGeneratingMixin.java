// Credit: Ludocrypt, author of Limlib
// Check out: https://github.com/LudoCrypt/Liminal-Library

package net.ludocrypt.limlib.impl.mixin;

import net.ludocrypt.limlib.api.world.chunk.LiminalChunkGenerator;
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

	@Inject(method = "populateNoise", at = @At("HEAD"), cancellable = true)
	private static void limlib$populateNoise(ChunkGenerationContext context, ChunkGenerationStep step,
											 BoundedRegionArray<AbstractChunkHolder> chunks, Chunk chunk,
											 CallbackInfoReturnable<CompletableFuture<Chunk>> cir) {
		if (context.generator() instanceof LiminalChunkGenerator limChunkGen) {
			step = new ChunkGenerationStep(
					step.targetStatus(),
					step.directDependencies(),
					step.accumulatedDependencies(),
					limChunkGen.getPlacementRadius(),
					step.task()
			);
			ChunkRegion chunkRegion = new ChunkRegion(context.world(), chunks, step, chunk);
			cir.setReturnValue(limChunkGen
							.populateNoise(chunkRegion, context, chunks, chunk)
							.thenApply(populated -> {
								if (populated instanceof ProtoChunk protoChunk) {
									BelowZeroRetrogen belowZeroRetrogen = protoChunk.getBelowZeroRetrogen();
									if (belowZeroRetrogen != null) {
										BelowZeroRetrogen.replaceOldBedrock(protoChunk);
										if (belowZeroRetrogen.hasMissingBedrock()) {
											belowZeroRetrogen.fillColumnsWithAirIfMissingBedrock(protoChunk);
										}
									}
								}

								return populated;
							}));
		}
	}

	@Inject(method = "generateFeatures", at = @At("HEAD"), cancellable = true)
	private static void limlib$generateFeatures(ChunkGenerationContext context, ChunkGenerationStep step,
												BoundedRegionArray<AbstractChunkHolder> chunks, Chunk chunk,
												CallbackInfoReturnable<CompletableFuture<Chunk>> cir) {
		if (context.generator() instanceof LiminalChunkGenerator limChunkGen) {
			ServerWorld serverWorld = context.world();
			Heightmap.populateHeightmaps(
					chunk, EnumSet.of(Heightmap.Type.MOTION_BLOCKING, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, Heightmap.Type.OCEAN_FLOOR, Heightmap.Type.WORLD_SURFACE)
			);
			step = new ChunkGenerationStep(
					step.targetStatus(),
					step.directDependencies(),
					step.accumulatedDependencies(),
					limChunkGen.getPlacementRadius(),
					step.task()
			);
			ChunkRegion chunkRegion = new ChunkRegion(serverWorld, chunks, step, chunk);
			limChunkGen.generateFeatures(chunkRegion, chunk, serverWorld.getStructureAccessor().forRegion(chunkRegion));
			Blender.tickLeavesAndFluids(chunkRegion, chunk);
			cir.setReturnValue(CompletableFuture.completedFuture(chunk));
		}
	}

}
