package legacyconnector.v1_20_1;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import net.minecraft.world.entity.EquipmentSlot;
import org.junit.jupiter.api.Test;

class EquipmentSlotCompat1201Test {
    @Test
    void preservesLegacyTypeAndIndexMapping() {
        assertSame(EquipmentSlot.MAINHAND, Compat1201.equipmentSlotByTypeAndIndex(EquipmentSlot.Type.HAND, 0));
        assertSame(EquipmentSlot.OFFHAND, Compat1201.equipmentSlotByTypeAndIndex(EquipmentSlot.Type.HAND, 1));
        assertSame(EquipmentSlot.FEET, Compat1201.equipmentSlotByTypeAndIndex(EquipmentSlot.Type.HUMANOID_ARMOR, 0));
        assertSame(EquipmentSlot.LEGS, Compat1201.equipmentSlotByTypeAndIndex(EquipmentSlot.Type.HUMANOID_ARMOR, 1));
        assertSame(EquipmentSlot.CHEST, Compat1201.equipmentSlotByTypeAndIndex(EquipmentSlot.Type.HUMANOID_ARMOR, 2));
        assertSame(EquipmentSlot.HEAD, Compat1201.equipmentSlotByTypeAndIndex(EquipmentSlot.Type.HUMANOID_ARMOR, 3));
    }

    @Test
    void missingLegacySlotStillThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> Compat1201.equipmentSlotByTypeAndIndex(EquipmentSlot.Type.HUMANOID_ARMOR, 4));
    }
}
