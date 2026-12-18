package me.cortex.voxy.client.core.rendering.hierachical;

import me.cortex.voxy.client.core.rendering.SectionUpdateRouter;
import me.cortex.voxy.client.core.rendering.building.BuiltSection;
import me.cortex.voxy.client.core.rendering.section.geometry.BasicAsyncGeometryManager;
import me.cortex.voxy.common.util.MemoryBuffer;
import me.cortex.voxy.common.world.WorldEngine;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class NodeManagerCapacityTest {
    @Test
    void rejectedTopLevelMeshStaysPendingUntilSpaceIsFreed() {
        var geometry = new BasicAsyncGeometryManager(16, 1024);
        int occupied = geometry.uploadSection(mesh(0));
        var router = new SectionUpdateRouter();
        router.setCallbacks(pos -> {}, pos -> {}, section -> {});
        var nodes = new NodeManager(16, geometry, router);
        long pos = WorldEngine.getWorldSectionId(4, 1, 0, 1);
        nodes.insertTopLevelNode(pos);
        var pending = mesh(pos);
        assertFalse(nodes.processGeometryResult(pending));
        assertTrue(nodes.getTopLevelNodeIds().isEmpty());
        geometry.removeSection(occupied);
        assertTrue(nodes.processGeometryResult(pending));
        assertEquals(1, nodes.getTopLevelNodeIds().size());
        nodes.removeTopLevelNode(pos);
        assertEquals(0, geometry.getSectionCount());
    }

    private static BuiltSection mesh(long pos) {
        return new BuiltSection(pos, (byte) 0, 0, new MemoryBuffer(1024), new int[8], null);
    }

    @Test
    void evictionCanRestoreMissingParentWhileNewMeshesWait() {
        var geometry = new BasicAsyncGeometryManager(16, 4096);
        var router = new SectionUpdateRouter();
        router.setCallbacks(pos -> {}, pos -> {}, section -> {});
        var nodes = new NodeManager(16, geometry, router);
        long root = WorldEngine.getWorldSectionId(4, 1, 0, 1);
        long parent = WorldEngine.getWorldSectionId(3, 2, 0, 2);
        long child = WorldEngine.getWorldSectionId(2, 4, 0, 4);
        nodes.insertTopLevelNode(root);
        for (long pos : new long[]{root, parent, child}) {
            var mesh = new BuiltSection(pos, (byte) 1, 0, new MemoryBuffer(1024), new int[8], null);
            assertEquals(NodeManager.RESERVED_FOR_EVICTION, nodes.processGeometryResult(mesh, true));
            assertTrue(nodes.processGeometryResult(mesh));
            if (pos != child) nodes.processRequest(pos);
        }
        nodes.removeNodeGeometry(parent);
        nodes.removeNodeGeometry(child);
        assertEquals(2, geometry.getSectionCount());
        assertEquals(1024, nodes.processGeometryResult(mesh(parent), true));
        assertEquals(3, geometry.getSectionCount());
        nodes.removeNodeGeometry(child);
        assertEquals(2, geometry.getSectionCount());
        assertEquals(0, nodes.processGeometryResult(BuiltSection.emptyWithChildren(root, (byte) 1), true));
        assertEquals(1, geometry.getSectionCount());
        nodes.removeTopLevelNode(root);
        assertEquals(0, geometry.getSectionCount());
    }

    @Test
    void canceledPendingMeshIsDiscardedWithoutAllocating() {
        var geometry = new BasicAsyncGeometryManager(16, 1024);
        int occupied = geometry.uploadSection(mesh(0));
        var router = new SectionUpdateRouter();
        router.setCallbacks(pos -> {}, pos -> {}, section -> {});
        var nodes = new NodeManager(16, geometry, router);
        long pos = WorldEngine.getWorldSectionId(4, 1, 0, 1);
        nodes.insertTopLevelNode(pos);
        var pending = mesh(pos);
        assertFalse(nodes.processGeometryResult(pending));
        nodes.removeTopLevelNode(pos);
        assertEquals(0, nodes.processGeometryResult(pending, true));
        assertTrue(nodes.getTopLevelNodeIds().isEmpty());
        assertEquals(1, geometry.getSectionCount());
        geometry.removeSection(occupied);
    }

    @Test
    void failedReplacementKeepsTheNodeAndCanBeRetried() {
        var geometry = new BasicAsyncGeometryManager(16, 3072);
        var router = new SectionUpdateRouter();
        router.setCallbacks(pos -> {}, pos -> {}, section -> {});
        var nodes = new NodeManager(16, geometry, router);
        long pos = WorldEngine.getWorldSectionId(4, 1, 0, 1);
        nodes.insertTopLevelNode(pos);
        assertTrue(nodes.processGeometryResult(mesh(pos)));
        int occupied = geometry.uploadSection(mesh(0));
        var replacement = new BuiltSection(pos, (byte) 0, 0, new MemoryBuffer(2048), new int[8], null);
        assertFalse(nodes.processGeometryResult(replacement));
        assertEquals(1, nodes.getTopLevelNodeIds().size());
        assertEquals(2048, geometry.getGeometryUsedBytes());
        geometry.removeSection(occupied);
        assertEquals(NodeManager.RESERVED_FOR_EVICTION, nodes.processGeometryResult(replacement, true));
        assertTrue(nodes.processGeometryResult(replacement));
        assertEquals(2048, geometry.getGeometryUsedBytes());
        nodes.removeTopLevelNode(pos);
        assertEquals(0, geometry.getSectionCount());
    }
}
