package legacyconnector.v1_20_1;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import legacyconnector.v1_20_1.net.minecraftforge.common.capabilities.Capability;
import legacyconnector.v1_20_1.net.minecraftforge.common.capabilities.CapabilityDispatcher;
import legacyconnector.v1_20_1.net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.items.IItemHandler;
import legacyconnector.v1_20_1.net.minecraftforge.common.capabilities.ICapabilityProvider;
import legacyconnector.v1_20_1.net.minecraftforge.common.util.LazyOptional;
import legacyconnector.v1_20_1.net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.BaseCapability;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.EntityCapability;
import net.neoforged.neoforge.capabilities.ItemCapability;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Forge 1.20.1's {@code getCapability(cap, side)} on block entities, entities and stacks, over NeoForge 1.21.1. The translator redirects every such call
 * here ({@code forge-call-rewrites.tsv}):
 * <ul>
 *   <li>a legacy class that declares {@code getCapability} implements the facade {@link ICapabilityProvider} (added by the translator) and answers itself;</li>
 *   <li>providers attached through {@link AttachCapabilitiesEvent} are asked next;</li>
 *   <li>for the capabilities NeoForge has counterparts of (items, fluids, energy) the NeoForge lookup is the last resort, so other mods' handlers are reached.</li>
 * </ul>
 * In the other direction {@code Forge1201Runtime} registers NeoForge providers for every legacy block entity type that call back into the legacy
 * {@code getCapability}, so NeoForge-side code (hoppers, pipes of other mods) sees legacy containers.
 */
public final class Caps1201 {
    private Caps1201() {
    }

    /** The providers attached to an object, with the dispatcher that saves the serializable ones (null without any). */
    private static final class Attached {
        final List<ICapabilityProvider> providers = new java.util.concurrent.CopyOnWriteArrayList<>();
        CapabilityDispatcher saved;
    }

    /**
     * Implemented (by mixins) by entities, block entities, chunks and stacks: they carry their providers themselves. A provider usually refers back to
     * its object, so a map keyed weakly by the object kept every one of them alive for the rest of the session.
     */
    public interface Holder1201 {
        Object legacyconnector$caps();

        void legacyconnector$caps(Object caps);
    }

    /** Providers of the other objects (levels), by identity. */
    private static final Map<Object, Attached> ATTACHED = new com.google.common.collect.MapMaker().weakKeys().makeMap();

    private static Attached state(Object object) {
        return object instanceof Holder1201 h ? (Attached) h.legacyconnector$caps() : ATTACHED.get(object);
    }

    /** {@code obj.getCapability(cap, side)}. */
    public static <T> LazyOptional<T> getCapability(Object recv, Capability<T> cap, Direction side) {
        if (recv instanceof ICapabilityProvider p) return p.getCapability(cap, side);
        return nativeGet(recv, cap, side, true);
    }

    /**
     * {@code obj.getCapability(cap)}. A provider is asked through its own one-argument method: a mod may put its logic there and make the sided form
     * delegate to it (Iron's Spells {@code PlayerMagicProvider}); going through the sided form from here recursed until the stack overflowed.
     */
    public static <T> LazyOptional<T> getCapability(Object recv, Capability<T> cap) {
        if (recv instanceof ICapabilityProvider p) return p.getCapability(cap);
        return nativeGet(recv, cap, null, true);
    }

    /** {@code super.getCapability(cap, side)} of a legacy class whose parent is a Minecraft class: what the base object offers by itself. */
    public static <T> LazyOptional<T> superGetCapability(Object recv, Capability<T> cap, Direction side) {
        return nativeGet(recv, cap, side, false);
    }

