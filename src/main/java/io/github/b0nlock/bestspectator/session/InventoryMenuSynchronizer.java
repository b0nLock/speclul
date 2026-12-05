package io.github.b0nlock.bestspectator.session;

import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public final class InventoryMenuSynchronizer {
    private InventoryMenuSynchronizer() {
    }

    public static boolean isCraftingMenu(Inventory inventory) {
        return inventory.getType() == InventoryType.CRAFTING
                || inventory.getType() == InventoryType.WORKBENCH;
    }

    public static boolean synchronize(Inventory source, Inventory mirror) {
        if (source == mirror) {
            return true;
        }
        if (!(source instanceof CraftingInventory sourceCrafting)
                || !(mirror instanceof CraftingInventory mirrorCrafting)) {
            return false;
        }

        ItemStack[] sourceMatrix = sourceCrafting.getMatrix();
        ItemStack[] desiredMatrix;
        if (source.getType() == InventoryType.CRAFTING) {
            desiredMatrix = new ItemStack[9];
            desiredMatrix[0] = cloneItem(sourceMatrix[0]);
            desiredMatrix[1] = cloneItem(sourceMatrix[1]);
            desiredMatrix[3] = cloneItem(sourceMatrix[2]);
            desiredMatrix[4] = cloneItem(sourceMatrix[3]);
        } else {
            desiredMatrix = cloneItems(sourceMatrix);
        }
        if (!itemsEqual(mirrorCrafting.getMatrix(), desiredMatrix)) {
            mirrorCrafting.setMatrix(desiredMatrix);
        }
        ItemStack result = cloneItem(sourceCrafting.getResult());
        if (!itemsEqual(mirrorCrafting.getResult(), result)) {
            mirrorCrafting.setResult(result);
        }
        return true;
    }

    private static boolean itemsEqual(ItemStack[] first, ItemStack[] second) {
        if (first.length != second.length) {
            return false;
        }
        for (int index = 0; index < first.length; index++) {
            if (!itemsEqual(first[index], second[index])) {
                return false;
            }
        }
        return true;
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
