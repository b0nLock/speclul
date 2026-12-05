package io.github.b0nlock.bestspectator.session;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.SoundGroup;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

public final class TargetActionSynchronizer {
    private TargetActionSynchronizer() {
    }

    public static void playExperiencePickup(Player observer) {
        observer.playSound(
                observer,
                Sound.ENTITY_EXPERIENCE_ORB_PICKUP,
                SoundCategory.PLAYERS,
                0.35f,
                (float) (0.5 * ((Math.random() - Math.random()) * 0.7 + 1.8))
        );
    }

    public static void playAttack(Player observer, Entity victim, boolean critical, boolean sprinting) {
        observer.playSound(
                observer,
                sprinting
                        ? Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK
                        : critical ? Sound.ENTITY_PLAYER_ATTACK_CRIT : Sound.ENTITY_PLAYER_ATTACK_STRONG,
                SoundCategory.PLAYERS,
                1.0f,
                1.0f
        );

        if (observer.getWorld() != victim.getWorld()) {
            return;
        }
        Location victimLocation = victim.getLocation();
        double particleX = victimLocation.getX();
        double particleY = victimLocation.getY() + victim.getHeight() / 2.0;
        double particleZ = victimLocation.getZ();
        observer.spawnParticle(
                Particle.DAMAGE_INDICATOR,
                particleX,
                particleY,
                particleZ,
                6,
                0.3,
                0.3,
                0.3,
                0.1
        );
        if (critical) {
            observer.spawnParticle(
                    Particle.CRIT,
                    particleX,
                    particleY,
                    particleZ,
                    8,
                    0.3,
                    0.3,
                    0.3,
                    0.1
            );
        }
    }

    public static void playBlockBreak(Player observer, Block block) {
        SoundGroup soundGroup = block.getBlockData().getSoundGroup();
        playBlockSound(observer, block.getLocation(), soundGroup, soundGroup.getBreakSound());
    }

    public static void playBlockPlace(Player observer, Location location, Material material) {
        if (material == Material.FLINT_AND_STEEL) {
            playSoundAtBlock(observer, location, Sound.ITEM_FLINTANDSTEEL_USE, 1.0f, 0.8f);
            return;
        }
        if (material == Material.FIRE_CHARGE) {
            playSoundAtBlock(observer, location, Sound.ITEM_FIRECHARGE_USE, 1.0f, 0.8f);
            return;
        }
        if (!material.isBlock()) {
            return;
        }
        BlockData blockData = Bukkit.createBlockData(material);
        SoundGroup soundGroup = blockData.getSoundGroup();
        playBlockSound(observer, location, soundGroup, soundGroup.getPlaceSound());
    }

    private static void playBlockSound(Player observer, Location location, SoundGroup soundGroup, Sound sound) {
        playSoundAtBlock(observer, location, sound, soundGroup.getVolume(), 0.8f);
    }

    private static void playSoundAtBlock(
            Player observer,
            Location location,
            Sound sound,
            float volume,
            float pitch
    ) {
        if (observer.getWorld() != location.getWorld()) {
            return;
        }
        Location soundLocation = location.clone().add(0.5, 0.5, 0.5);
        observer.playSound(
                soundLocation,
                sound,
                SoundCategory.BLOCKS,
                volume,
                pitch
        );
    }
}
