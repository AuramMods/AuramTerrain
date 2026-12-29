package art.arcane.auramterrain.mixin.terrablender;

import art.arcane.auramterrain.util.IrisRegionOrder;
import net.minecraft.util.random.WeightedEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.List;

@Pseudo
@Mixin(targets = "terrablender.worldgen.noise.InitialLayer", remap = false)
public abstract class IrisRegionWeightsMixin {
    // Reorder only this layer's eligible entries. The selected region is still resolved by name in apply().
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target =
            "Lterrablender/worldgen/noise/InitialLayer$WeightedRandomList;create(Ljava/util/List;)Lterrablender/worldgen/noise/InitialLayer$WeightedRandomList;"), index = 0)
    private List<WeightedEntry.Wrapper<RegionNameAccess>> auram$orderRegions(
            List<WeightedEntry.Wrapper<RegionNameAccess>> entries) {
        return IrisRegionOrder.ordered(entries, entry -> entry.getData().auram$regionName());
    }
}
