package io.github.b0nlock.bestspectator.session;

import org.bukkit.entity.Boat;
import org.bukkit.entity.Player;

public final class NoOpBoatDriverSeatPlaceholder implements BoatDriverSeatPlaceholder {
    @Override
    public void synchronize(Player observer, Player target, Boat boat) {
    }

    @Override
    public void stop(Player observer) {
    }

    @Override
    public void close() {
    }
}
