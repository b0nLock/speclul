package io.github.b0nlock.bestspectator.session;

import org.bukkit.util.Vector;

public final class MovementSynchronizer {
    private static final double MAX_POSITION_DISTANCE_SQUARED = 16.0;
    private static final double MAX_TARGET_MOVEMENT_SQUARED = 64.0;
    private static final double STATIONARY_VERTICAL_MOVEMENT_SQUARED = 1.0e-6;
    private static final double BLOCK_ACTION_POSITION_DISTANCE_SQUARED = 2.25;

    private MovementSynchronizer() {
    }

    public static Vector calculateMovement(Vector targetMovement, Vector observerVelocity, boolean targetOnGround) {
        Vector movement = targetMovement.clone();
        if (targetOnGround && movement.getY() * movement.getY() < STATIONARY_VERTICAL_MOVEMENT_SQUARED) {
            movement.setY(observerVelocity.getY());
        }
        return movement;
    }

    public static boolean requiresPositionSnap(
            boolean worldChanged,
            double positionDistanceSquared,
            Vector targetMovement
    ) {
        return worldChanged
                || positionDistanceSquared > MAX_POSITION_DISTANCE_SQUARED
                || targetMovement.lengthSquared() > MAX_TARGET_MOVEMENT_SQUARED;
    }

    public static boolean requiresBlockActionSnap(boolean worldChanged, double positionDistanceSquared) {
        return worldChanged || positionDistanceSquared > BLOCK_ACTION_POSITION_DISTANCE_SQUARED;
    }
}
