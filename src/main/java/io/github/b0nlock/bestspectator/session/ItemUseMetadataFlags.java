package io.github.b0nlock.bestspectator.session;

import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EquipmentSlot;

public final class ItemUseMetadataFlags {
    public static final int USING_ITEM = 0x01;
    public static final int USING_OFF_HAND = 0x02;
    public static final int RIPTIDING = 0x04;
    public static final int ITEM_USE_MASK = USING_ITEM | USING_OFF_HAND;
    public static final int MANAGED_MASK = ITEM_USE_MASK | RIPTIDING;

    private ItemUseMetadataFlags() {
    }

    public static byte from(LivingEntity entity) {
        int flags = 0;
        if (entity.hasActiveItem()) {
            flags |= USING_ITEM;
            if (entity.getActiveItemHand() == EquipmentSlot.OFF_HAND) {
                flags |= USING_OFF_HAND;
            }
        }
        if (entity.isRiptiding()) {
            flags |= RIPTIDING;
        }
        return (byte) flags;
    }

    public static byte withoutItemUse(byte flags) {
        return (byte) (Byte.toUnsignedInt(flags) & ~ITEM_USE_MASK);
    }

    public static byte merge(byte originalFlags, byte desiredFlags) {
        int original = Byte.toUnsignedInt(originalFlags);
        int desired = Byte.toUnsignedInt(desiredFlags);
        return (byte) (
                (original & ~MANAGED_MASK)
                        | (desired & MANAGED_MASK)
        );
    }
}
