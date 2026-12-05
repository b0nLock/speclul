package io.github.b0nlock.bestspectator.session;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerRotation;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public final class PacketEventsPlayerRotationSender implements PlayerRotationPacketSender {
    private static final long ROTATION_SEGMENT_NANOS = TimeUnit.MILLISECONDS.toNanos(50);
    private static final long PACKET_INTERVAL_MILLIS = 16;

    private final JavaPlugin plugin;
    private final Map<UUID, RotationStream> streams = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler;

    public PacketEventsPlayerRotationSender(JavaPlugin plugin) {
        this.plugin = plugin;
        scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "BestSpectator-RotationPackets");
            thread.setDaemon(true);
            return thread;
        });
        scheduler.scheduleAtFixedRate(
                this::sendInterpolatedRotations,
                0L,
                PACKET_INTERVAL_MILLIS,
                TimeUnit.MILLISECONDS
        );
    }

    @Override
    public void send(Player player, LookSynchronizer.Rotation from, LookSynchronizer.Rotation to) {
        UUID playerId = player.getUniqueId();
        User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
        if (user == null) {
            throw new IllegalStateException("PacketEvents has no active connection for " + playerId + ".");
        }

        RotationStream stream = streams.get(playerId);
        if (stream == null || stream.user() != user) {
            stream = new RotationStream(user, from);
            streams.put(playerId, stream);
        }
        stream.update(from, to, System.nanoTime());
    }

    @Override
    public void stop(Player player) {
        RotationStream stream = streams.remove(player.getUniqueId());
        if (stream != null) {
            stream.stop();
        }
    }

    @Override
    public void close() {
        scheduler.shutdownNow();
        streams.values().forEach(RotationStream::stop);
        streams.clear();
    }

    private void sendInterpolatedRotations() {
        long now = System.nanoTime();
        for (Map.Entry<UUID, RotationStream> entry : streams.entrySet()) {
            RotationStream stream = entry.getValue();
            try {
                stream.sendAt(now);
            } catch (RuntimeException exception) {
                if (streams.remove(entry.getKey(), stream)) {
                    plugin.getLogger().log(
                            Level.SEVERE,
                            "Could not send interpolated camera rotation to " + entry.getKey() + ".",
                            exception
                    );
                }
                stream.stop();
            }
        }
    }

    private static final class RotationStream {
        private final User user;
        private LookSynchronizer.Rotation lastSent;
        private RotationSegment segment;

        private RotationStream(User user, LookSynchronizer.Rotation initialRotation) {
            this.user = user;
            this.lastSent = initialRotation;
        }

        private User user() {
            return user;
        }

        private synchronized void update(
                LookSynchronizer.Rotation from,
                LookSynchronizer.Rotation to,
                long now
        ) {
            LookSynchronizer.Rotation start = lastSent == null ? from : lastSent;
            boolean snap = LookSynchronizer.requiresSnap(from, to);
            segment = new RotationSegment(
                    start,
                    to,
                    now,
                    snap ? 0L : ROTATION_SEGMENT_NANOS
            );
        }

        private synchronized void sendAt(long now) {
            if (segment == null) {
                return;
            }

            double progress = segment.durationNanos() == 0L
                    ? 1.0
                    : Math.min(1.0, (double) (now - segment.startedAtNanos()) / segment.durationNanos());
            LookSynchronizer.Rotation rotation = LookSynchronizer.interpolate(
                    segment.from(),
                    segment.to(),
                    progress
            );
            if (lastSent == null || LookSynchronizer.hasMeaningfulChange(
                    lastSent.yaw(),
                    lastSent.pitch(),
                    rotation.yaw(),
                    rotation.pitch()
            )) {
                user.sendPacket(new WrapperPlayServerPlayerRotation(rotation.yaw(), rotation.pitch()));
                lastSent = rotation;
            }
            if (progress >= 1.0) {
                segment = null;
            }
        }

        private synchronized void stop() {
            segment = null;
        }
    }

    private record RotationSegment(
            LookSynchronizer.Rotation from,
            LookSynchronizer.Rotation to,
            long startedAtNanos,
            long durationNanos
    ) {
    }
}
