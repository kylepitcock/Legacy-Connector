package legacyconnector.v1_7_10.net.minecraft.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTBase;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagList;
import legacyconnector.v1_7_10.net.minecraft.util.IIcon;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.ItemBridge;

/**
 * Legacy item stack as a <em>live view</em> over a modern {@link net.minecraft.world.item.ItemStack}.
 *
 * <p>1.7.10 code mutates stacks through public fields ({@code stack.stackSize--}). Those fields are declared here
 * so legacy code links, but the loader rewrites every access to the {@code mcc$get$/mcc$set$} accessors below,
 * which read and write the modern stack - so decrementing a stack taken from a player's inventory really
 * decrements it. Shim code itself must use {@link #mcc$count()} / {@link #mcc$setCount(int)}.</p>
 *
 * <p>Metadata/damage: for damageable items the legacy damage is the modern {@code DAMAGE} component; for items
 * with subtypes it selects the flattened modern item variant (or the {@code legacyconnector:legacy_meta} component for
 * subtypes that were never registered as variants). NBT lives in the {@code CUSTOM_DATA} component.</p>
 */
@com.google.gson.annotations.JsonAdapter(org.kylepitcock.legacyconnector.v1_7_10.bridge.LegacyGson1710.ItemStackAdapter.class)
public final class ItemStack {
    /** The "#.###" format vanilla uses for attribute values in tooltips (mods reflect it by its SRG name). */
    public static final java.text.DecimalFormat field_111284_a = new java.text.DecimalFormat("#.###");

    /** Phantom: accesses are redirected to {@link #mcc$get$stackSize}. */
    @Deprecated
    public int stackSize;
    /** Phantom: accesses are redirected to {@link #mcc$get$stackTagCompound}. */
    @Deprecated
    public NBTTagCompound stackTagCompound;
    /** Phantom: accesses are redirected to {@link #mcc$get$itemDamage}. */
    @Deprecated
    public int itemDamage;
    public int animationsToGo;

    private net.minecraft.world.item.ItemStack mcc$stack;
    private Item mcc$item;
    /** Set for views of a modern stack someone else holds (a slot's); their modern stack is never replaced. */
    private boolean mcc$wrapped;
    private NBTTagCompound mcc$tagView;
    private CustomData mcc$tagSource;
    private net.minecraft.core.component.DataComponentPatch mcc$tagExtra;

    public ItemStack(Block block) {
        this(block, 1);
    }

    public ItemStack(Block block, int count) {
        this(block, count, 0);
    }

    public ItemStack(Block block, int count, int meta) {
        this(Item.getItemFromBlock(block), count, meta);
        if (mcc$item == null && block != null) {
            // 1.5.2 and 1.6.4 stacks held the block's id and bound the item when used, so mods build recipe results from blocks they register later
            mcc$deferredBlock = block;
            mcc$deferredCount = count;
            mcc$deferredMeta = meta;
        }
    }

    /** A block whose item was not registered when the stack was made (see {@link #mcc$resolveDeferred}). */
    private Block mcc$deferredBlock;
    private int mcc$deferredCount;
    private int mcc$deferredMeta;

    /** The block of a stack whose item does not exist yet (the block was not registered): its id is the block's id in 1.4.7 to 1.6.4. */
    public Block mcc$pendingBlock() {
        return mcc$deferredBlock;
    }

    /** Binds the item of a stack made from a block that had none yet, once the block's item exists. */
    private void mcc$resolveDeferred() {
        Block block = mcc$deferredBlock;
        if (block == null) return;
        Item item = Item.getItemFromBlock(block);
        if (item == null) return;
        mcc$deferredBlock = null;
        mcc$item = item;
        mcc$stack = ItemBridge.toModern(item, mcc$deferredCount, Math.max(0, mcc$deferredMeta));
        // a tag set while there was no item yet: Forestry tells its farm blocks of different materials apart by it (#382)
        NBTTagCompound tag = mcc$looseTag;
        if (tag != null) {
            mcc$looseTag = null;
            setTagCompound(tag);
        }
    }

    public ItemStack(Item item) {
        this(item, 1);
    }

    public ItemStack(Item item, int count) {
        this(item, count, 0);
    }

