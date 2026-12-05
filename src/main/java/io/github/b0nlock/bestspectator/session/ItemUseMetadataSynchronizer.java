package io.github.b0nlock.bestspectator.session;

import org.bukkit.entity.Player;

public interface ItemUseMetadataSynchronizer extends AutoCloseable {
    void start(Player observer, byte flags);

    void update(Player observer, byte flags);

    void restartAfterMenuClose(Player observer, byte flags);

    void stop(Player observer, byte restoredFlags);

    @Override
    void close();
}
