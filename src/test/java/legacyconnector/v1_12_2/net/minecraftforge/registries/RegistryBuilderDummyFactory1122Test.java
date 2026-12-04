package legacyconnector.v1_12_2.net.minecraftforge.registries;

import java.util.concurrent.atomic.AtomicReference;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RegistryBuilderDummyFactory1122Test {
    private static class Entry extends IForgeRegistryEntry.Impl<Entry> {}

    @Test void exposesConfiguredFactoryBeforeCreateCallback() throws Exception {
        var expected = new Entry().setRegistryName(new ResourceLocation("test:missing"));
        IForgeRegistry.DummyFactory<Entry> factory = name -> expected;
        AtomicReference<Object> duringCreate = new AtomicReference<>();
        var field = ForgeRegistry.class.getDeclaredField("dummyFactory");
        assertTrue(java.lang.reflect.Modifier.isFinal(field.getModifiers()));
        field.setAccessible(true);
        var builder = new RegistryBuilder<Entry>()
                .setName(new ResourceLocation("test:factory_reg"))
                .setType(Entry.class)
                .set(factory)
                .add((IForgeRegistry.CreateCallback<Entry>) (registry, stage) -> {
                    try { duringCreate.set(field.get(registry)); }
                    catch (IllegalAccessException e) { throw new AssertionError(e); }
                });
        var created = builder.create();
        assertSame(factory, duringCreate.get());
        assertSame(factory, field.get(created));
        assertSame(expected, factory.createDummy(new ResourceLocation("test:missing")));
    }
}