    public ItemStack(Item item, int count, int meta) {
        this.mcc$item = item;
        this.mcc$stack = ItemBridge.toModern(item, count, Math.max(0, meta)); // 1.7.10 clamps a negative damage to 0 (Traincraft's NEI handler loops forever on a damage of -1)
        // A stack of size 0 is the empty modern stack, which has no damage: mods that name their subtypes build "new ItemStack(block, 0, meta)" keys
        // for LanguageRegistry.addName (Xycraft), and every subtype got the damage 0 name.
        if (count <= 0 && meta > 0) mcc$emptiedMeta = meta;
        if (meta >= 0 && mcc$stack.is(net.minecraft.world.item.Items.POTION)) {
            // a 1.7.10 potion is a damage value (the brewing bits): the modern potion with those effects
            var potion = org.kylepitcock.legacyconnector.v1_7_10.bridge.Brewing1710.stackOf(meta);
            if (!potion.isEmpty()) {
                potion.setCount(mcc$stack.getCount());
                mcc$stack = potion;
            }
        }
    }

    private ItemStack(net.minecraft.world.item.ItemStack modern, Item legacy) {
        this.mcc$stack = modern;
        this.mcc$item = legacy;
    }

    /**
     * The views wrapped on this thread, as modern/view pairs in a direct-mapped table of {@link #RECENT_SIZE} slots (by identity
     * hash): the stacks a HUD overlay, tooltip or renderer wraps every frame get the view they got last frame instead of a new one.
     */
    private static final int RECENT_SIZE = 64;
    private static final ThreadLocal<Object[]> RECENT = ThreadLocal.withInitial(() -> new Object[RECENT_SIZE * 2]);

    /**
     * Wraps a modern stack without copying. Returns null for empty stacks (legacy code expects null), except for a stack legacy code
     * just decremented to 0 through a view of it: 1.7.10 kept that object in the slot until the caller removed it, and mods fetch it
     * again to check ({@code player.getCurrentEquippedItem().stackSize--; if (player.getCurrentEquippedItem().stackSize == 0)},
     * Thaumcraft's pedestal), so the same view comes back with stackSize 0. A stack wrapped again while its last view still views it
     * gets that view back (one legacy object per stack, as in 1.7.10).
     */
    public static ItemStack mcc$wrap(net.minecraft.world.item.ItemStack modern) {
        if (modern == null) return null;
        Object[] recent = RECENT.get();
        int at = (System.identityHashCode(modern) & (RECENT_SIZE - 1)) * 2;
        ItemStack known = recent[at] == modern ? (ItemStack) recent[at + 1] : null;
        if (modern.isEmpty()) {
            if (modern == net.minecraft.world.item.ItemStack.EMPTY || modern.getCount() != 0) return null;
            return known;
        }
        // still a view of this stack (setItem, setItemDamage or readFromNBT can make a view take another modern stack)
        if (known != null && known.mcc$stack == modern) return known;
        ItemStack view = new ItemStack(modern, ItemBridge.legacyItemOf(modern));
        view.mcc$wrapped = true;
        if (modern.is(net.minecraft.world.item.Items.WRITTEN_BOOK)) {
            var content = modern.get(DataComponents.WRITTEN_BOOK_CONTENT);
            if (content == null || WrittenBookContent.EMPTY.equals(content)) view.mcc$syncWrittenBook(view.getTagCompound());
        }
        recent[at] = modern;
        recent[at + 1] = view;
        return view;
    }

    /** Modern stack backing this view (shared, not a copy). */
    public net.minecraft.world.item.ItemStack mcc$modern() {
        if (mcc$deferredBlock != null) mcc$resolveDeferred();
        if (!mcc$wrapped) mcc$stack = ItemBridge.upgradeVariant(mcc$item, mcc$stack);
        return mcc$stack;
    }

    public static net.minecraft.world.item.ItemStack mcc$toModern(ItemStack legacy) {
        return legacy == null ? net.minecraft.world.item.ItemStack.EMPTY : legacy.mcc$modern();
    }

    // ------------------------------------------------------------------ virtual fields

    public static int mcc$get$stackSize(ItemStack s) {
        return s.mcc$count();
    }

    public static void mcc$set$stackSize(ItemStack s, int value) {
        s.mcc$setCount(value);
    }

    public static int mcc$get$itemDamage(ItemStack s) {
        return s.getItemDamage();
    }

