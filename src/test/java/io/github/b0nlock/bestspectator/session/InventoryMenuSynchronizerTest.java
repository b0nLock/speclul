package io.github.b0nlock.bestspectator.session;

import org.bukkit.Material;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InventoryMenuSynchronizerTest {
    @Test
    void mapsPersonalCraftingGridIntoReadOnlyWorkbenchMirror() {
        CraftingInventory source = mock(CraftingInventory.class);
        CraftingInventory mirror = mock(CraftingInventory.class);
        ItemStack[] personalMatrix = {
                new ItemStack(Material.OAK_PLANKS, 2),
                null,
                new ItemStack(Material.STICK, 1),
                new ItemStack(Material.STICK, 1)
        };
        ItemStack result = new ItemStack(Material.WOODEN_PICKAXE);
        when(source.getType()).thenReturn(InventoryType.CRAFTING);
        when(source.getMatrix()).thenReturn(personalMatrix);
        when(source.getResult()).thenReturn(result);
        when(mirror.getMatrix()).thenReturn(new ItemStack[9]);

        org.junit.jupiter.api.Assertions.assertTrue(InventoryMenuSynchronizer.synchronize(source, mirror));

        ArgumentCaptor<ItemStack[]> matrixCaptor = ArgumentCaptor.forClass(ItemStack[].class);
        verify(mirror).setMatrix(matrixCaptor.capture());
        ItemStack[] mirroredMatrix = matrixCaptor.getValue();
        assertEquals(9, mirroredMatrix.length);
        assertEquals(Material.OAK_PLANKS, mirroredMatrix[0].getType());
        assertNull(mirroredMatrix[1]);
        assertEquals(Material.STICK, mirroredMatrix[3].getType());
        assertEquals(Material.STICK, mirroredMatrix[4].getType());
        assertNotSame(personalMatrix[0], mirroredMatrix[0]);

        ArgumentCaptor<ItemStack> resultCaptor = ArgumentCaptor.forClass(ItemStack.class);
        verify(mirror).setResult(resultCaptor.capture());
        assertEquals(Material.WOODEN_PICKAXE, resultCaptor.getValue().getType());
        assertNotSame(result, resultCaptor.getValue());
    }
}
