package art.arcane.auramterrain.mixin.chunky;

import art.arcane.auramterrain.compat.chunky.ChunkyPause;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(IntegratedServer.class)
abstract class IntegratedServerPauseMixin implements ChunkyPause {
    @Unique private volatile boolean auram$pausedForChunky;

    @Override
    public boolean auram$isPausedForChunky() {
        return auram$pausedForChunky;
    }

    @Inject(method = "tickPaused", at = @At("HEAD"))
    private void auram$pauseGeneration(CallbackInfo ci) {
        auram$pausedForChunky = true;
    }

    // tickServer also runs during pause. Only the branch calling super ticks the world.
    @Inject(method = "tickServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;tickServer(Ljava/util/function/BooleanSupplier;)V"))
    private void auram$resumeGeneration(CallbackInfo ci) {
        auram$pausedForChunky = false;
    }
}