    public static void mcc$set$itemDamage(ItemStack s, int value) {
        s.setItemDamage(value);
    }

    public static NBTTagCompound mcc$get$stackTagCompound(ItemStack s) {
        return s.getTagCompound();
    }

    public static void mcc$set$stackTagCompound(ItemStack s, NBTTagCompound tag) {
        s.setTagCompound(tag);
    }

    public int mcc$count() {
        return mcc$stack.getCount();
    }

    public void mcc$setCount(int count) {
        if (count <= 0 && mcc$stack.isEmpty()) return;
        if (count <= 0) {
            // A modern stack of 0 reads as empty: no components, no item. 1.7.10 kept the tag and damage of a stack used up
            // to 0, and mods read them afterwards (Witchery's thrown brew keeps the bottle it was thrown from, decremented to
            // 0 in survival, and applies its effects from the bottle's tag on impact). Keep them on this view.
            mcc$looseTag = getTagCompound();
            mcc$emptiedMeta = getItemDamage();
        }
        mcc$stack.setCount(count);
    }

    /** The damage this view had when legacy code took its count to 0 (see {@link #mcc$setCount}); -1 otherwise. */
    private int mcc$emptiedMeta = -1;

    // ------------------------------------------------------------------ identity

    public Item getItem() {
        if (mcc$item == null && mcc$deferredBlock != null) mcc$resolveDeferred();
        return mcc$item;
    }

    public void setItem(Item item) {
        net.minecraft.world.item.ItemStack replacement = ItemBridge.toModern(item, mcc$count(), getItemDamage());
        if (!mcc$stack.isEmpty() && !replacement.isEmpty()) {
            // the stack keeps its tag and other components (IC2 swaps a battery between its empty and charged item and the charge stays)
            Integer meta = replacement.get(org.kylepitcock.legacyconnector.core.data.CompatComponents.legacyMeta());
            replacement.applyComponents(mcc$stack.getComponentsPatch());
            if (meta != null) replacement.set(org.kylepitcock.legacyconnector.core.data.CompatComponents.legacyMeta(), meta);
            else replacement.remove(org.kylepitcock.legacyconnector.core.data.CompatComponents.legacyMeta());
        }
        if (mcc$wrapped && !mcc$stack.isEmpty() && !replacement.isEmpty()) {
            // a view of the stack a slot holds: change that stack, as 1.7.10 did (the slot keeps no copy)
            ItemBridge.adoptInPlace(mcc$stack, replacement);
            this.mcc$item = item;
            return;
        }
        this.mcc$item = item;
        this.mcc$stack = replacement;
    }

    public int getItemDamage() {
        if (mcc$item == null && mcc$deferredBlock != null) {
            mcc$resolveDeferred();
            if (mcc$deferredBlock != null) return Math.max(0, mcc$deferredMeta);
        }
        if (mcc$emptiedMeta >= 0 && mcc$stack.isEmpty()) return mcc$emptiedMeta;
        return ItemBridge.legacyDamage(mcc$item, mcc$stack);
    }

    public int getItemDamageForDisplay() {
        return getItemDamage();
    }

    public void setItemDamage(int damage) {
        if (mcc$item == null && mcc$deferredBlock != null) {
            // a stack of a block with no item yet keeps its metadata for when it binds (Thermal Expansion's sawmill sets it per Forestry log, #382)
            mcc$resolveDeferred();
            if (mcc$deferredBlock != null) {
                mcc$deferredMeta = Math.max(0, damage);
                return;
            }
        }
        net.minecraft.world.item.ItemStack result = ItemBridge.withLegacyDamage(mcc$item, mcc$stack, Math.max(0, damage));
        if (mcc$wrapped && result != mcc$stack && !mcc$stack.isEmpty() && !result.isEmpty()) {
            // another subtype of a stack a slot holds: the slot's stack becomes it (a copy would leave the slot unchanged)
            ItemBridge.adoptInPlace(mcc$stack, result);
            return;
        }
        mcc$stack = result;
    }

    public int mcc$rawDamage() {
        return mcc$stack.getDamageValue();
    }

    public void mcc$setRawDamage(int damage) {
        mcc$stack.setDamageValue(damage);
    }

    public int getMaxDamage() {
        return mcc$item == null ? 0 : mcc$item.getMaxDamage(this);
    }

