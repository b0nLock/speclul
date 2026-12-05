package io.github.b0nlock.bestspectator.session;

import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;

import java.util.List;
public final class ObserverStateSnapshot {
    private final ItemStack[] storage;
    private final ItemStack[] armor;
    private final ItemStack offHand;
    private final ItemStack cursor;
    private final int heldSlot;
    private final double health;
    private final double absorption;
    private final int foodLevel;
    private final float saturation;
    private final int level;
    private final float experience;
    private final int totalExperience;
    private final boolean healthScaled;
    private final double healthScale;
    private final List<PotionEffect> potionEffects;
    private final boolean usingItem;
    private final EquipmentSlot activeItemHand;
    private final int activeItemRemainingTime;
    private final boolean riptiding;

    private ObserverStateSnapshot(Player player) {
        PlayerInventory inventory = player.getInventory();
        storage = cloneItems(inventory.getStorageContents());
        armor = cloneItems(inventory.getArmorContents());
        offHand = cloneItem(inventory.getItemInOffHand());
        cursor = cloneItem(player.getItemOnCursor());
        heldSlot = inventory.getHeldItemSlot();
        health = player.getHealth();
        absorption = player.getAbsorptionAmount();
        foodLevel = player.getFoodLevel();
        saturation = player.getSaturation();
        level = player.getLevel();
        experience = player.getExp();
        totalExperience = player.getTotalExperience();
        healthScaled = player.isHealthScaled();
        healthScale = player.getHealthScale();
        potionEffects = PotionEffectSynchronizer.snapshot(player);
        usingItem = player.hasActiveItem();
        activeItemHand = usingItem ? player.getActiveItemHand() : EquipmentSlot.HAND;
        activeItemRemainingTime = usingItem ? player.getActiveItemRemainingTime() : 0;
        riptiding = player.isRiptiding();
    }

    public static ObserverStateSnapshot capture(Player player) {
        return new ObserverStateSnapshot(player);
    }

    public void mirrorFrom(Player source, Player observer) {
        PlayerInventory targetInventory = source.getInventory();
        PlayerInventory observerInventory = observer.getInventory();

        ItemStack[] sourceStorage = cloneItems(targetInventory.getStorageContents());
        ItemStack[] observerStorage = observerInventory.getStorageContents();
        for (int slot = 0; slot < sourceStorage.length; slot++) {
            if (!itemsEqual(observerStorage[slot], sourceStorage[slot])) {
                observerInventory.setItem(slot, cloneItem(sourceStorage[slot]));
            }
        }

        ItemStack[] sourceArmor = cloneItems(targetInventory.getArmorContents());
        ItemStack[] observerArmor = observerInventory.getArmorContents();
        if (!itemsEqual(observerArmor[0], sourceArmor[0])) {
            observerInventory.setBoots(cloneItem(sourceArmor[0]));
        }
        if (!itemsEqual(observerArmor[1], sourceArmor[1])) {
            observerInventory.setLeggings(cloneItem(sourceArmor[1]));
        }
        if (!itemsEqual(observerArmor[2], sourceArmor[2])) {
            observerInventory.setChestplate(cloneItem(sourceArmor[2]));
        }
        if (!itemsEqual(observerArmor[3], sourceArmor[3])) {
            observerInventory.setHelmet(cloneItem(sourceArmor[3]));
        }

        ItemStack sourceOffHand = cloneItem(targetInventory.getItemInOffHand());
        if (!itemsEqual(observerInventory.getItemInOffHand(), sourceOffHand)) {
            observerInventory.setItemInOffHand(sourceOffHand);
        }
        if (observer.getItemOnCursor() != null) {
            observer.setItemOnCursor(null);
        }

        if (observerInventory.getHeldItemSlot() != targetInventory.getHeldItemSlot()) {
            observerInventory.setHeldItemSlot(targetInventory.getHeldItemSlot());
        }

        double targetMaxHealth = source.getMaxHealth();
        double observerMaxHealth = observer.getMaxHealth();
        double syncedHealth = source.getHealth() / targetMaxHealth * observerMaxHealth;
        if (!observer.isHealthScaled()) {
            observer.setHealthScaled(true);
        }
        if (observer.getHealthScale() != targetMaxHealth) {
            observer.setHealthScale(targetMaxHealth);
        }
        if (observer.getHealth() != syncedHealth) {
            observer.setHealth(syncedHealth);
        }
        if (observer.getAbsorptionAmount() != source.getAbsorptionAmount()) {
            observer.setAbsorptionAmount(source.getAbsorptionAmount());
        }
        if (observer.getFoodLevel() != source.getFoodLevel()) {
            observer.setFoodLevel(source.getFoodLevel());
        }
        if (observer.getSaturation() != source.getSaturation()) {
            observer.setSaturation(source.getSaturation());
        }
        if (observer.getLevel() != source.getLevel()) {
            observer.setLevel(source.getLevel());
        }
        if (observer.getExp() != source.getExp()) {
            observer.setExp(source.getExp());
        }
        if (observer.getTotalExperience() != source.getTotalExperience()) {
            observer.setTotalExperience(source.getTotalExperience());
        }
        PotionEffectSynchronizer.synchronize(source, observer);
    }

    public void restore(Player player) {
        if (player.hasActiveItem()) {
            player.clearActiveItem();
        }
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < storage.length; slot++) {
            inventory.setItem(slot, cloneItem(storage[slot]));
        }
        inventory.setBoots(cloneItem(armor[0]));
        inventory.setLeggings(cloneItem(armor[1]));
        inventory.setChestplate(cloneItem(armor[2]));
        inventory.setHelmet(cloneItem(armor[3]));
        inventory.setItemInOffHand(cloneItem(offHand));
        player.setItemOnCursor(cloneItem(cursor));
        inventory.setHeldItemSlot(heldSlot);

        player.setFoodLevel(foodLevel);
        player.setSaturation(saturation);
        player.setLevel(level);
        player.setExp(experience);
        player.setTotalExperience(totalExperience);
        player.setAbsorptionAmount(absorption);
        player.setHealthScale(healthScale);
        player.setHealthScaled(healthScaled);
        player.setHealth(Math.min(health, player.getMaxHealth()));
        PotionEffectSynchronizer.restore(player, potionEffects);
        player.setRiptiding(riptiding);
        if (usingItem) {
            player.startUsingItem(activeItemHand);
            player.setActiveItemRemainingTime(activeItemRemainingTime);
        }
    }

    private static boolean itemsEqual(ItemStack first, ItemStack second) {
        return first == null ? second == null : first.equals(second);
    }

    private static ItemStack[] cloneItems(ItemStack[] items) {
        ItemStack[] result = new ItemStack[items.length];
        for (int index = 0; index < items.length; index++) {
            result[index] = cloneItem(items[index]);
        }
        return result;
    }

    private static ItemStack cloneItem(ItemStack item) {
        return item == null ? null : item.clone();
    }
}
