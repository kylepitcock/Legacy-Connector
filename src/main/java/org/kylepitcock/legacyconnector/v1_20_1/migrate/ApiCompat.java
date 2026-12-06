package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import com.mojang.serialization.DataResult;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Small 1.20.1 calls that 1.21.1 changed the shape of (registry-aware NBT, {@code NbtIo} taking {@code Path}s and an accounter, hooks that moved between NeoForge
 * classes), as static helpers the loader redirects to ({@code mc-calls.tsv}). Everything keeps the 1.20.1 meaning; where 1.21.1 needs a registry access it
 * comes from {@link MigrateContext}.
 */
public final class ApiCompat {
    private ApiCompat() {}

    // ------------------------------------------------------------------ NBT

    /** The same call typed as the extension interface the Forge method was declared on. */
    public static CompoundTag serializeNBT(net.neoforged.neoforge.common.extensions.IItemStackExtension stack) {
        return serializeNBT((ItemStack) stack);
    }

    /** {@code ItemStack.serializeNBT()} (Forge's {@code IForgeItemStack}): the 1.20.1 {@code save(new CompoundTag())}. */
    public static CompoundTag serializeNBT(ItemStack stack) {
        return ItemStackNbt.save(stack, new CompoundTag());
    }

    /** {@code BlockEntity.saveWithoutMetadata()}: the registry access of the block entity's level, else the running game's. */
    public static CompoundTag saveWithoutMetadata(BlockEntity be) {
        return be.saveWithoutMetadata(provider(be));
    }

    private static net.minecraft.core.HolderLookup.Provider provider(BlockEntity be) {
        Level level = be.getLevel();
        return level != null ? level.registryAccess() : MigrateContext.provider();
    }

    /** {@code DataResult.getOrThrow(boolean allowPartial, Consumer<String> onError)}. */
    public static Object getOrThrow(DataResult<?> result, boolean allowPartial, Consumer<String> onError) {
        if (allowPartial) {
            var partial = result.resultOrPartial(onError);
            return partial.orElseThrow(() -> new IllegalStateException("No result"));
        }
        return result.getOrThrow(message -> {
            onError.accept(message);
            return new IllegalStateException(message);
        });
    }

    public static CompoundTag readCompressed(InputStream in) throws IOException {
        return NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
    }

    public static CompoundTag readCompressed(File file) throws IOException {
        return NbtIo.readCompressed(file.toPath(), NbtAccounter.unlimitedHeap());
    }

    public static void writeCompressed(CompoundTag tag, File file) throws IOException {
        NbtIo.writeCompressed(tag, file.toPath());
    }

    public static CompoundTag read(File file) throws IOException {
        return NbtIo.read(file.toPath());
    }

    public static void write(CompoundTag tag, File file) throws IOException {
        NbtIo.write(tag, file.toPath());
    }

    // ------------------------------------------------------------------ buffers and fluids

    /** {@code FriendlyByteBuf.writeItemStack(stack, limitedTag)} of Forge: the same wire form as {@code writeItem}. */
    public static FriendlyByteBuf writeItemStack(FriendlyByteBuf buf, ItemStack stack, boolean limitedTag) {
        return MiscCompat.writeItem(buf, stack);
    }

    public static void writeFluidStack(FriendlyByteBuf buf, FluidStack stack) {
        buf.writeNbt((Tag) stack.saveOptional(MigrateContext.provider()));
    }

    public static FluidStack readFluidStack(FriendlyByteBuf buf) {
        CompoundTag tag = buf.readNbt();
        return tag == null ? FluidStack.EMPTY : FluidStack.parseOptional(MigrateContext.provider(), tag);
    }

    /** {@code new FluidStack(FluidStack, int)}. */
    public static FluidStack fluidCopy(FluidStack stack, int amount) {
        return stack.copyWithAmount(amount);
    }