    public boolean isItemStackDamageable() {
        return mcc$item != null && mcc$item.getMaxDamage() > 0 && (!mcc$item.getHasSubtypes());
    }

    public boolean isItemDamaged() {
        return isItemStackDamageable() && getItemDamage() > 0;
    }

    public boolean getHasSubtypes() {
        return mcc$item != null && mcc$item.getHasSubtypes();
    }

    public int getMaxStackSize() {
        return mcc$item == null ? 64 : mcc$item.getItemStackLimit(this);
    }

    public boolean isStackable() {
        return getMaxStackSize() > 1 && (!isItemStackDamageable() || !isItemDamaged());
    }

    public boolean attemptDamageItem(int amount, Random random) {
        if (!isItemStackDamageable()) return false;
        int damage = getItemDamage() + amount;
        setItemDamage(damage);
        return damage > getMaxDamage();
    }

    public void damageItem(int amount, EntityLivingBase entity) {
        if (entity instanceof EntityPlayer player && player.capabilities.mcc$creative()) return;
        if (isItemStackDamageable() && attemptDamageItem(amount, entity.getRNG())) {
            entity.renderBrokenItemStack(this);
            mcc$setCount(mcc$count() - 1);
            if (mcc$count() < 0) mcc$setCount(0);
            setItemDamage(0);
        }
    }

    // ------------------------------------------------------------------ NBT

    /**
     * 1.7.10 kept a stack's tag apart from its item. A stack with no usable modern item (the item is null or was never
     * registered) is empty in the modern game and cannot hold components, so a tag set on it is kept here.
     */
    private NBTTagCompound mcc$looseTag;

    public boolean hasTagCompound() {
        // As 1.7.10: a stack whose tag was assigned an (empty) compound has one. Code such as
        // "if (!stack.hasTagCompound()) stack.stackTagCompound = new NBTTagCompound();" relies on it.
        return mcc$stack.get(DataComponents.CUSTOM_DATA) != null || (mcc$stack.isEmpty() && mcc$looseTag != null)
                || org.kylepitcock.legacyconnector.v1_7_10.bridge.ComponentCarrier.extra(mcc$stack) != null;
    }

    public NBTTagCompound getTagCompound() {
        CustomData data = mcc$stack.get(DataComponents.CUSTOM_DATA);
        var extra = org.kylepitcock.legacyconnector.v1_7_10.bridge.ComponentCarrier.extra(mcc$stack);
        if (data == null && extra == null) {
            if (mcc$stack.isEmpty() && mcc$looseTag != null) return mcc$looseTag;
            mcc$tagView = null;
            mcc$tagSource = null;
            mcc$tagExtra = null;
            return null;
        }
        if (mcc$tagView == null || mcc$tagSource != data || !java.util.Objects.equals(mcc$tagExtra, extra)) {
            CompoundTag copy = data == null ? new CompoundTag() : data.copyTag();
            if (extra != null) {
                var carried = org.kylepitcock.legacyconnector.v1_7_10.bridge.ComponentCarrier.encode(extra);
                if (carried != null) copy.put(org.kylepitcock.legacyconnector.v1_7_10.bridge.ComponentCarrier.KEY, carried);
                else if (data == null) return null;
            }
            NBTTagCompound view = new NBTTagCompound(copy);
            view.mcc$setChangeListener(() -> mcc$writeTag(view));
            mcc$tagView = view;
            mcc$tagSource = data;
            mcc$tagExtra = extra;
        }
        return mcc$tagView;
    }

    public void setTagCompound(NBTTagCompound tag) {
        if (tag == null) {
            mcc$stack.remove(DataComponents.CUSTOM_DATA);
            mcc$tagView = null;
            mcc$tagSource = null;
            mcc$looseTag = null;
            return;
        }
        if (mcc$stack.isEmpty()) {
            mcc$looseTag = tag;
            return;
        }
        tag.mcc$setChangeListener(() -> mcc$writeTag(tag));
        mcc$tagView = tag;
        mcc$writeTag(tag);
    }

