package art.arcane.auramterrain.mixin;

import art.arcane.auramterrain.compat.horizon.DrawnGroundTransform;
import net.minecraftforge.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.io.IOException;
import java.util.List;
import java.util.Set;

public final class TerrainMixinPlugin implements IMixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.equals("art.arcane.auramterrain.mixin.streamsreflowing.IrisPrefetchMixin")) {
            // The tick method and flag are private implementation details of this Streams build.
            return FMLLoader.versionInfo().forgeVersion().startsWith("47.")
                    && FMLLoader.getLoadingModList().getMods().stream().anyMatch(mod ->
                            mod.getModId().equals("streamsreflowing") && mod.getVersion().toString().equals("2.17.5"));
        }
        String optionalTarget = optionalTarget(mixinClassName);
        if (optionalTarget == null) return true;
        try {
            MixinService.getService().getBytecodeProvider().getClassNode(optionalTarget);
            return true;
        } catch (ClassNotFoundException missing) {
            return false;
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot read " + optionalTarget, failure);
        }
    }

    private static String optionalTarget(String mixinClassName) {
        if (mixinClassName.startsWith("art.arcane.auramterrain.mixin.horizon.")) return "fr.clixmods.livinghorizon.render.impostor.GlBake";
        if (mixinClassName.startsWith("art.arcane.auramterrain.mixin.chunky.")) return "org.popcraft.chunky.Chunky";
        if (mixinClassName.startsWith("art.arcane.auramterrain.mixin.astraldimension.")) {
            return "net.mcreator.astraldimension.world.features.StructureFeature";
        }
        if (mixinClassName.startsWith("art.arcane.auramterrain.mixin.iceandfire.")) {
            return "com.github.alexthe666.iceandfire.world.gen.WorldGenMyrmexHive";
        }
        if (mixinClassName.equals("art.arcane.auramterrain.mixin.chunkactivity.ActivityWindowMixin")) {
            return "toni.chunkactivitytracker.data.ChunkActivityMap";
        }
        if (mixinClassName.startsWith("art.arcane.auramterrain.mixin.customnetherportals.")) {
            return "com.leclowndu93150.custom_nether_portals.mixin.PortalForcerMixin";
        }
        return switch (mixinClassName) {
            case "art.arcane.auramterrain.mixin.terrablender.BiomeFillMixin" -> "terrablender.worldgen.noise.Area";
            case "art.arcane.auramterrain.mixin.tectonic.FluidPickerMixin" ->
                    "dev.worldgen.tectonic.mixin.NoiseBasedChunkGeneratorMixin";
            case "art.arcane.auramterrain.mixin.bettercaves.AquiferPositionMixin" ->
                    "com.yungnickyoung.minecraft.bettercaves.mixin.aquiferfix.AquiferMixin";
            case "art.arcane.auramterrain.mixin.psychedelicraft.MashTubFluidReadinessMixin" ->
                    "ivorius.psychedelicraft.mixin.EntityMashTubFluidMixin";
            case "art.arcane.auramterrain.mixin.dimdoors.PlayerCollisionMixin" -> "org.dimdev.dimdoors.mixin.ServerPlayNetworkHandlerMixin";
            case "art.arcane.auramterrain.mixin.distanthorizons.ChunkMapDemandMixin" ->
                    "com.seibel.distanthorizons.core.generation.WorldGenerationQueue";
            case "art.arcane.auramterrain.mixin.voxy.LandingChunkDeliveryMixin" ->
                    "me.cortex.voxy.server.ServerLodService";
            case "art.arcane.auramterrain.mixin.lithostitched.StructureStartTerrainMixin" ->
                    "dev.worldgen.lithostitched.worldgen.structure.AlternateJigsawGenerator";
            default -> null;
        };
    }

    @Override public void onLoad(String mixinPackage) { }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) { }
    @Override public List<String> getMixins() { return null; }
    @Override
    public void preApply(String target, ClassNode node, String name, IMixinInfo info) {
        if (name.equals("art.arcane.auramterrain.mixin.horizon.DrawnGroundMixin")) {
            DrawnGroundTransform.apply(node);
        }
    }
    @Override public void postApply(String target, ClassNode node, String name, IMixinInfo info) { }
}
