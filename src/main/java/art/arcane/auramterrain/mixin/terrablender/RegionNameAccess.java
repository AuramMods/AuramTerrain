package art.arcane.auramterrain.mixin.terrablender;

import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "terrablender.api.Region", remap = false)
public interface RegionNameAccess {
    @Invoker("getName")
    ResourceLocation auram$regionName();
}
