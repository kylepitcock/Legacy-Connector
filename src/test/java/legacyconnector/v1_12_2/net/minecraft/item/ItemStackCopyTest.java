package legacyconnector.v1_12_2.net.minecraft.item;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ItemStackCopyTest {
    @Test
    void copyingDoesNotCallComputedDamageAndPreservesRawMetadata() {
        Item item = new Item() {
            @Override public int getDamage(ItemStack stack) {
                return stack.copy().getMetadata() + 10;
            }
        };
        ItemStack stack = new ItemStack(item, 2, 7);
        stack.getOrCreateSubCompound("test").setString("value", "original");
        ItemStack copy = stack.copy();
        assertEquals(7, copy.getMetadata());
        assertEquals(17, stack.getItemDamage());
        copy.getSubCompound("test").setString("value", "copy");
        assertEquals("original", stack.getSubCompound("test").getString("value"));
    }
}
