package me.cortex.voxy.client.mixin.minecraft;

import me.cortex.voxy.client.IIngestTrackedChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LevelChunk.class)
public class MixinLevelChunk implements IIngestTrackedChunk {
    @Unique private boolean voxy$ingested;

    @Override
    public boolean voxy$isIngested() {
        return this.voxy$ingested;
    }

    @Override
    public void voxy$setIngested(boolean ingested) {
        this.voxy$ingested = ingested;
    }
}
