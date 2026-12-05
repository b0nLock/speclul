package io.github.b0nlock.bestspectator.session;

import be.seeseemelk.mockbukkit.MockBukkit;
import be.seeseemelk.mockbukkit.ServerMock;
import be.seeseemelk.mockbukkit.entity.PlayerMock;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MovementSynchronizerTest {
    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void copiesTargetMovementWithoutVerticalCorrection() {
        Vector movement = MovementSynchronizer.calculateMovement(
                new Vector(0.2, 0.1, -0.3),
                new Vector(),
                false
        );

        assertEquals(0.2, movement.getX(), 1.0e-9);
        assertEquals(0.1, movement.getY(), 1.0e-9);
        assertEquals(-0.3, movement.getZ(), 1.0e-9);
    }

    @Test
    void preservesServerGravityWhenTargetIsStationaryOnGround() {
        Vector movement = MovementSynchronizer.calculateMovement(
                new Vector(0.2, 0, -0.3),
                new Vector(0, -0.08, 0),
                true
        );

        assertEquals(0.2, movement.getX(), 1.0e-9);
        assertEquals(-0.08, movement.getY(), 1.0e-9);
        assertEquals(-0.3, movement.getZ(), 1.0e-9);
    }

    @Test
    void followsVerticalMovementWhileTargetIsAirborne() {
        Vector movement = MovementSynchronizer.calculateMovement(
                new Vector(0, -0.12, 0),
                new Vector(0, 0.4, 0),
                false
        );

        assertEquals(-0.12, movement.getY(), 1.0e-9);
    }

    @Test
    void requiresSnapForWorldChangeOverFourBlocksAndTeleportDistance() {
        assertTrue(MovementSynchronizer.requiresPositionSnap(true, 0, new Vector()));
        assertFalse(MovementSynchronizer.requiresPositionSnap(false, 16.0, new Vector()));
        assertTrue(MovementSynchronizer.requiresPositionSnap(false, 16.01, new Vector()));
        assertTrue(MovementSynchronizer.requiresPositionSnap(false, 0, new Vector(9, 0, 0)));
        assertFalse(MovementSynchronizer.requiresPositionSnap(false, 1, new Vector(0.1, 0, 0)));
    }

    @Test
    void requiresBlockActionSnapOnlyWhenDistanceExceedsOneAndAHalfBlocks() {
        assertFalse(MovementSynchronizer.requiresBlockActionSnap(false, 2.25));
        assertTrue(MovementSynchronizer.requiresBlockActionSnap(false, 2.2501));
        assertTrue(MovementSynchronizer.requiresBlockActionSnap(true, 0));
    }

    @Test
    void samplesTargetDisplacementBetweenTicks() {
        PlayerMock observer = server.addPlayer("observer");
        PlayerMock target = server.addPlayer("target");
        Location initial = target.getLocation();
        ObserverSession session = new ObserverSession(
                observer,
                target,
                GameMode.SURVIVAL,
                observer.getLocation(),
                false,
                false,
                false,
                false,
                true,
                false,
                false,
                ObserverStateSnapshot.capture(observer)
        );

        Location nextTick = initial.clone().add(0.25, 0.5, -0.75);
        Vector movement = session.sampleTargetMovement(nextTick);
        assertEquals(0.25, movement.getX(), 1.0e-9);
        assertEquals(0.5, movement.getY(), 1.0e-9);
        assertEquals(-0.75, movement.getZ(), 1.0e-9);

        Location followingTick = nextTick.clone().add(0.1, -0.2, 0.3);
        Vector followingMovement = session.sampleTargetMovement(followingTick);
        assertEquals(0.1, followingMovement.getX(), 1.0e-9);
        assertEquals(-0.2, followingMovement.getY(), 1.0e-9);
        assertEquals(0.3, followingMovement.getZ(), 1.0e-9);
    }

    @Test
    void tracksVehicleProxyUntilRidingStateIsCleared() {
        PlayerMock observer = server.addPlayer("observer");
        PlayerMock target = server.addPlayer("target");
        Entity targetVehicle = mock(Entity.class);
        ArmorStand proxy = mock(ArmorStand.class);
        when(targetVehicle.getUniqueId()).thenReturn(target.getUniqueId());

        ObserverSession session = new ObserverSession(
                observer,
                target,
                GameMode.SURVIVAL,
                observer.getLocation(),
                false,
                false,
                false,
                false,
                true,
                false,
                false,
                ObserverStateSnapshot.capture(observer)
        );
        session.setRidingState(targetVehicle, proxy);

        assertTrue(session.isFollowingVehicle(targetVehicle));
        session.clearRidingState();
        assertFalse(session.isFollowingVehicle(targetVehicle));
    }
}
