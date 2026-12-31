package art.arcane.auramterrain.mixin.chunky;

import art.arcane.auramterrain.compat.chunky.ChunkyPause;
import java.util.concurrent.Semaphore;
import net.minecraft.server.MinecraftServer;
import org.popcraft.chunky.GenerationTask;
import org.popcraft.chunky.platform.ForgeWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GenerationTask.class, remap = false)
abstract class GenerationPauseMixin {
    @Unique private volatile boolean auram$stopRequested;

    @Inject(method = "stop(Z)V", at = @At("RETURN"))
    private void auram$publishStop(boolean cancelled, CallbackInfo ci) {
        // Publish both of Chunky's plain stopped and cancelled fields to the waiting producer.
        auram$stopRequested = true;
    }

    @Redirect(method = "run()V", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/Semaphore;acquire()V"))
    private void auram$awaitGeneration(Semaphore permits) throws InterruptedException {
        GenerationTask task = (GenerationTask) (Object) this;
        if (task.getSelection().world() instanceof ForgeWorld world) {
            MinecraftServer server = world.getWorld().getServer();
            if (server instanceof ChunkyPause pause) {
                ChunkyPause.acquire(permits, pause, () -> auram$stopRequested || !server.isRunning());
                return;
            }
        }
        permits.acquire();
    }
}
