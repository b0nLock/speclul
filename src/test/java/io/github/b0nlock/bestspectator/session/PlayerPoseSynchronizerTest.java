package io.github.b0nlock.bestspectator.session;

import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PlayerPoseSynchronizerTest {
    @Test
    void synchronizesSprintSneakAndSwimmingPose() {
        Player target = mock(Player.class);
        Player observer = mock(Player.class);
        when(target.isSprinting()).thenReturn(true);
        when(target.isSneaking()).thenReturn(true);
        when(observer.getPose()).thenReturn(Pose.STANDING);
        when(target.getPose()).thenReturn(Pose.SWIMMING);

        PlayerPoseSynchronizer.synchronize(target, observer);

        verify(observer).setSprinting(true);
        verify(observer).setSneaking(true);
        verify(observer).setPose(Pose.SWIMMING);
    }

    @Test
    void avoidsResettingUnchangedMovementState() {
        Player target = mock(Player.class);
        Player observer = mock(Player.class);
        when(target.isSprinting()).thenReturn(false);
        when(target.isSneaking()).thenReturn(false);
        when(observer.isSprinting()).thenReturn(false);
        when(observer.isSneaking()).thenReturn(false);
        when(observer.getPose()).thenReturn(Pose.STANDING);
        when(target.getPose()).thenReturn(Pose.STANDING);

        PlayerPoseSynchronizer.synchronize(target, observer);

        org.mockito.Mockito.verify(observer, org.mockito.Mockito.never()).setSprinting(false);
        org.mockito.Mockito.verify(observer, org.mockito.Mockito.never()).setSneaking(false);
        org.mockito.Mockito.verify(observer, org.mockito.Mockito.never()).setPose(Pose.STANDING);
    }
}
