package art.arcane.auramterrain.mixin.streamsreflowing;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "dev.streamsreflowing.worldgen.LicensedCodeNotForAnalysis_004", remap = false)
public abstract class IrisPrefetchMixin {
    // In Streams 2.17.5 this read of streamsreflowing.noprefetch gates Overworld lookahead
    // after regular tick work. Those speculative jobs can outlive Iris on disconnect.
    @ModifyExpressionValue(
            method = "proprietary1(Lnet/minecraft/server/MinecraftServer;)V",
            at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
                    target = "Ldev/streamsreflowing/worldgen/LicensedCodeNotForAnalysis_004;sourceGivenToAuthorizedOnly5:Z"),
            require = 1, allow = 1, remap = false)
    private static boolean auram$skipIrisPrefetch(boolean disabled, MinecraftServer server) {
        if (disabled) return true;
        ServerLevel overworld = server.overworld();
        if (overworld == null) return false;
        var type = overworld.getChunkSource().getGenerator().getTypeNameForDataFixer().orElse(null);
        return type != null && type.location().toString().equals("irisworldgen:iris");
    }
}
