package io.github.b0nlock.bestspectator.session;

public final class LookSynchronizer {
    private static final double SNAP_ANGLE_DEGREES = 90.0;
    private static final double SMOOTH_TIME_TICKS = 0.75;
    private static final double MAX_SPEED_DEGREES_PER_TICK = 45.0;
    private static final double COMPLETION_TOLERANCE_DEGREES = 0.05;
    private static final double ROTATION_PACKET_EPSILON_DEGREES = 0.01;

    private LookSynchronizer() {
    }

    public static final class Tracker {
        private double yawVelocity;
        private double pitchVelocity;

        public Rotation synchronize(float currentYaw, float currentPitch, float targetYaw, float targetPitch) {
            double angularDistance = angularDistance(currentYaw, currentPitch, targetYaw, targetPitch);
            if (angularDistance >= SNAP_ANGLE_DEGREES) {
                reset();
                return new Rotation(wrapDegrees(targetYaw), targetPitch);
            }

            AxisRotation yaw = smoothAxis(
                    currentYaw,
                    currentYaw + wrapDegrees(targetYaw - currentYaw),
                    yawVelocity
            );
            AxisRotation pitch = smoothAxis(currentPitch, targetPitch, pitchVelocity);
            yawVelocity = yaw.velocity();
            pitchVelocity = pitch.velocity();
            return new Rotation(wrapDegrees((float) yaw.position()), (float) pitch.position());
        }

        public void reset() {
            yawVelocity = 0.0;
            pitchVelocity = 0.0;
        }

        private static AxisRotation smoothAxis(double current, double target, double velocity) {
            double difference = current - target;
            double omega = 2.0 / SMOOTH_TIME_TICKS;
            double x = omega;
            double exponential = 1.0 / (1.0 + x + 0.48 * x * x + 0.235 * x * x * x);
            double temporary = (velocity + omega * difference) * 1.0;
            double nextVelocity = (velocity - omega * temporary) * exponential;
            double change = (difference + temporary) * exponential;
            double nextPosition = target + change;
            double movement = nextPosition - current;
            if (Math.abs(movement) > MAX_SPEED_DEGREES_PER_TICK) {
                movement = Math.copySign(MAX_SPEED_DEGREES_PER_TICK, movement);
                nextPosition = current + movement;
            }

            nextVelocity = Math.max(
                    -MAX_SPEED_DEGREES_PER_TICK,
                    Math.min(MAX_SPEED_DEGREES_PER_TICK, nextVelocity)
            );
            if (Math.abs(target - nextPosition) <= COMPLETION_TOLERANCE_DEGREES
                    && Math.abs(nextVelocity) <= COMPLETION_TOLERANCE_DEGREES) {
                return new AxisRotation(target, 0.0);
            }
            return new AxisRotation(nextPosition, nextVelocity);
        }
    }

    private static double angularDistance(float currentYaw, float currentPitch, float targetYaw, float targetPitch) {
        double yawDifference = Math.toRadians(wrapDegrees(targetYaw - currentYaw));
        double currentPitchRadians = Math.toRadians(currentPitch);
        double targetPitchRadians = Math.toRadians(targetPitch);
        double dotProduct = Math.cos(currentPitchRadians) * Math.cos(targetPitchRadians) * Math.cos(yawDifference)
                + Math.sin(currentPitchRadians) * Math.sin(targetPitchRadians);
        return Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, dotProduct))));
    }

    public static boolean hasMeaningfulChange(
            float currentYaw,
            float currentPitch,
            float targetYaw,
            float targetPitch
    ) {
        return angularDistance(currentYaw, currentPitch, targetYaw, targetPitch)
                > ROTATION_PACKET_EPSILON_DEGREES;
    }

    public static boolean requiresSnap(Rotation from, Rotation to) {
        return angularDistance(from.yaw(), from.pitch(), to.yaw(), to.pitch()) >= SNAP_ANGLE_DEGREES;
    }

    public static Rotation interpolate(Rotation from, Rotation to, double progress) {
        double clampedProgress = Math.max(0.0, Math.min(1.0, progress));
        float yawDifference = wrapDegrees(to.yaw() - from.yaw());
        float yaw = wrapDegrees(from.yaw() + (float) (yawDifference * clampedProgress));
        float pitch = from.pitch() + (float) ((to.pitch() - from.pitch()) * clampedProgress);
        return new Rotation(yaw, pitch);
    }

    private static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360.0f;
        if (wrapped >= 180.0f) {
            wrapped -= 360.0f;
        }
        if (wrapped < -180.0f) {
            wrapped += 360.0f;
        }
        return wrapped;
    }

    public record Rotation(float yaw, float pitch) {
    }

    private record AxisRotation(double position, double velocity) {
    }
}
