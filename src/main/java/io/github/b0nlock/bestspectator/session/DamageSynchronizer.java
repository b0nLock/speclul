package io.github.b0nlock.bestspectator.session;

import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

public final class DamageSynchronizer {
    private DamageSynchronizer() {
    }

    public static void playHurtAnimation(Player target, Player observer) {
        observer.playHurtAnimation(target.getHurtDirection());
        observer.playSound(
                observer,
                target.getFireTicks() > 0
                        ? Sound.ENTITY_PLAYER_HURT_ON_FIRE
                        : Sound.ENTITY_PLAYER_HURT,
                SoundCategory.PLAYERS,
                1.0f,
                1.0f
        );
    }
}
