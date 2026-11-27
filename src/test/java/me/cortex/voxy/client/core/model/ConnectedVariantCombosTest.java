package me.cortex.voxy.client.core.model;

import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class ConnectedVariantCombosTest {
    //Sides (bit = face) that lie in each axis's face plane: Y faces in x,z; Z faces in x,y; X faces in y,z
    private static final int[] IN_PLANE = {0b111100, 0b110011, 0b001111};

    @Test
    void everyFaceOfEverySideSetIsBakedAmongTheSidesInItsPlaneAlone() {
        IntStream.range(0, 64).forEach(sameNeighbours -> IntStream.range(0, 3).forEach(axis -> {
            int combo = ModelFactory.inPlane(axis, sameNeighbours);
            assertTrue(combo >= 0 && combo < 16);
            assertEquals(sameNeighbours&IN_PLANE[axis], ModelFactory.sidesInPlane(axis, combo), "sides " + sameNeighbours + ", axis " + axis);
        }));
    }

    @Test
    void comboZeroIsTheBlockAlone() {
        IntStream.range(0, 3).forEach(axis -> assertEquals(0, ModelFactory.sidesInPlane(axis, 0)));
    }
}
