package art.arcane.auramterrain.mixin.minecraft;

import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RandomState.class)
public interface IrisClimateAccess {
    @Mutable
    @Accessor("sampler")
    void auram$setIrisSampler(Climate.Sampler sampler);
}
