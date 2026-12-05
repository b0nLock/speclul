package io.github.b0nlock.bestspectator.session;

import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class PotionEffectSynchronizer {
    private static final int DURATION_TOLERANCE_TICKS = 2;

    private PotionEffectSynchronizer() {
    }

    public static List<PotionEffect> snapshot(LivingEntity entity) {
        return List.copyOf(entity.getActivePotionEffects());
    }

    public static void synchronize(LivingEntity source, LivingEntity observer) {
        Map<PotionEffectType, List<PotionEffect>> sourceEffects = groupByType(source.getActivePotionEffects());
        Map<PotionEffectType, List<PotionEffect>> observerEffects = groupByType(observer.getActivePotionEffects());
        Set<PotionEffectType> types = new HashSet<>(sourceEffects.keySet());
        types.addAll(observerEffects.keySet());

        for (PotionEffectType type : types) {
            List<PotionEffect> desired = sourceEffects.getOrDefault(type, List.of());
            List<PotionEffect> current = observerEffects.getOrDefault(type, List.of());
            if (sameEffects(desired, current)) {
                continue;
            }

            observer.removePotionEffect(type);
            if (!desired.isEmpty()) {
                observer.addPotionEffects(desired);
            }
        }
    }

    public static void restore(LivingEntity entity, Collection<PotionEffect> effects) {
        for (PotionEffect effect : entity.getActivePotionEffects()) {
            entity.removePotionEffect(effect.getType());
        }
        if (!effects.isEmpty()) {
            entity.addPotionEffects(effects);
        }
    }

    private static Map<PotionEffectType, List<PotionEffect>> groupByType(Collection<PotionEffect> effects) {
        Map<PotionEffectType, List<PotionEffect>> grouped = new HashMap<>();
        for (PotionEffect effect : effects) {
            grouped.computeIfAbsent(effect.getType(), ignored -> new ArrayList<>()).add(effect);
        }
        return grouped;
    }

    private static boolean sameEffects(List<PotionEffect> first, List<PotionEffect> second) {
        if (first.size() != second.size()) {
            return false;
        }

        boolean[] matched = new boolean[second.size()];
        for (PotionEffect desired : first) {
            boolean foundMatch = false;
            for (int index = 0; index < second.size(); index++) {
                if (!matched[index] && sameEffect(desired, second.get(index))) {
                    matched[index] = true;
                    foundMatch = true;
                    break;
                }
            }
            if (!foundMatch) {
                return false;
            }
        }
        return true;
    }

    private static boolean sameEffect(PotionEffect first, PotionEffect second) {
        return first.getAmplifier() == second.getAmplifier()
                && first.isAmbient() == second.isAmbient()
                && first.hasParticles() == second.hasParticles()
                && first.hasIcon() == second.hasIcon()
                && first.isInfinite() == second.isInfinite()
                && (first.isInfinite()
                || Math.abs(first.getDuration() - second.getDuration()) <= DURATION_TOLERANCE_TICKS);
    }
}
