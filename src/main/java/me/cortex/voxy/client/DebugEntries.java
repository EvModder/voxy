package me.cortex.voxy.client;

import me.cortex.voxy.client.core.IVoxyRenderSystemHolder;
import me.cortex.voxy.client.core.util.GPUTiming;
import me.cortex.voxy.client.core.vk.MinecraftVkHost;
import me.cortex.voxy.commonImpl.VoxyCommon;
import net.minecraft.ChatFormatting;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

import java.util.Map;

public class DebugEntries {
    private static ResourceKey<DebugScreenEntry> key(String path) {
        return ResourceKey.create(ClientRegistries.DEBUG_SCREEN_ENTRY, Identifier.fromNamespaceAndPath("voxy", path));
    }

    public static final ResourceKey<DebugScreenEntry> GPU_DEBUG = key("gpu_debug");
    public static void init() {
        Registry.register(BuiltInClientRegistries.DEBUG_SCREEN_ENTRY, key("version"), new DebugScreenEntry() {
            @Override
            public void display(DebugScreenDisplayer lines, @Nullable Level level, @Nullable LevelChunk levelChunk, @Nullable LevelChunk levelChunk2) {
                if (!VoxyCommon.isAvailable()) {
                    lines.addPriorityLine(ChatFormatting.RED + "voxy-"+VoxyCommon.MOD_VERSION);//Voxy installed, not avalible
                    return;
                }
                var instance = VoxyCommon.getInstance();
                if (instance == null) {
                    lines.addPriorityLine(ChatFormatting.YELLOW + "voxy-" + VoxyCommon.MOD_VERSION);//Voxy avalible, no instance active
                    return;
                }
                //Voxy instance active
                lines.addPriorityLine((IVoxyRenderSystemHolder.getNullable()==null?ChatFormatting.DARK_GREEN:ChatFormatting.GREEN)+"voxy-"+VoxyCommon.MOD_VERSION);
            }

            @Override
            public boolean isAllowed(boolean reducedDebugInfo) {
                return true;
            }
        });

        Registry.register(BuiltInClientRegistries.DEBUG_SCREEN_ENTRY, key("debug"), new VoxyDebugScreenEntry());

        Registry.register(BuiltInClientRegistries.DEBUG_SCREEN_ENTRY, GPU_DEBUG, new DebugScreenEntry() {
            @Override
            public void display(DebugScreenDisplayer debugScreenDisplayer, @Nullable Level level, @Nullable LevelChunk levelChunk, @Nullable LevelChunk levelChunk2) {
            }

            @Override
            public boolean isAllowed(boolean reducedDebugInfo) {
                return true;
            }
        });
    }

    private static boolean previousGpuDebugEnabled = false;
    public static void onRebuild(Map<ResourceKey<DebugScreenEntry>, DebugScreenEntryStatus> allStatuses) {
        var entry = allStatuses.getOrDefault(GPU_DEBUG, DebugScreenEntryStatus.NEVER);
        boolean enabled = entry != DebugScreenEntryStatus.NEVER;
        if (enabled != previousGpuDebugEnabled) {
            previousGpuDebugEnabled = enabled;

            boolean vulkan = MinecraftVkHost.isMinecraftOnVulkan();
            GPUTiming.INSTANCE.setEnabled(enabled && !vulkan);
            RenderStatistics.enabled = enabled && !vulkan;
            if (!vulkan) {
                var holder = IVoxyRenderSystemHolder.getNullableHolder();
                if (holder != null && holder.voxy$getRenderSystem() != null) {
                    holder.voxy$shutdownRenderer();
                    holder.voxy$createRenderer();
                }
            }
        }
    }

    public static boolean isGpuDebugEnabled() {
        return previousGpuDebugEnabled;
    }
}