    private void mcc$writeTag(NBTTagCompound tag) {
        CompoundTag raw = tag.mcc$modern();
        String key = org.kylepitcock.legacyconnector.v1_7_10.bridge.ComponentCarrier.KEY;
        if (raw.contains(key)) {
            // the components the legacy tag carried go back where they came from (see ComponentCarrier); the rest is the custom data
            org.kylepitcock.legacyconnector.v1_7_10.bridge.ComponentCarrier.apply(mcc$stack, raw.get(key));
            raw = raw.copy();
            raw.remove(key);
            if (raw.isEmpty()) mcc$stack.remove(DataComponents.CUSTOM_DATA);
            else mcc$stack.set(DataComponents.CUSTOM_DATA, CustomData.of(raw));
        } else {
            mcc$stack.set(DataComponents.CUSTOM_DATA, CustomData.of(raw));
        }
        mcc$tagSource = mcc$stack.get(DataComponents.CUSTOM_DATA);
        mcc$tagExtra = org.kylepitcock.legacyconnector.v1_7_10.bridge.ComponentCarrier.extra(mcc$stack);
        if (tag.hasKey("CustomPotionEffects", 9)) org.kylepitcock.legacyconnector.v1_7_10.bridge.Brewing1710.syncCustomEffects(this);
        if (tag.hasKey("ench", 9)) ItemBridge.syncEnchantments(this, false);
        if (tag.hasKey("StoredEnchantments", 9)) ItemBridge.syncEnchantments(this, true);
        if (mcc$stack.is(net.minecraft.world.item.Items.WRITTEN_BOOK)) mcc$syncWrittenBook(tag);
    }

    private void mcc$syncWrittenBook(NBTTagCompound tag) {
        if (tag == null || !tag.hasKey("title", 8) || !tag.hasKey("author", 8) || !tag.hasKey("pages", 9)) return;
        String title = tag.getString("title");
        if (title.length() > WrittenBookContent.TITLE_MAX_LENGTH) title = title.substring(0, WrittenBookContent.TITLE_MAX_LENGTH);
        NBTTagList pages = tag.getTagList("pages", 8);
        List<Filterable<Component>> text = new ArrayList<>(pages.tagCount());
        for (int i = 0; i < pages.tagCount(); i++) text.add(Filterable.passThrough(Component.literal(pages.getStringTagAt(i))));
        int generation = Math.clamp(tag.getInteger("generation"), 0, WrittenBookContent.MAX_GENERATION);
        mcc$stack.set(DataComponents.WRITTEN_BOOK_CONTENT,
                new WrittenBookContent(Filterable.passThrough(title), tag.getString("author"), generation, List.copyOf(text), true));
    }

    /** AM2's inscription slot already holds a written book, so finish that stack in place. */
    public static ItemStack mcc$finishWrittenBook(ItemStack book, String title, String author) {
        NBTTagCompound tag = book.getTagCompound();
        tag.setString("title", title);
        tag.setString("author", author);
        return book;
    }