    public static <T> LazyOptional<T> superGetCapability(Object recv, Capability<T> cap) {
        return superGetCapability(recv, cap, null);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <T> LazyOptional<T> nativeGet(Object recv, Capability<T> cap, Direction side, boolean askNeoForge) {
        List<ICapabilityProvider> attached = attached(recv);
        if (attached != null) {
            for (ICapabilityProvider p : attached) {
                LazyOptional<T> lo = p.getCapability(cap, side);
                if (lo.isPresent()) return lo;
            }
        }
        if (!askNeoForge) return LazyOptional.empty();
        Object instance = null;
        if (recv instanceof BlockEntity be && cap.mcc$block != null && be.getLevel() != null) {
            BlockCapability c = cap.mcc$block;
            instance = c.getCapability(be.getLevel(), be.getBlockPos(), be.getBlockState(), be, context(c, side));
        } else if (recv instanceof Entity e && cap.mcc$entity != null) {
            EntityCapability c = cap.mcc$entity;
            instance = c.getCapability(e, context(c, side));
        } else if (recv instanceof ItemStack stack && cap.mcc$item != null) {
            ItemCapability c = cap.mcc$item;
            instance = c.getCapability(stack, context(c, side));
        }
        return LazyOptional.ofNullable((T) instance);
    }

    private static Object context(BaseCapability<?, ?> c, Direction side) {
        return c.contextClass() == Direction.class ? side : null;
    }

    // ---- attaching --------------------------------------------------------------------------------------------------------

    /** The providers of an object, attaching them on the first query (Forge did it when the object was created; stacks and block entities are too many to hook). */
    private static List<ICapabilityProvider> attached(Object recv) {
        if (recv == null || recv instanceof ItemStack stack && stack.isEmpty()) return null;
        Attached a = state(recv);
        if (a == null) {
            attach(recv);
            a = state(recv);
        }
        return a == null ? null : a.providers;
    }

    /**
     * Fires Forge's {@code AttachCapabilitiesEvent} for an object once and remembers the providers the listeners added. For a stack the item's own
     * {@code initCapabilities} comes first. Handlers that declare their object type (the generic argument of the event) only see matching objects: the
     * translator puts an {@code instanceof} guard at the head of such handlers, {@code ForgeApi1201.busAddGenericListener} filters the rest.
     */
    public static <T> void attach(T object) {
        if (state(object) != null) return;
        Attached attached = new Attached();
        List<ICapabilityProvider> providers = attached.providers;
        // before the event: a handler asking for a capability of the object must not attach again
        if (object instanceof Holder1201 h) h.legacyconnector$caps(attached);
        else ATTACHED.put(object, attached);
        if (object instanceof ItemStack stack && stack.getItem() instanceof InitCapabilities1201 init) {
            Object made = init.initCapabilities(stack, null); // typed Object: no cast, see asProvider
            if (made != null) providers.add(asProvider(made));
        }
        AttachCapabilitiesEvent<T> event = new AttachCapabilitiesEvent<>(object);
        try {
            NeoForge.EVENT_BUS.post(event);
        } catch (RuntimeException | LinkageError e) {
            if (!warned) {
                warned = true;
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Forge1201").warn("An AttachCapabilitiesEvent handler failed for {}: {}", object.getClass().getName(), e.toString());
            }
        }
        providers.addAll(event.getCapabilities().values());
        CapabilityDispatcher saved = new CapabilityDispatcher(event.getCapabilities(), List.of());
        if (saved.hasWriters()) attached.saved = saved;
    }

    /**
     * What a mod handed over as a capability provider. Forge's handler templates ({@code FluidHandlerItemStack} and friends) were providers of themselves;
     * the NeoForge classes they translate to are only the handler, so a mod that returns one (or a subclass) from {@code initCapabilities} hands over an
     * object without the interface (Mana and Artifice's fluid jug crashed the game when drawn). Such a handler answers the capabilities of its type.
     */
    public static ICapabilityProvider asProvider(Object made) {
        if (made == null || made instanceof ICapabilityProvider) return (ICapabilityProvider) made;
        return new HandlerProvider(made);
    }

    private record HandlerProvider(Object made) implements ICapabilityProvider {
        @Override
        @SuppressWarnings("unchecked")
        public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
            boolean answers = cap == (Object) ForgeCapabilities.FLUID_HANDLER && made instanceof IFluidHandler
                    || cap == (Object) ForgeCapabilities.FLUID_HANDLER_ITEM && made instanceof IFluidHandlerItem
                    || cap == (Object) ForgeCapabilities.ITEM_HANDLER && made instanceof IItemHandler
                    || cap == (Object) ForgeCapabilities.ENERGY && made instanceof IEnergyStorage;
            return answers ? LazyOptional.of(() -> (T) made) : LazyOptional.empty();
        }
    }

    /** The serializable providers attached to an object, by their ids (what Forge saved as {@code ForgeCaps}), or null. */
    static CapabilityDispatcher saved(Object object) {
        Attached a = state(object);
        return a == null ? null : a.saved;
    }

    private static boolean warned;

    /** Implemented (by the translator) by every item class that declares Forge's {@code initCapabilities(stack, nbt)}. */
    public interface InitCapabilities1201 {
        ICapabilityProvider initCapabilities(ItemStack stack, net.minecraft.nbt.CompoundTag nbt);
    }

    /** The provider an item's {@code initCapabilities} made for a stack (for the NeoForge-side bridge), or null. */
    public static ICapabilityProvider itemProvider(ItemStack stack) {
        List<ICapabilityProvider> list = attached(stack);
        if (list == null || list.isEmpty()) return null;
        return new ICapabilityProvider() {
            @Override
            public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
                for (ICapabilityProvider p : list) {
                    LazyOptional<T> lo = p.getCapability(cap, side);
                    if (lo.isPresent()) return lo;
                }
                return LazyOptional.empty();
            }
        };
    }
}
