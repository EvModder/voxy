package me.cortex.voxy.client;

/**
 * Set on a loaded chunk once it is queued for ingest, cleared when it changes. A queued ingest reads the chunk's
 * live sections, so ingesting an unchanged chunk again (when Sodium drops and re-adds it, or when it unloads)
 * would only repeat the work. Render thread only.
 */
public interface IIngestTrackedChunk {
    boolean voxy$isIngested();
    void voxy$setIngested(boolean ingested);
}
