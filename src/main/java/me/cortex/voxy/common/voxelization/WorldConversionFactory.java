package me.cortex.voxy.common.voxelization;

import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import me.cortex.voxy.common.world.other.Mapper;
import net.caffeinemc.mods.lithium.common.world.chunk.LithiumHashPalette;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.util.ZeroBitStorage;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;

import java.util.WeakHashMap;

public class WorldConversionFactory {
    private static final boolean LITHIUM_INSTALLED = FabricLoader.getInstance().isModLoaded("lithium");

    private static final class MappingCache {
        private final Reference2IntOpenHashMap<BlockState> blocks = new Reference2IntOpenHashMap<>();
        private final Reference2IntOpenHashMap<Holder<Biome>> biomes = new Reference2IntOpenHashMap<>(64);

        private int biomeId(Mapper mapper, Holder<Biome> biome) {
            int id = this.biomes.getOrDefault(biome, -1);
            if (id == -1) {
                id = mapper.getIdForBiome(biome);
                this.biomes.put(biome, id);
            }
            return id;
        }
    }

    private static final class Cache {
        private final WeakHashMap<Mapper, MappingCache> localMapping = new WeakHashMap<>();
        private int[] paletteCache = new int[1024];
        private int[] getPaletteCache(int size) {
            if (this.paletteCache.length < size) {
                this.paletteCache = new int[size];
            }
            return this.paletteCache;
        }
    }

    private static final ThreadLocal<Cache> THREAD_LOCAL = ThreadLocal.withInitial(Cache::new);

    private static boolean setupLithiumLocalPallet(Palette<BlockState> vp, Reference2IntOpenHashMap<BlockState> blockCache, Mapper mapper, int[] pc)  {
        if (vp instanceof LithiumHashPalette<BlockState>) {
            for (int i = 0; i < vp.getSize(); i++) {
                BlockState state = null;
                int blockId = -1;
                try { state = vp.valueFor(i); } catch (Exception e) {}
                if (state != null) {
                    blockId = blockCache.getOrDefault(state, -1);
                    if (blockId == -1) {
                        blockId = mapper.getIdForBlockState(state);
                        blockCache.put(state, blockId);
                    }
                }
                pc[i] = blockId;
            }
            return true;
        }
        return false;
    }
    private static int setupLocalPalette(Palette<BlockState> vp, Reference2IntOpenHashMap<BlockState> blockCache, Mapper mapper, int[] pc) {
        int c = vp.getSize();
        if (vp instanceof LinearPalette<BlockState>) {
            for (int i = 0; i < vp.getSize(); i++) {
                var state = vp.valueFor(i);
                int blockId = -1;
                if (state != null) {
                    blockId = blockCache.getOrDefault(state, -1);
                    if (blockId == -1) {
                        blockId = mapper.getIdForBlockState(state);
                        blockCache.put(state, blockId);
                    }
                }
                pc[i] = blockId;
            }
        } else if (vp instanceof HashMapPalette<BlockState> pal) {
            //var map = pal.map;
            //TODO: heavily optimize this by reading the map directly

            for (int i = 0; i < vp.getSize(); i++) {
                BlockState state = null;
                int blockId = -1;
                try { state = vp.valueFor(i); } catch (Exception e) {}
                if (state != null) {
                    blockId = blockCache.getOrDefault(state, -1);
                    if (blockId == -1) {
                        blockId = mapper.getIdForBlockState(state);
                        blockCache.put(state, blockId);
                    }
                }
                pc[i] = blockId;
            }

        } else if (vp instanceof SingleValuePalette<BlockState>) {
            int blockId = -1;
            var state = vp.valueFor(0);
            if (state != null) {
                blockId = blockCache.getOrDefault(state, -1);
                if (blockId == -1) {
                    blockId = mapper.getIdForBlockState(state);
                    blockCache.put(state, blockId);
                }
            }
            pc[0] = blockId;
        } else {
            if (!(LITHIUM_INSTALLED && setupLithiumLocalPallet(vp, blockCache, mapper, pc))) {
                throw new IllegalStateException("Unknown palette type: " + vp);
            }
        }
        return c;
    }

