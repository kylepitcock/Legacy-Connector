package legacyconnector.v1_12_2.crafttweaker;

import org.apache.logging.log4j.Logger;

public final class CraftTweakerAPI {
    private CraftTweakerAPI() {}

    private record NativeAction(IAction original) implements com.blamejared.crafttweaker.api.action.base.IAction {
        @Override public void apply() { original.apply(); }
        @Override public String describe() { return original.describe(); }
        @Override public String systemName() { return "LegacyConnector"; }

        @Override
        public boolean validate(Logger logger) {
            if (original.validate()) return true;
            logger.error("Action could not be applied: {}", original.describeInvalid());
            return false;
        }
    }

    public static void apply(IAction original) {
        NativeAction action = new NativeAction(original);
        try {
            com.blamejared.crafttweaker.api.CraftTweakerAPI.apply(action);
            return;
        } catch (UnsupportedOperationException error) {
            // CT 21 refuses actions outside a script run. In 1.12 add-ons also applied them
            // from Forge lifecycle callbacks, where the operation was synchronous.
            if (!"Unable to apply an action outside of a script run".equals(error.getMessage())) throw error;
        }
        Logger logger = action.logger();
        if (!action.validate(logger)) return;
        String description = action.describe();
        if (description != null && !description.isEmpty()) logger.info(description);
        action.apply();
    }

    public static void logInfo(String message) { logger().info(message); }
    public static void logWarning(String message) { logger().warn(message); }
    public static void logError(String message) { logger().error(message); }
    public static void logError(String message, Throwable error) { logger().error(message, error); }
    public static void logCommand(String message) { logger().info(message); }
    public static void logDefault(String message) { logger().info(message); }

    private static Logger logger() {
        return com.blamejared.crafttweaker.api.CraftTweakerAPI.getLogger("LegacyConnector");
    }

    public static void registerClass(Class<?> scriptClass) {
        throw new UnsupportedOperationException("The 1.12 ZenScript class " + scriptClass.getName()
                + " needs a CraftTweaker 21 script binding");
    }
}
