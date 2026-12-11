package org.kylepitcock.legacyconnector.v1_20_1.migrate;

/**
 * 1.20.1's {@code ResourceLocation.Dummy}: the always-null parameter that told its unchecked constructor apart. Subclasses declare
 * constructors with it in their own signatures, so the type has to exist.
 */
public final class ResourceLocationDummy {
    private ResourceLocationDummy() {}
}
