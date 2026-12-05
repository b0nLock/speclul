package io.github.b0nlock.bestspectator.session;

import org.bukkit.entity.Player;

public final class PlayerPoseSynchronizer {
    private PlayerPoseSynchronizer() {
    }

    public static void synchronize(Player target, Player observer) {
        if (observer.isSprinting() != target.isSprinting()) {
            observer.setSprinting(target.isSprinting());
        }
        if (observer.isSneaking() != target.isSneaking()) {
            observer.setSneaking(target.isSneaking());
        }
        if (observer.getPose() != target.getPose()) {
            observer.setPose(target.getPose());
        }
    }
}
