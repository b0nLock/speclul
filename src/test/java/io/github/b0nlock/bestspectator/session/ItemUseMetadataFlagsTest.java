package io.github.b0nlock.bestspectator.session;

import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ItemUseMetadataFlagsTest {
    @Test
    void encodesActiveMainHand() {
        LivingEntity entity = mock(LivingEntity.class);
        when(entity.hasActiveItem()).thenReturn(true);
        when(entity.getActiveItemHand()).thenReturn(EquipmentSlot.HAND);

        assertEquals(ItemUseMetadataFlags.USING_ITEM, Byte.toUnsignedInt(ItemUseMetadataFlags.from(entity)));
    }

    @Test
    void encodesActiveOffHandAndRiptiding() {
        LivingEntity entity = mock(LivingEntity.class);
        when(entity.hasActiveItem()).thenReturn(true);
        when(entity.getActiveItemHand()).thenReturn(EquipmentSlot.OFF_HAND);
        when(entity.isRiptiding()).thenReturn(true);

        int flags = Byte.toUnsignedInt(ItemUseMetadataFlags.from(entity));

        assertEquals(
                ItemUseMetadataFlags.USING_ITEM
                        | ItemUseMetadataFlags.USING_OFF_HAND
                        | ItemUseMetadataFlags.RIPTIDING,
                flags
        );
    }

    @Test
    void clearsHandUseBitsWithoutChangingOtherFlags() {
        byte flags = (byte) (
                ItemUseMetadataFlags.USING_ITEM
                        | ItemUseMetadataFlags.USING_OFF_HAND
                        | ItemUseMetadataFlags.RIPTIDING
                        | 0x08
        );

        assertEquals(
                ItemUseMetadataFlags.RIPTIDING | 0x08,
                Byte.toUnsignedInt(ItemUseMetadataFlags.withoutItemUse(flags))
        );
    }

    @Test
    void mergeChangesOnlyFlagsOwnedByTheSynchronizer() {
        byte original = (byte) 0xA8;
        byte desired = (byte) (
                ItemUseMetadataFlags.USING_ITEM
                        | ItemUseMetadataFlags.USING_OFF_HAND
        );

        assertEquals(
                0xAB,
                Byte.toUnsignedInt(ItemUseMetadataFlags.merge(original, desired))
        );
    }
}
