package art.arcane.auramterrain.mixin.blueprint;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.datafixers.util.Pair;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.ArrayList;
import java.util.Comparator;

@Pseudo
@Mixin(targets = "com.teamabnormals.blueprint.common.world.modification.ModdedBiomeSlicesManager", remap = false)
public abstract class IrisBiomeSliceOrderMixin {
    @ModifyArg(method = "onServerAboutToStart", at = @At(value = "INVOKE", target =
            "Lcom/teamabnormals/blueprint/common/world/modification/ModdedBiomeSource;<init>("
                    + "Lnet/minecraft/core/Registry;Lnet/minecraft/world/level/biome/BiomeSource;Ljava/util/ArrayList;IJJ)V"),
            index = 2, require = 1, allow = 1)
    private static ArrayList<Pair<ResourceLocation, ?>> auram$orderIrisSlices(
            ArrayList<Pair<ResourceLocation, ?>> slices, @Local ChunkGenerator generator) {
        var type = generator.getTypeNameForDataFixer().orElse(null);
        if (type == null || !type.location().toString().equals("irisworldgen:iris")) return slices;

        // Blueprint assigns weighted intervals in registry iteration order, which varies across JVMs.
        var ordered = new ArrayList<>(slices);
        ordered.sort(Comparator.comparing(slice -> slice.getFirst().toString()));
        return ordered;
    }
}
