# Thaumcraft 6 addon API for Thaumaturge

This optional NeoForge mod exposes the TC6 6.1.BETA26 public classes to translated Forge 1.12.2 addons. It privately packages those classes from the user's own Legacy Connector translation of TC6. Thaumaturge 1.1 supplies the modern gameplay implementation. Keep the original Thaumcraft game jar in a separate reference instance.

Build with Java 21 from the repository root.

```sh
./gradlew -p examples/thaumaturge-tc6-api build \
  -PtranslatedTc6=/path/to/reference/.legacyconnector/cache/Thaumcraft-converted.jar \
  -PlegacyRuntime=/path/to/native/.legacyconnector/cache/legacyconnector-runtime.jar \
  -PthaumaturgeJar=/path/to/native/mods/thaumaturge.jar
```

Place the locally produced jar in the test profile’s top-level mods folder together with Thaumaturge and Legacy Connector. Use the converted unsplit TC6 cache jar as the donor. Rebuild when its translation changes.

The provider queries Thaumaturge’s item aspect index, aura, warp, research and seal-item APIs. The older mutable aspect lists and named aspect singletons retain their original binary contracts. The biome helper reads Thaumaturge’s biome aura data map and preserves the legacy addon’s blacklist flags. Persisting those flags across modern world generation, registering native seal behavior and executing old golem tasks still need implementation. Native Thaumaturge includes cursor-based inventory scanning with its thaumometer.

A private build contains the upstream API and only the selected original helper classes that add-on bytecode still directly references when Thaumaturge has no equivalent, such as TC6's `DustTriggerMultiblock`. The replaced Thaumcraft game entrypoint and mixins stay out. No generated jar or upstream class belongs in this repository.
