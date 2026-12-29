package art.arcane.auramterrain.mixin.nyctophobia;

import art.arcane.auramterrain.util.IrisRegionOrder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.Set;

@Pseudo
@Mixin(targets = "net.finallion.nyctophobia.init.NBiomeProvider", remap = false)
public abstract class IrisBiomeKeyMixin {
    // Nyctophobia 1.6 matches only the path. Twilight Forest shares both names,
    // but TerraBlender applies these replacements to the vanilla Overworld table.
    @Inject(method = "parseBiomeKeys(Ljava/lang/String;Ljava/util/Set;)Lnet/minecraft/resources/ResourceKey;",
            at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private void auram$resolveVanillaBiome(String path, Set<Map.Entry<ResourceKey<Biome>, Biome>> entries,
            CallbackInfoReturnable<ResourceKey<Biome>> result) {
        if (!IrisRegionOrder.isInitializingIris()) return;
        ResourceKey<Biome> target;
        if ("swamp".equals(path)) target = Biomes.SWAMP;
        else if ("dark_forest".equals(path)) target = Biomes.DARK_FOREST;
        else return;

        for (var entry : entries) {
            if (target.equals(entry.getKey())) {
                result.setReturnValue(target);
                return;
            }
        }
    }
}