    /** {@code new FluidStack(Fluid, int, CompoundTag)}: the tag becomes the custom data component. */
    public static FluidStack fluidWithTag(Fluid fluid, int amount, CompoundTag tag) {
        FluidStack stack = new FluidStack(fluid, amount);
        if (tag != null && !stack.isEmpty()) stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag.copy()));
        return stack;
    }

    // ------------------------------------------------------------------ blocks and block entities

    /** {@code Block.getLootTable()}: the id (1.21.1 answers a resource key). */
    public static ResourceLocation blockLootTable(Block block) {
        return block.getLootTable().location();
    }

    /** {@code ClientboundBlockEntityDataPacket.create(be, Function<BlockEntity, CompoundTag>)}. */
    @SuppressWarnings("unchecked")
    public static ClientboundBlockEntityDataPacket blockEntityPacket(BlockEntity be, Function<BlockEntity, CompoundTag> writer) {
        return ClientboundBlockEntityDataPacket.create(be, (b, access) -> writer.apply(b));
    }

    /** {@code BlockEntity.invalidateCaps()}: capabilities are queried live now; the cache of NeoForge is told to forget the position. */
    public static void invalidateCaps(BlockEntity be) {
        Level level = be.getLevel();
        if (level != null && !level.isClientSide) be.invalidateCapabilities();
    }

    /** {@code BlockEntity.reviveCaps()}, {@code Entity.invalidateCaps()}, {@code Entity.reviveCaps()}: capabilities have no lifecycle of their own any more. */
    public static void noCapsLifecycle(Object receiver) {}

    // ------------------------------------------------------------------ hooks that moved

    /** Return value of a mod's {@code Item.getBurnTime(stack, type)} override: -1 meant "the vanilla value" in 1.20.1, 1.21.1 throws on it; take the furnace fuel data map's. */
    public static int burnResult(int result, ItemStack stack, RecipeType<?> type) {
        if (result >= 0) return result;
        var fuel = stack.getItemHolder().getData(net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps.FURNACE_FUELS);
        return fuel == null ? 0 : fuel.burnTime();
    }

    /**
     * A mod's read of the private {@code Ingredient.itemStacks} cache (1.20.1 filled it by {@code getItems()}; "if null, call getItems(), then use the field").
     * The field is read as it is, so that branch still runs: CoFH's counted ingredient writes its count into the freshly filled stacks (without it every Thermal
     * machine recipe showed single inputs). A Forge custom ingredient on the layer's stand-in never fills the field: it answers with {@code getItems()}.
     */
    public static ItemStack[] ingredientStacks(net.minecraft.world.item.crafting.Ingredient ingredient) {
        if (ingredient instanceof legacyconnector.v1_20_1.net.minecraftforge.common.crafting.AbstractIngredient) return ingredient.getItems();
        return ingredient.itemStacks;
    }

    public static int getBurnTime(ItemStack stack, RecipeType<?> type) {
        // 1.20.1 items answered -1 for "the vanilla value"; 1.21.1 throws on a negative burn time: such an item takes the furnace fuel data map's value
        if (!stack.isEmpty() && stack.getItem().getBurnTime(stack, type) < 0) {
            var fuel = stack.getItemHolder().getData(net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps.FURNACE_FUELS);
            return net.neoforged.neoforge.event.EventHooks.getItemBurnTime(stack, fuel == null ? 0 : fuel.burnTime(), type);
        }
        return stack.getBurnTime(type);
    }

    public static boolean onCropsGrowPre(Level level, BlockPos pos, BlockState state, boolean def) {
        return CommonHooks.canCropGrow(level, pos, state, def);
    }

    public static void onCropsGrowPost(Level level, BlockPos pos, BlockState state) {
        CommonHooks.fireCropGrowPost(level, pos, state);
    }

    /** {@code ForgeHooks.onBlockBreakEvent}: the experience to drop (always 0: it is a separate event now), or -1 when an event handler cancelled the break. */
    public static int onBlockBreakEvent(Level level, GameType mode, ServerPlayer player, BlockPos pos) {
        BlockEvent.BreakEvent event = CommonHooks.fireBlockBreak(level, mode, player, pos, level.getBlockState(pos));
        return event.isCanceled() ? -1 : 0;
    }

    public static boolean isCorrectToolForDrops(BlockState state, Player player) {
        return player.hasCorrectToolForDrops(state);
    }

    public static net.neoforged.neoforge.event.entity.player.CriticalHitEvent getCriticalHit(Player player, Entity target, boolean vanillaCritical, float damageModifier) {
        return CommonHooks.fireCriticalHit(player, target, vanillaCritical, damageModifier);
    }

    public static PlayerInteractEvent.LeftClickBlock onLeftClickBlock(Player player, BlockPos pos, net.minecraft.core.Direction face) {
        return CommonHooks.onLeftClickBlock(player, pos, face, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK);
    }

    /** The looting level argument went away from the event ({@code onLivingDrops} reads it from the damage source). */
    public static boolean onLivingDrops(LivingEntity entity, DamageSource source, Collection<ItemEntity> drops, int lootingLevel, boolean recentlyHit) {
        return CommonHooks.onLivingDrops(entity, source, drops, recentlyHit);
    }

    // ------------------------------------------------------------------ particles, trees, teleporting

    /** {@code TorchBlock(props, ParticleOptions)}: 1.21.1 takes the simple particle type (anything else burns with flames). */
    public static net.minecraft.core.particles.SimpleParticleType simpleParticle(net.minecraft.core.particles.ParticleOptions options) {
        return options instanceof net.minecraft.core.particles.SimpleParticleType s ? s : net.minecraft.core.particles.ParticleTypes.FLAME;
    }

    /**
     * Replaces the removed 1.20.1 ParticleOptions.Deserializer with the
     * 1.21.1 particle codec APIs. Palladium's ParticleAbility still calls
     * getDeserializer().fromCommand() every client tick, so this cannot be a
     * null stand-in even though Minecraft itself no longer stores a
     * deserializer on ParticleType.
     */
    @SuppressWarnings("unchecked")
    public static <T extends net.minecraft.core.particles.ParticleOptions>
            LegacyParticleDeserializer<T> noDeserializer(net.minecraft.core.particles.ParticleType<T> type) {
        return new LegacyParticleDeserializer<>() {
            @Override
            public T fromCommand(net.minecraft.core.particles.ParticleType<T> ignored,
                    com.mojang.brigadier.StringReader reader)
                    throws com.mojang.brigadier.exceptions.CommandSyntaxException {
                // SimpleParticleType's legacy deserializer returned the type
                // unchanged and consumed no extra options.
                if (type instanceof net.minecraft.core.particles.SimpleParticleType simple) {
                    return (T) simple;
                }

                // The 1.21.1 ParticleArgument parser uses the particle registry
                // plus each ParticleType's codec, replacing the removed
                // ParticleOptions.Deserializer#fromCommand implementation.
                net.minecraft.resources.ResourceLocation id =
                        net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(type);
                if (id == null) {
                    throw net.minecraft.commands.arguments.ParticleArgument.ERROR_UNKNOWN_PARTICLE
                            .createWithContext(reader, type);
                }

                String options = reader.getRemaining();
                String command = id.toString();
                if (options != null && !options.isBlank()) {
                    command += " " + options.trim();
                }
                net.minecraft.core.particles.ParticleOptions parsed =
                        net.minecraft.commands.arguments.ParticleArgument.readParticle(
                                new com.mojang.brigadier.StringReader(command), MigrateContext.provider());
                if (parsed.getType() != type) {
                    throw net.minecraft.commands.arguments.ParticleArgument.ERROR_UNKNOWN_PARTICLE
                            .createWithContext(reader, id);
                }
                return (T) parsed;
            }

            @Override
            public T fromNetwork(net.minecraft.core.particles.ParticleType<T> ignored,
                    net.minecraft.network.FriendlyByteBuf buffer) {
                // SimpleParticleType has no payload in the legacy protocol.
                if (type instanceof net.minecraft.core.particles.SimpleParticleType simple) {
                    return (T) simple;
                }

                // Registry-aware particle codecs require the context carried
                // by the 1.21.1 RegistryFriendlyByteBuf.
                net.minecraft.network.RegistryFriendlyByteBuf registryBuffer =
                        buffer instanceof net.minecraft.network.RegistryFriendlyByteBuf existing
                                ? existing
                                : new net.minecraft.network.RegistryFriendlyByteBuf(
                                        buffer,
                                        MigrateContext.registries(),
                                        net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
                return type.streamCodec().decode(registryBuffer);
            }
        };
    }

    /** A {@code ParticleType.codec()} of the old shape (a plain codec) as the registry-aware stream codec the type needs on the wire. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static net.minecraft.network.codec.StreamCodec particleStreamCodec(com.mojang.serialization.Codec codec) {
        return net.minecraft.network.codec.ByteBufCodecs.fromCodecWithRegistries(codec);
    }

    /** The legacy grower behind each {@code TreeGrower} made for a sapling: asked for its feature when the tree grows (see {@code TreeGrowerLegacyMixin}). */
    private static final java.util.Map<net.minecraft.world.level.block.grower.TreeGrower, LegacyTreeGrower> LEGACY_GROWERS = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** {@code new SaplingBlock(AbstractTreeGrower, props)}: a {@code TreeGrower} that asks the old grower for its feature key when a tree grows. */
    public static net.minecraft.world.level.block.grower.TreeGrower saplingGrower(LegacyTreeGrower grower) {
        net.minecraft.world.level.block.grower.TreeGrower made = new net.minecraft.world.level.block.grower.TreeGrower(
                "legacy_" + grower.getClass().getName().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_]", "_"), java.util.Optional.empty(), java.util.Optional.empty(),
                java.util.Optional.empty());
        LEGACY_GROWERS.put(made, grower);
        return made;
    }

    /** Called by the mixin of {@code TreeGrower.getConfiguredFeature}: true when the grower is a legacy one and the answer is set. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static boolean legacyGrowerFeature(net.minecraft.world.level.block.grower.TreeGrower grower, net.minecraft.util.RandomSource random, boolean flowers,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable cir) {
        LegacyTreeGrower legacy = LEGACY_GROWERS.get(grower);
        if (legacy == null) return false;
        try {
            cir.setReturnValue(legacy.getConfiguredFeature(random, flowers));
        } catch (RuntimeException e) {
            cir.setReturnValue(null); // a grower that needs a level to answer: no tree
        }
        return true;
    }

    /** {@code Entity.changeDimension(level, teleporter)}: the teleporter may reposition; the default moves the entity to the same position in the other level. */
    public static Entity changeDimension(Entity entity, net.minecraft.server.level.ServerLevel level, legacyconnector.v1_20_1.net.minecraftforge.common.util.ITeleporter teleporter) {
        net.minecraft.world.level.portal.DimensionTransition transition = new net.minecraft.world.level.portal.DimensionTransition(level, entity.position(), entity.getDeltaMovement(),
                entity.getYRot(), entity.getXRot(), net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING);
        if (teleporter == null || !(entity.level() instanceof net.minecraft.server.level.ServerLevel current)) return entity.changeDimension(transition);
        return teleporter.placeEntity(entity, current, level, entity.getYRot(), repositioned -> entity.changeDimension(transition));
    }

    // ------------------------------------------------------------------ parameters that came or went

    public static double zero(double ignored) {
        return 0.0;
    }

    public static float tickRate(float ignored) {
        return 20.0f;
    }

    /** The helpers below produce a parameter 1.21.1 added (null); the loader names them by the type of the old argument they are given. */
    public static Player noPlayer(net.minecraft.world.level.LevelAccessor ignored) {
        return null;
    }

    public static Player noPlayer(net.minecraft.world.level.BlockGetter ignored) {
        return null;
    }

    public static ItemStack noWeapon(ItemStack ignored) {
        return null;
    }

    public static boolean levelIsClient(net.minecraft.world.level.LevelReader level) {
        return level.isClientSide();
    }

    /** {@code Block.getCloneItemStack(BlockGetter, pos, state)}: 1.21.1 asks a {@code LevelReader}; a plain getter that is not one answers empty. */
    public static ItemStack cloneItemStack(Block block, net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        return level instanceof net.minecraft.world.level.LevelReader reader ? block.getCloneItemStack(reader, pos, state) : ItemStack.EMPTY;
    }

    /** {@code SpawnEggItem.getType(CompoundTag)}: the {@code EntityTag.id} of the old stack tag. */
    public static net.minecraft.world.entity.EntityType<?> spawnEggType(net.minecraft.world.item.SpawnEggItem egg, CompoundTag tag) {
        if (tag != null && tag.contains("EntityTag", Tag.TAG_COMPOUND)) {
            CompoundTag entity = tag.getCompound("EntityTag");
            if (entity.contains("id", Tag.TAG_STRING)) return net.minecraft.world.entity.EntityType.byString(entity.getString("id")).orElse(null);
        }
        return egg.getType(new ItemStack(egg));
    }

    /** {@code LiquidBlock.getFluid()}. */
    public static net.minecraft.world.level.material.FlowingFluid liquidFluid(net.minecraft.world.level.block.LiquidBlock block) {
        return block.fluid;
    }

    /** {@code ItemStack.getEnchantmentTags()}: the {@code Enchantments} list of the 1.20.1 stack tag. */
    public static net.minecraft.nbt.ListTag enchantmentTags(ItemStack stack) {
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        for (var e : stack.getEnchantments().entrySet()) {
            CompoundTag tag = new CompoundTag();
            e.getKey().unwrapKey().ifPresent(k -> tag.putString("id", k.location().toString()));
            tag.putShort("lvl", (short) e.getIntValue());
            list.add(tag);
        }
        return list;
    }

    /** {@code FoodProperties.Builder.meat()}: dogs eat what a tag says now; the flag is gone. */
    public static net.minecraft.world.food.FoodProperties.Builder foodMeat(net.minecraft.world.food.FoodProperties.Builder builder) {
        return builder;
    }

    public static double blockReach(Player player) {
        return player.blockInteractionRange();
    }

    public static double entityReach(Player player) {
        return player.entityInteractionRange();
    }

    /** {@code BuildCreativeModeTabContentsEvent.accept(Supplier<? extends ItemLike>)}. */
    public static void tabAccept(net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent event, java.util.function.Supplier<? extends net.minecraft.world.level.ItemLike> item) {
        event.accept(item.get());
    }

    public static void tabAccept(net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent event, java.util.function.Supplier<? extends net.minecraft.world.level.ItemLike> item,
                                 net.minecraft.world.item.CreativeModeTab.TabVisibility visibility) {
        event.accept(new ItemStack(item.get()), visibility);
    }

    /** The old pure armor calculation has neither the victim nor the weapon's enchantment context. */
    public static float damageAfterAbsorb(float damage, float armor, float toughness) {
        float reduction = Mth.clamp(armor - damage / (2.0F + toughness / 4.0F), armor * 0.2F, 20.0F);
        return damage * (1.0F - reduction / 25.0F);
    }

    /** Legacy protection queries can run on the client with only the item stacks and damage source. */
    public static int damageProtection(Iterable<ItemStack> items, DamageSource source) {
        int protection = 0;
        boolean vanillaApplies = !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        for (ItemStack stack : items) {
            if (stack.isEmpty()) continue;
            for (var entry : stack.getEnchantments().entrySet()) {
                var key = entry.getKey().unwrapKey().orElse(null);
                if (key == null) continue;
                var legacy = LegacyEnchantments.REGISTRY.get(key.location());
                int level = entry.getIntValue();
                if (legacy != null) protection += legacy.getDamageProtection(level, source);
                else if (vanillaApplies) {
                    if (key.equals(Enchantments.PROTECTION)) protection += level;
                    else if (key.equals(Enchantments.FIRE_PROTECTION) && source.is(DamageTypeTags.IS_FIRE)
                            || key.equals(Enchantments.BLAST_PROTECTION) && source.is(DamageTypeTags.IS_EXPLOSION)
                            || key.equals(Enchantments.PROJECTILE_PROTECTION) && source.is(DamageTypeTags.IS_PROJECTILE)) protection += 2 * level;
                    else if (key.equals(Enchantments.FEATHER_FALLING) && source.is(DamageTypeTags.IS_FALL)) protection += 3 * level;
                }
            }
        }
        return protection;
    }

    /** {@code EnchantmentHelper.getDamageBonus(stack, mobType)}: sharpness, smite and bane of arthropods as 1.20.1 computed them. */
    public static float damageBonus(ItemStack stack, LegacyMobType type) {
        net.minecraft.core.HolderLookup.Provider provider = MigrateContext.provider();
        var enchantments = provider.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        float bonus = 0.0f;
        int sharp = stack.getEnchantments().getLevel(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS));
        if (sharp > 0) bonus += 1.0f + Math.max(0, sharp - 1) * 0.5f;
        if (type == LegacyMobType.UNDEAD) {
            bonus += stack.getEnchantments().getLevel(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SMITE)) * 2.5f;
        } else if (type == LegacyMobType.ARTHROPOD) {
            bonus += stack.getEnchantments().getLevel(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.BANE_OF_ARTHROPODS)) * 2.5f;
        }
        return bonus;
    }

    /** {@code EnchantmentHelper.doPostDamageEffects(attacker, target)}: the post attack effects of the attacker's gear. */
    public static void doPostDamageEffects(LivingEntity attacker, Entity target) {
        if (attacker.level() instanceof net.minecraft.server.level.ServerLevel level) {
            DamageSource source = attacker instanceof Player p ? attacker.damageSources().playerAttack(p) : attacker.damageSources().mobAttack(attacker);
            net.minecraft.world.item.enchantment.EnchantmentHelper.doPostAttackEffects(level, target, source);
        }
    }

    /** {@code EnchantmentHelper.doPostHurtEffects(victim, attacker)}: thorns and friends run inside {@code hurt} in 1.21.1. */
    public static void doPostHurtEffects(LivingEntity victim, Entity attacker) {}
}
