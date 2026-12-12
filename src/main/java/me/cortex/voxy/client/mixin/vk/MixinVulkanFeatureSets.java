package me.cortex.voxy.client.mixin.vk;

import com.mojang.renderpearl.backend.vulkan.VulkanFeatureSets;
import com.mojang.renderpearl.backend.vulkan.init.FeatureSet;
import com.mojang.renderpearl.backend.vulkan.init.VulkanFeature;
import com.mojang.renderpearl.backend.vulkan.init.VulkanPNextStruct;
import me.cortex.voxy.common.Logger;
import org.lwjgl.vulkan.VkPhysicalDeviceDynamicRenderingFeatures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

// Required by Voxy, optional for Minecraft since 26.4.
@Mixin(VulkanFeatureSets.class)
public class MixinVulkanFeatureSets {
    @Inject(method = "optionalFeatureSets", at = @At("RETURN"))
    private static void voxy$addFeatureSet(CallbackInfoReturnable<Set<FeatureSet>> cir) {
        try {
            cir.getReturnValue().add(new FeatureSet("Voxy",
                    Set.of("VK_KHR_dynamic_rendering", "VK_KHR_push_descriptor"),
                    Set.of(new VulkanFeature(new VulkanPNextStruct(VkPhysicalDeviceDynamicRenderingFeatures.class), "dynamicRendering"))));
        } catch (Throwable t) {
            Logger.warn("Voxy: could not ask for its Vulkan extensions, Voxy will be inactive: " + t);
        }
    }
}
