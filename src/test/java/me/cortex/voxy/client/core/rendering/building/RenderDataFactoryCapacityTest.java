package me.cortex.voxy.client.core.rendering.building;

import org.junit.jupiter.api.Test;
import org.lwjgl.system.MemoryUtil;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class RenderDataFactoryCapacityTest {
    @Test
    void pooledQuadCountsRemainRepresentableAfterOverflow() throws Exception {
        var factory = new RenderDataFactory(null, null, false);
        try {
            var mesherField = RenderDataFactory.class.getDeclaredField("blockMesher");
            mesherField.setAccessible(true);
            var mesher = mesherField.get(factory);
            var emit = mesher.getClass().getDeclaredMethod("emitQuad", int.class, int.class, int.class, int.class, long.class);
            emit.setAccessible(true);
            var orderGlass = RenderDataFactory.class.getDeclaredField("orderGlass");
            orderGlass.setAccessible(true);
            orderGlass.setBoolean(factory, true);
            //Odd model IDs mark internal faces.
            for (int i = 0; i < 65537; i++) emit.invoke(mesher, 0, 0, 1, 1, ((long)i << 26) | ((i & 1) << 9));
            for (int i = 0; i < 65537; i++) emit.invoke(mesher, 0, 0, 1, 1, 2L);

            var countersField = RenderDataFactory.class.getDeclaredField("quadCounters");
            countersField.setAccessible(true);
            int[] counters = (int[]) countersField.get(factory);
            assertEquals(65535, counters[0]);
            assertEquals(65535, counters[1]);
            var countField = RenderDataFactory.class.getDeclaredField("quadCount");
            countField.setAccessible(true);
            assertEquals(131070, countField.getInt(factory));
            for (int i = 2; i < 8; i++) assertEquals(0, counters[i]);

            int[] offsets = new int[8];
            var packed = factory.copyQuads(offsets);
            try {
                assertEquals(0, offsets[0]);
                assertEquals(65535, offsets[1]);
                for (int i = 0; i < offsets[1]; i++) {
                    int expected = i < 32767 ? 2*i + 1 : 2*(i - 32767);
                    assertEquals(expected, MemoryUtil.memGetLong(packed.address + i*8L) >>> 26);
                }
            } finally {
                packed.free();
            }
        } finally {
            factory.free();
        }
    }
}
