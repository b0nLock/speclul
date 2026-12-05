package io.github.b0nlock.bestspectator.session;

import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DamageSynchronizerTest {
    @Test
    void playsHurtAnimationUsingTargetDamageDirection() {
        Player target = mock(Player.class);
        Player observer = mock(Player.class);
        when(target.getHurtDirection()).thenReturn(135.0f);

        DamageSynchronizer.playHurtAnimation(target, observer);

        verify(observer).playHurtAnimation(135.0f);
        verify(observer).playSound(
                observer,
                Sound.ENTITY_PLAYER_HURT,
                SoundCategory.PLAYERS,
                1.0f,
                1.0f
        );
    }

    @Test
    void playsBurningHurtSoundWhenTargetIsOnFire() {
        Player target = mock(Player.class);
        Player observer = mock(Player.class);
        when(target.getFireTicks()).thenReturn(100);

        DamageSynchronizer.playHurtAnimation(target, observer);

        verify(observer).playSound(
                observer,
                Sound.ENTITY_PLAYER_HURT_ON_FIRE,
                SoundCategory.PLAYERS,
                1.0f,
                1.0f
        );
    }
}
