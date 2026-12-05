package io.github.b0nlock.bestspectator.session;

import org.bukkit.entity.Player;

public final class NoOpItemUseMetadataSynchronizer implements ItemUseMetadataSynchronizer {
    @Override
    public void start(Player observer, byte flags) {
    }

    @Override
    public void update(Player observer, byte flags) {
    }

    @Override
    public void restartAfterMenuClose(Player observer, byte flags) {
    }

    @Override
    public void stop(Player observer, byte restoredFlags) {
    }

    @Override
    public void close() {
    }
}
