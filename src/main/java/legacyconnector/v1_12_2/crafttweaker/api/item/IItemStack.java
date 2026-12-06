package legacyconnector.v1_12_2.crafttweaker.api.item;

import java.util.List;

/** The stack methods used by 1.12 add-ons when reading and copying recipe inputs and outputs. */
public interface IItemStack extends IIngredient {
    String getName();
    String getDisplayName();
    int getDamage();
    int getMetadata();
    int getMaxStackSize();
    boolean isEmpty();
    boolean hasTag();
    IItemStack withDamage(int damage);
    IItemStack withAmount(int amount);

    @Override
    default IItemStack amount(int amount) {
        return withAmount(amount);
    }

    @Override
    default List<IItemStack> getItems() {
        return List.of(this);
    }
}
