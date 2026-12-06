package legacyconnector.v1_7_10.minetweaker;

/**
 * MineTweaker 3 bracket handlers parse {@code <...>} script syntax. This layer runs no ZenScript, so the interface only
 * exists to let add-on classes that implement it link; its {@code resolve} method is never called.
 */
public interface IBracketHandler {
}
