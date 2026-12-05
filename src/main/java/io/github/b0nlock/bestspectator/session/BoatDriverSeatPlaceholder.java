package io.github.b0nlock.bestspectator.session;

import org.bukkit.entity.Boat;
import org.bukkit.entity.Player;

public interface BoatDriverSeatPlaceholder {
    void synchronize(Player observer, Player target, Boat boat);

    void stop(Player observer);

    void close();
}
