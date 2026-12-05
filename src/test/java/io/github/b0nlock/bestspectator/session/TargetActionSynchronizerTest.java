package io.github.b0nlock.bestspectator.session;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.SoundGroup;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import org.mockito.ArgumentCaptor;

class TargetActionSynchronizerTest {
    @Test
    void playsExperiencePickupSoundForObserver() {
        Player observer = mock(Player.class);

        TargetActionSynchronizer.playExperiencePickup(observer);

        ArgumentCaptor<Float> pitchCaptor = ArgumentCaptor.forClass(Float.class);
        verify(observer).playSound(
                eq(observer),
                eq(Sound.ENTITY_EXPERIENCE_ORB_PICKUP),
                eq(SoundCategory.PLAYERS),
                eq(0.35f),
                pitchCaptor.capture()
        );
        assertTrue(pitchCaptor.getValue() >= 0.55f && pitchCaptor.getValue() <= 1.25f);
    }

    @Test
    void playsAttackSoundAndDamageParticlesForObserver() {
        Player observer = mock(Player.class);
        Entity victim = mock(Entity.class);
        when(victim.getLocation()).thenReturn(new Location(null, 1.0, 2.0, 3.0));
        when(victim.getHeight()).thenReturn(2.0);

        TargetActionSynchronizer.playAttack(observer, victim, true, false);

        verify(observer).playSound(
                observer,
                Sound.ENTITY_PLAYER_ATTACK_CRIT,
                SoundCategory.PLAYERS,
                1.0f,
                1.0f
        );
        verify(observer).spawnParticle(
                Particle.DAMAGE_INDICATOR,
                1.0,
                3.0,
                3.0,
                6,
                0.3,
                0.3,
                0.3,
                0.1
        );
        verify(observer).spawnParticle(
                Particle.CRIT,
                1.0,
                3.0,
                3.0,
                8,
                0.3,
                0.3,
                0.3,
                0.1
        );
    }

    @Test
    void playsSprintAttackSoundWhenTargetWasSprintingBeforeTheHit() {
        Player observer = mock(Player.class);
        Entity victim = mock(Entity.class);
        when(observer.getWorld()).thenReturn(mock(World.class));

        TargetActionSynchronizer.playAttack(observer, victim, false, true);

        verify(observer).playSound(
                observer,
                Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK,
                SoundCategory.PLAYERS,
                1.0f,
                1.0f
        );
    }

    @Test
    void playsTheBlockBreakSoundGroupForObserver() {
        Player observer = mock(Player.class);
        Block block = mock(Block.class);
        BlockData blockData = mock(BlockData.class);
        SoundGroup soundGroup = mock(SoundGroup.class);
        Location blockLocation = new Location(null, 1.0, 2.0, 3.0);
        when(block.getLocation()).thenReturn(blockLocation);
        when(block.getBlockData()).thenReturn(blockData);
        when(blockData.getSoundGroup()).thenReturn(soundGroup);
        when(soundGroup.getBreakSound()).thenReturn(Sound.BLOCK_STONE_BREAK);
        when(soundGroup.getVolume()).thenReturn(0.8f);
        when(soundGroup.getPitch()).thenReturn(0.9f);

        TargetActionSynchronizer.playBlockBreak(observer, block);

        verify(observer).playSound(
                new Location(null, 1.5, 2.5, 3.5),
                Sound.BLOCK_STONE_BREAK,
                SoundCategory.BLOCKS,
                0.8f,
                0.8f
        );
    }

    @Test
    void playsFlintAndSteelIgnitionSoundWithoutTreatingTheToolAsABlock() {
        Player observer = mock(Player.class);
        Location blockLocation = new Location(null, 1.0, 2.0, 3.0);

        TargetActionSynchronizer.playBlockPlace(observer, blockLocation, org.bukkit.Material.FLINT_AND_STEEL);

        verify(observer).playSound(
                new Location(null, 1.5, 2.5, 3.5),
                Sound.ITEM_FLINTANDSTEEL_USE,
                SoundCategory.BLOCKS,
                1.0f,
                0.8f
        );
    }

    @Test
    void playsFireChargeUseSoundInsteadOfBlockPlaceSound() {
        Player observer = mock(Player.class);
        Location blockLocation = new Location(null, 1.0, 2.0, 3.0);

        TargetActionSynchronizer.playBlockPlace(observer, blockLocation, org.bukkit.Material.FIRE_CHARGE);

        verify(observer).playSound(
                new Location(null, 1.5, 2.5, 3.5),
                Sound.ITEM_FIRECHARGE_USE,
                SoundCategory.BLOCKS,
                1.0f,
                0.8f
        );
    }
}
