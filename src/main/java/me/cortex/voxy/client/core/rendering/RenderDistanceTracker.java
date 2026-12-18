package me.cortex.voxy.client.core.rendering;

import me.cortex.voxy.client.core.util.RingTracker;
import me.cortex.voxy.common.Logger;
import me.cortex.voxy.common.world.WorldEngine;

import java.util.function.LongConsumer;

public class RenderDistanceTracker {
    private static final int CHECK_DISTANCE_BLOCKS = 128;
    private static final long RECOVERY_NANOS = 10_000_000_000L;
    private final LongConsumer addTopLevelNode;
    private final LongConsumer removeTopLevelNode;
    private final int processRate;
    private final int minSec;
    private final int maxSec;
    private final RingTracker tracker;
    private int renderDistance;
    private int requestedDistance = 2;
    private int pendingAtStart = -1;
    private long pressureSince;
    private long recoveryDelay = RECOVERY_NANOS;
    private boolean resizing;
    private int radiusBeforeGrowth;
    private double posX;
    private double posZ;
    public RenderDistanceTracker(int rate, int minSec, int maxSec, LongConsumer addTopLevelNode, LongConsumer removeTopLevelNode) {
        this.addTopLevelNode = addTopLevelNode;
        this.removeTopLevelNode = removeTopLevelNode;
        this.renderDistance = 2;
        this.tracker = new RingTracker(this.renderDistance, 0, 0, true);
        this.processRate = rate;
        this.minSec = minSec;
        this.maxSec = maxSec;
    }

    public void setRenderDistance(int renderDistance) {
        this.requestedDistance = renderDistance;
        this.recoveryDelay = RECOVERY_NANOS;
        this.radiusBeforeGrowth = 0;
        this.resizing = false;
        this.resize(renderDistance);
    }

    //The cleaner can't evict top-level meshes.
    public void updateGeometryPressure(int pending, boolean hasHeadroom, long now) {
        if (this.resizing && this.tracker.hasPendingOperations()) return;
        this.resizing = false;
        if (pending > 0) {
            if (this.renderDistance <= 2) return;
            if (this.pendingAtStart <= 0 || pending < this.pendingAtStart) {
                this.pressureSince = now;
                this.pendingAtStart = pending;
            }
            if (now - this.pressureSince < 2_000_000_000L) return;
            if (this.radiusBeforeGrowth != 0) {
                this.recoveryDelay = Math.min(8 * RECOVERY_NANOS, 2 * this.recoveryDelay);
                this.resize(this.radiusBeforeGrowth);
                this.radiusBeforeGrowth = 0;
            } else {
                this.resize(Math.max(2, this.renderDistance * 3 / 4));
            }
            Logger.warn("Geometry uploads stalled; temporarily limiting LoD radius to", this.renderDistance, "top-level sections");
        } else if (hasHeadroom && (this.radiusBeforeGrowth != 0 || this.renderDistance < this.requestedDistance)) {
            if (this.pendingAtStart != 0) this.pressureSince = now;
            this.pendingAtStart = 0;
            if (now - this.pressureSince < RECOVERY_NANOS) return;
            if (this.radiusBeforeGrowth != 0) this.recoveryDelay = RECOVERY_NANOS;
            this.radiusBeforeGrowth = 0;
            if (this.renderDistance == this.requestedDistance || now - this.pressureSince < this.recoveryDelay) return;
            this.radiusBeforeGrowth = this.renderDistance;
            this.resize(Math.min(this.requestedDistance, this.renderDistance + Math.max(1, this.renderDistance / 8)));
        } else {
            this.pendingAtStart = -1;
            return;
        }
        this.resizing = true;
    }

    private void resize(int renderDistance) {
        this.pendingAtStart = -1;
        this.renderDistance = renderDistance;
        this.tracker.resize(renderDistance);
    }

    public boolean setCenterAndProcess(double x, double z) {
        double dx = this.posX-x;
        double dz = this.posZ-z;
        if (CHECK_DISTANCE_BLOCKS*CHECK_DISTANCE_BLOCKS<dx*dx+dz*dz) {
            this.posX = x;
            this.posZ = z;
            this.tracker.moveCenter(((int)x)>>9, ((int)z)>>9);
        }

        //TODO: make process rate in terms of updatesPerSecond not updates per frame
        return this.tracker.process(this.processRate, this::add, this::rem)!=0;
    }

    private void add(int x, int z) {
        for (int y = this.minSec; y <= this.maxSec; y++) {
            this.addTopLevelNode.accept(WorldEngine.getWorldSectionId(4, x, y, z));
        }
    }

    private void rem(int x, int z) {
        for (int y = this.minSec; y <= this.maxSec; y++) {
            this.removeTopLevelNode.accept(WorldEngine.getWorldSectionId(4, x, y, z));
        }
    }
}
