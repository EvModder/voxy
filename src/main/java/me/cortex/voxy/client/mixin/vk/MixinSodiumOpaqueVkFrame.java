package me.cortex.voxy.client.mixin.vk;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.FilterMode;
import me.cortex.voxy.client.core.IVoxyRenderSystemHolder;
import me.cortex.voxy.client.core.vk.MinecraftVkHost;
import me.cortex.voxy.client.core.vk.MinecraftVkHostAdapter;
import me.cortex.voxy.common.Logger;
import net.caffeinemc.mods.sodium.client.world.LevelRendererExtension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.RenderPassLayouts;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.Optional;
import java.util.OptionalDouble;

// LoD barriers require splitting the main pass after the clear and any sky draws.
// Vanilla then depth-tests against LoDs; transparency is still rendered afterward.
@Mixin(LevelRenderer.class)
public class MixinSodiumOpaqueVkFrame {
    @Shadow @Final private LevelTargetBundle targets;

    @ModifyArg(method = "lambda$addMainPass$0", index = 3, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;executeSolid(Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender$ImprovedFogTextures;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;Lcom/mojang/renderpearl/api/commands/RenderPass;Z)V"))
    private RenderPass voxy$renderVkFrame(RenderPass pass, @Local LocalRef<RenderPass> renderPass) {
        if (!(MinecraftVkHost.get() instanceof MinecraftVkHostAdapter adapter)) return pass;
        var renderer = IVoxyRenderSystemHolder.getNullable();
        if (renderer == null || renderer.vkCore == null) return pass;
        var matrices = ((LevelRendererExtension) this).sodium$getMatrices();
        var camera = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        if (matrices == null || !camera.initialized) return pass;
        var mainTarget = this.targets.main.get();
        pass.close();
        try {
            renderer.vkCore.renderFrame(mainTarget, adapter, matrices, camera.pos.x, camera.pos.y, camera.pos.z);
        } catch (Throwable t) {
            Logger.error("Voxy VK frame failed", t);
        }
        var resumed = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Main after Voxy",
                RenderPassLayouts.COLOR_DEPTH, mainTarget.getColorTextureView(), Optional.empty(),
                mainTarget.getDepthTextureView(), OptionalDouble.empty());
        RenderSystem.bindDefaultUniforms(resumed);
        resumed.setUniform("WaterMaskSampler", this.targets.waterMask.get().getColorTextureView(),
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
        renderPass.set(resumed);
        return resumed;
    }
}