    public void setTagInfo(String key, NBTBase value) {
        NBTTagCompound tag = getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            setTagCompound(tag);
        }
        tag.setTag(key, value);
    }

    public NBTTagList getEnchantmentTagList() {
        NBTTagCompound tag = getTagCompound();
        if (tag != null && tag.hasKey("ench", 9)) return tag.getTagList("ench", 10);
        return ItemBridge.legacyEnchantments(mcc$stack);
    }

    /** Legacy {@code ench} tag entry; custom enchantments have no modern equivalent, so the tag is the source of truth. */
    public void addEnchantment(legacyconnector.v1_7_10.net.minecraft.enchantment.Enchantment enchantment, int level) {
        NBTTagCompound tag = getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            setTagCompound(tag);
        }
        if (!tag.hasKey("ench", 9)) tag.setTag("ench", new NBTTagList());
        NBTTagList list = tag.getTagList("ench", 10);
        NBTTagCompound entry = new NBTTagCompound();
        entry.setShort("id", (short) enchantment.effectId);
        entry.setShort("lvl", (short) level);
        list.appendTag(entry);
        tag.setTag("ench", list);
        setTagCompound(tag);
        ItemBridge.syncEnchantments(this, false);
    }

    public boolean isItemEnchanted() {
        NBTTagList list = getEnchantmentTagList();
        return mcc$stack.isEnchanted() || (list != null && list.tagCount() > 0);
    }

    public boolean isItemEnchantable() {
        return mcc$stack.isEnchantable();
    }

    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        ItemBridge.writeLegacyNBT(this, nbt);
        return nbt;
    }

    public void readFromNBT(NBTTagCompound nbt) {
        ItemStack read = loadItemStackFromNBT(nbt);
        if (read != null) {
            this.mcc$item = read.mcc$item;
            this.mcc$stack = read.mcc$stack;
            this.mcc$tagView = null;
        }
    }

    public static ItemStack loadItemStackFromNBT(NBTTagCompound nbt) {
        ItemStack read = ItemBridge.readLegacyNBT(nbt);
        var site = org.kylepitcock.legacyconnector.v1_7_10.bridge.CoremodSites.STACK_READ; // coremod hook site (no-op unless listed)
        if (read != null && site.listed() && site.active()) site.fire(read, nbt);
        return read;
    }

    // ------------------------------------------------------------------ names, display

    public String getUnlocalizedName() {
        return mcc$item == null ? "item.null" : mcc$item.getUnlocalizedName(this);
    }

    public String getDisplayName() {
        if (mcc$stack.has(DataComponents.CUSTOM_NAME)) return mcc$stack.getHoverName().getString();
        String named = org.kylepitcock.legacyconnector.v1_7_10.adapter.ItemCallbacks.mcc$legacyDisplayName(mcc$stack);
        if (named != null) return named;
        return mcc$item == null ? "" : mcc$item.getItemStackDisplayName(this);
    }

    public ItemStack setStackDisplayName(String name) {
        mcc$stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return this;
    }

    public void func_135074_t() {
        mcc$stack.remove(DataComponents.CUSTOM_NAME);
    }

    public boolean hasDisplayName() {
        return mcc$stack.has(DataComponents.CUSTOM_NAME);
    }

    public EnumRarity getRarity() {
        EnumRarity own = mcc$item == null ? EnumRarity.common : mcc$item.getRarity(this);
        var site = org.kylepitcock.legacyconnector.v1_7_10.bridge.CoremodSites.ITEM_RARITY; // coremod hook site (no-op unless listed)
        return site.listed() && site.active() && site.replace(own, this) instanceof EnumRarity answer ? answer : own;
    }

    public boolean hasEffect() {
        return mcc$item != null && mcc$item.hasEffect(this);
    }

    public IIcon getIconIndex() {
        return mcc$item == null ? null : mcc$item.getIconIndex(this);
    }

    public int getItemSpriteNumber() {
        return mcc$item == null ? 0 : mcc$item.getSpriteNumber();
    }

    public List<String> getTooltip(EntityPlayer player, boolean advanced) {
        List<String> list = new ArrayList<>();
        list.add(getDisplayName());
        if (mcc$item != null) mcc$item.addInformation(this, player, list, advanced);
        return list;
    }

    public int getRepairCost() {
        Integer cost = mcc$stack.get(DataComponents.REPAIR_COST);
        return cost == null ? 0 : cost;
    }

    public void setRepairCost(int cost) {
        mcc$stack.set(DataComponents.REPAIR_COST, cost);
    }

    // ------------------------------------------------------------------ behaviour delegation

    public boolean tryPlaceItemIntoWorld(EntityPlayer player, World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
        return mcc$item != null && mcc$item.onItemUse(this, player, world, x, y, z, side, hitX, hitY, hitZ);
    }

    public float getStrVsBlock(Block block) {
        return mcc$item == null ? 1.0F : mcc$item.getStrVsBlock(this, block);
    }

    public ItemStack useItemRightClick(World world, EntityPlayer player) {
        return mcc$item == null ? this : mcc$item.onItemRightClick(this, world, player);
    }

    public ItemStack onFoodEaten(World world, EntityPlayer player) {
        return mcc$item == null ? this : mcc$item.onEaten(this, world, player);
    }

    public void onPlayerStoppedUsing(World world, EntityPlayer player, int count) {
        if (mcc$item != null) mcc$item.onPlayerStoppedUsing(this, world, player, count);
    }

    public EnumAction getItemUseAction() {
        return mcc$item == null ? EnumAction.none : mcc$item.getItemUseAction(this);
    }

    public int getMaxItemUseDuration() {
        return mcc$item == null ? 0 : mcc$item.getMaxItemUseDuration(this);
    }

    public void hitEntity(EntityLivingBase target, EntityPlayer attacker) {
        if (mcc$item != null && mcc$item.hitEntity(this, target, attacker)) attacker.mcc$addStat("useItem");
    }

    public boolean interactWithEntity(EntityPlayer player, EntityLivingBase entity) {
        return mcc$item != null && mcc$item.itemInteractionForEntity(this, player, entity);
    }

    public void onCrafting(World world, EntityPlayer player, int amount) {
        if (mcc$item != null) mcc$item.onCreated(this, world, player);
    }

    public void updateAnimation(World world, legacyconnector.v1_7_10.net.minecraft.entity.Entity entity, int slot, boolean current) {
        if (animationsToGo > 0) animationsToGo--;
        if (mcc$item != null) mcc$item.onUpdate(this, world, entity, slot, current);
    }

    // ------------------------------------------------------------------ copies and comparisons

    public ItemStack copy() {
        if (mcc$deferredBlock != null) {
            mcc$resolveDeferred();
            if (mcc$deferredBlock != null) {
                ItemStack c = new ItemStack(net.minecraft.world.item.ItemStack.EMPTY, null);
                c.mcc$deferredBlock = mcc$deferredBlock;
                c.mcc$deferredCount = mcc$deferredCount;
                c.mcc$deferredMeta = mcc$deferredMeta;
                if (mcc$looseTag != null) c.mcc$looseTag = (NBTTagCompound) mcc$looseTag.copy();
                return c;
            }
        }
        if (mcc$item != null && mcc$stack.isEmpty()) {
            // A stack used up to 0 still has its item in 1.7.10, and mods copy it and set the count back (Botania's apothecary decrements the
            // thrown petal, then stores a copy with stackSize 1): the modern copy of an empty stack is the shared empty stack, which kept the copy at 0.
            ItemStack c = new ItemStack(ItemBridge.toModern(mcc$item, 1, getItemDamage()), mcc$item);
            NBTTagCompound tag = getTagCompound();
            if (tag != null) c.setTagCompound((NBTTagCompound) tag.copy());
            c.mcc$setCount(0);
            return c;
        }
        return new ItemStack(ItemBridge.upgradeVariant(mcc$item, mcc$stack.copy()), mcc$item);
    }

    /**
     * The modern stack to draw for this stack. 1.7.10 drew a stack of size 0 like any other (its item and damage), and mods show
     * entries that way (Applied Energistics' craftable terminal entries); the modern stack of size 0 is empty and draws nothing, so
     * such a stack draws as a stack of one.
     */
    public net.minecraft.world.item.ItemStack mcc$displayStack() {
        net.minecraft.world.item.ItemStack modern = mcc$modern();
        if (!modern.isEmpty() || getItem() == null || mcc$count() < 0) return modern;
        net.minecraft.world.item.ItemStack shown = copy().mcc$stack;
        if (shown == net.minecraft.world.item.ItemStack.EMPTY) return modern;
        shown.setCount(1);
        return shown.isEmpty() ? modern : shown;
    }

    public static ItemStack copyItemStack(ItemStack stack) {
        return stack == null ? null : stack.copy();
    }

    public ItemStack splitStack(int amount) {
        net.minecraft.world.item.ItemStack split = mcc$stack.copyWithCount(Math.min(amount, Math.max(mcc$count(), 0)));
        mcc$setCount(mcc$count() - split.getCount());
        return new ItemStack(split, mcc$item);
    }

    public boolean isItemEqual(ItemStack other) {
        return other != null && mcc$item == other.mcc$item && getItemDamage() == other.getItemDamage();
    }

    public boolean isItemStackEqual(ItemStack other) {
        return other != null && mcc$count() == other.mcc$count() && isItemEqual(other) && areItemStackTagsEqual(this, other);
    }

    public static boolean areItemStacksEqual(ItemStack a, ItemStack b) {
        return a == null && b == null || a != null && b != null && a.isItemStackEqual(b);
    }

    public static boolean areItemStackTagsEqual(ItemStack a, ItemStack b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        if (!mcc$sameVariant(a, b)) return false;
        CustomData x = a.mcc$stack.get(DataComponents.CUSTOM_DATA);
        CustomData y = b.mcc$stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag tx = x == null ? null : x.copyTag();
        CompoundTag ty = y == null ? null : y.copyTag();
        if (!java.util.Objects.equals(org.kylepitcock.legacyconnector.v1_7_10.bridge.ComponentCarrier.extra(a.mcc$stack),
                org.kylepitcock.legacyconnector.v1_7_10.bridge.ComponentCarrier.extra(b.mcc$stack))) return false;
        return tx == null ? ty == null || ty.isEmpty() : tx.equals(ty) || tx.isEmpty() && ty == null;
    }

    /**
     * Whether two stacks of the same item and metadata may merge: a deepslate ore reads as the ore's own item to legacy code (recipes
     * accept it), but it must not stack onto the stone one, which would turn it into that. Asked wherever stacks are compared for
     * merging, with the tags.
     */
    public static boolean mcc$sameVariant(ItemStack a, ItemStack b) {
        var x = a.mcc$stack.getItem();
        var y = b.mcc$stack.getItem();
        return x == y || a.mcc$stack.isEmpty() || b.mcc$stack.isEmpty() || mcc$deepslateOre(x) == mcc$deepslateOre(y)
                || a.mcc$item != b.mcc$item || a.getItemDamage() != b.getItemDamage()
                || org.kylepitcock.legacyconnector.core.flatten.RecipeCallers.matching();
    }

    private static boolean mcc$deepslateOre(net.minecraft.world.item.Item item) {
        return item instanceof org.kylepitcock.legacyconnector.v1_7_10.adapter.TwinOreItem1710
                || org.kylepitcock.legacyconnector.core.flatten.VanillaFlattening.stoneOreItem(item) != null;
    }

    public boolean canItemHarvestBlock(Block block) {
        return mcc$item != null && mcc$item.canHarvestBlock(block, this);
    }

    @Override
    public String toString() {
        return mcc$count() + "x" + (mcc$item == null ? "null" : mcc$item.getUnlocalizedName()) + "@" + getItemDamage();
    }

    public boolean hasEffect(int pass) {
        return mcc$item != null && mcc$item.hasEffect(this, pass);
    }

    /** 1.4.7: the damage the stack deals to the entity (the item's attack damage modifiers, added up). */
    public int getDamageVsEntity(legacyconnector.v1_7_10.net.minecraft.entity.Entity entity) {
        int damage = 0;
        for (Object modifier : getAttributeModifiers().get(legacyconnector.v1_7_10.net.minecraft.entity.SharedMonsterAttributes.attackDamage.getAttributeUnlocalizedName())) {
            if (modifier instanceof legacyconnector.v1_7_10.net.minecraft.entity.ai.attributes.AttributeModifier m && m.getOperation() == 0) damage += (int) m.getAmount();
        }
        return damage;
    }

    public com.google.common.collect.Multimap getAttributeModifiers() {
        return mcc$item == null ? com.google.common.collect.HashMultimap.create() : mcc$item.getAttributeModifiers(this);
    }

    public legacyconnector.v1_7_10.net.minecraft.util.IChatComponent func_151000_E() {
        return new legacyconnector.v1_7_10.net.minecraft.util.ChatComponentText(getDisplayName());
    }

    public void onBlockDestroyed(legacyconnector.v1_7_10.net.minecraft.world.World world, legacyconnector.v1_7_10.net.minecraft.block.Block block, int x, int y, int z,
            legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player) {
        if (mcc$item != null) mcc$item.onBlockDestroyed(this, world, block, x, y, z, player);
    }

    /** {@code field_82843_f}: the frame this stack is shown in (legacy frames that have no modern entity). */
    private legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItemFrame itemFrame;

    /** Whether the stack is shown in an item frame (map renderers draw a framed map differently). */
    public boolean isOnItemFrame() {
        return itemFrame != null || mcc$stack.isFramed();
    }

    /** Records the frame the stack is shown in (the modern stack's entity representation when the frame is a real entity). */
    public void setItemFrame(legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItemFrame frame) {
        this.itemFrame = frame;
        if (frame == null) {
            if (mcc$stack.isFramed()) mcc$stack.setEntityRepresentation(null);
        } else if (frame.mcc$entity instanceof net.minecraft.world.entity.decoration.ItemFrame modern) {
            mcc$stack.setEntityRepresentation(modern);
        }
    }

    public legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItemFrame getItemFrame() {
        if (itemFrame != null) return itemFrame;
        var frame = mcc$stack.getFrame();
        return frame == null ? null : org.kylepitcock.legacyconnector.v1_7_10.bridge.EntityBridge.wrap(frame) instanceof legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItemFrame f ? f : null;
    }
}
