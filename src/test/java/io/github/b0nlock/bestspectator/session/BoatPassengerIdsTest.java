package io.github.b0nlock.bestspectator.session;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class BoatPassengerIdsTest {
    @Test
    void replacesTheHiddenDriverAndPreservesOtherPassengerOrder() {
        int[] updated = BoatPassengerIds.replaceDriver(new int[]{10, 20}, 10, 90);

        assertArrayEquals(new int[]{90, 20}, updated);
    }

    @Test
    void insertsPlaceholderAsDriverWhenHiddenDriverIsNotInPacket() {
        int[] updated = BoatPassengerIds.replaceDriver(new int[]{20}, 10, 90);

        assertArrayEquals(new int[]{90, 20}, updated);
    }

    @Test
    void doesNotDuplicateAnExistingPlaceholder() {
        int[] updated = BoatPassengerIds.replaceDriver(new int[]{90, 20}, 10, 90);

        assertArrayEquals(new int[]{90, 20}, updated);
    }
}
