package io.github.b0nlock.bestspectator.session;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LookSynchronizerTest {
    @Test
    void snapsWhenTurnIsAtLeastNinetyDegrees() {
        LookSynchronizer.Tracker tracker = new LookSynchronizer.Tracker();
        LookSynchronizer.Rotation rotation = tracker.synchronize(0.0f, 0.0f, 90.0f, 0.0f);

        assertEquals(90.0f, rotation.yaw(), 0.001f);
        assertEquals(0.0f, rotation.pitch(), 0.001f);
    }

    @Test
    void ignoresSubPacketPrecisionRotationChanges() {
        assertFalse(LookSynchronizer.hasMeaningfulChange(179.999f, 0.0f, -179.999f, 0.0f));
        assertTrue(LookSynchronizer.hasMeaningfulChange(0.0f, 0.0f, 1.0f, 0.0f));
    }

    @Test
    void acceleratesThroughSmallContinuousTargetChangesWithoutResettingTurnSpeed() {
        LookSynchronizer.Tracker tracker = new LookSynchronizer.Tracker();
        float currentYaw = 0.0f;

        LookSynchronizer.Rotation first = tracker.synchronize(currentYaw, 0.0f, 3.0f, 0.0f);
        float firstMovement = first.yaw() - currentYaw;
        currentYaw = first.yaw();

        LookSynchronizer.Rotation second = tracker.synchronize(currentYaw, 0.0f, 6.0f, 0.0f);
        float secondMovement = second.yaw() - currentYaw;

        assertTrue(secondMovement > firstMovement);
    }

    @Test
    void smoothlyConvergesToSmallTurnWithoutSnapping() {
        LookSynchronizer.Tracker tracker = new LookSynchronizer.Tracker();
        LookSynchronizer.Rotation first = tracker.synchronize(0.0f, 0.0f, 30.0f, 15.0f);

        assertTrue(first.yaw() > 0.0f);
        assertTrue(first.yaw() < 30.0f);
        assertTrue(first.pitch() > 0.0f);
        assertTrue(first.pitch() < 15.0f);

        LookSynchronizer.Rotation rotation = first;
        for (int tick = 0; tick < 10; tick++) {
            rotation = tracker.synchronize(rotation.yaw(), rotation.pitch(), 30.0f, 15.0f);
        }

        assertEquals(30.0f, rotation.yaw(), 0.1f);
        assertEquals(15.0f, rotation.pitch(), 0.1f);
    }

    @Test
    void continuesAcrossYawWrapBoundaryUsingShortestPath() {
        LookSynchronizer.Tracker tracker = new LookSynchronizer.Tracker();
        LookSynchronizer.Rotation rotation = tracker.synchronize(150.0f, 0.0f, -150.0f, 0.0f);

        assertTrue(rotation.yaw() < -150.0f || rotation.yaw() > 150.0f);
        assertEquals(0.0f, rotation.pitch(), 0.001f);
    }

    @Test
    void interpolatesAlongTheShortestYawPath() {
        LookSynchronizer.Rotation rotation = LookSynchronizer.interpolate(
                new LookSynchronizer.Rotation(179.0f, -10.0f),
                new LookSynchronizer.Rotation(-179.0f, 10.0f),
                0.5
        );

        assertEquals(-180.0f, rotation.yaw(), 0.001f);
        assertEquals(0.0f, rotation.pitch(), 0.001f);
    }

    @Test
    void preservesLargeTurnSnaps() {
        assertTrue(LookSynchronizer.requiresSnap(
                new LookSynchronizer.Rotation(0.0f, 0.0f),
                new LookSynchronizer.Rotation(90.0f, 0.0f)
        ));
        assertFalse(LookSynchronizer.requiresSnap(
                new LookSynchronizer.Rotation(0.0f, 0.0f),
                new LookSynchronizer.Rotation(45.0f, 0.0f)
        ));
    }
}