    public static VoxelizedSection convert(VoxelizedSection section,
                                           Mapper stateMapper,
                                           PalettedContainer<BlockState> blockContainer,
                                           PalettedContainerRO<Holder<Biome>> biomeContainer,
                                           ILightingSupplier lightSupplier) {
        //Cheat by creating a local pallet then read the data directly
        var cache = THREAD_LOCAL.get();
        var mapping = cache.localMapping.computeIfAbsent(stateMapper, key -> new MappingCache());
        var data = section.section;

        var blockData = blockContainer.data;
        var palette = blockData.palette;
        int[] pc = null;
        int lastIndex = 0;
        if (!(palette instanceof GlobalPalette<BlockState>)) {
            pc = cache.getPaletteCache(palette.getSize());
            lastIndex = Math.max(0, setupLocalPalette(palette, mapping.blocks, stateMapper, pc) - 1);
        }

        int uniformBiome = biomeContainer.bitsPerEntry() == 0
                ? mapping.biomeId(stateMapper, biomeContainer.get(0, 0, 0)) : -1;

        int nonZeroCnt = 0;
        if (blockData.storage instanceof SimpleBitStorage bStor) {
            var bDat = bStor.getRaw();
            int iterPerLong = (64 / bStor.getBits()) - 1;

            int MSK = (1 << bStor.getBits()) - 1;
            int eBits = bStor.getBits();

            long sample = 0;
            int c = 0;
            int dec = 0;
            for (int i = 0; i <= 0xFFF; i++) {
                if (dec-- == 0) {
                    sample = bDat[c++];
                    dec = iterPerLong;
                }
                int index = (int) (sample & MSK);
                int bId = pc == null ? stateMapper.getIdForBlockState(palette.valueFor(index))
                        : pc[Math.min(index, lastIndex)];
                sample >>>= eBits;

                byte light = lightSupplier.supply(i&0xF, (i>>8)&0xF, (i>>4)&0xF);
                nonZeroCnt += (bId != 0)?1:0;
                int biome = uniformBiome >= 0 || bId == 0 ? uniformBiome
                        : mapping.biomeId(stateMapper, biomeContainer.get(i&15, i>>8, (i>>4)&15));
                data[i] = Mapper.composeMappingId(light, bId, biome);
            }
        } else {
            if (!(blockData.storage instanceof ZeroBitStorage) || pc == null) {
                throw new IllegalStateException();
            }
            int bId = pc[0];
            if (bId == 0) {//Its air
                for (int i = 0; i <= 0xFFF; i++) {
                    data[i] = Mapper.airWithLight(lightSupplier.supply(i&0xF, (i>>8)&0xF, (i>>4)&0xF));
                }
            } else {
                nonZeroCnt = 4096;
                for (int i = 0; i <= 0xFFF; i++) {
                    byte light = lightSupplier.supply(i&0xF, (i>>8)&0xF, (i>>4)&0xF);
                    int biome = uniformBiome >= 0 ? uniformBiome
                            : mapping.biomeId(stateMapper, biomeContainer.get(i&15, i>>8, (i>>4)&15));
                    data[i] = Mapper.composeMappingId(light, bId, biome);
                }
            }
        }
        section.lvl0NonAirCount = nonZeroCnt;
        return section;
    }

    // 26.4 supplies block-resolution biomes; older callers may still pass zoom parameters.
    @Deprecated
    public static VoxelizedSection convert(VoxelizedSection section, Mapper stateMapper,
                                           PalettedContainer<BlockState> blockContainer,
                                           PalettedContainerRO<Holder<Biome>> biomeContainer,
                                           ILightingSupplier lightSupplier, boolean shouldZoom, long zoomSeed) {
        return convert(section, stateMapper, blockContainer, biomeContainer, lightSupplier);
    }

    //Support for other mods etc that use this entry point
    @Deprecated(forRemoval = true)
    public static void mipSection(VoxelizedSection section, Mapper mapper) {
        WorldVoxilizedSectionMipper.mipSection(section, mapper);
    }
}
