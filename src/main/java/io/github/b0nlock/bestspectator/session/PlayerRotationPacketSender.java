package io.github.b0nlock.bestspectator.session;

import org.bukkit.entity.Player;

@FunctionalInterface
public interface PlayerRotationPacketSender {
    void send(Player player, LookSynchronizer.Rotation from, LookSynchronizer.Rotation to);

    default void stop(Player player) {
    }

    default void close() {
    }
}
