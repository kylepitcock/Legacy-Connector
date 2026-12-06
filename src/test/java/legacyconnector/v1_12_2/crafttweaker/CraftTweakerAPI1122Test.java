package legacyconnector.v1_12_2.crafttweaker;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CraftTweakerAPI1122Test {
    @Test
    void unsupportedLegacyClassRegistrationIsLoggedAndSkippedWithoutThrowing() {
        CraftTweakerAPI.registerClass(String.class);
    }

    @Test
    void scriptPositionUsesTheFirstZenScriptFrame() {
        var stack = new StackTraceElement[] {
                new StackTraceElement("example.Script", "run", "pack.zs", 17),
                new StackTraceElement("example.Native", "run", "Native.java", 4)
        };

        assertEquals("pack.zs:17", CraftTweakerAPI.getScriptFileAndLine(stack));
    }

    @Test
    void scriptPositionHasTheNonNullCt4FallbackOutsideZenScript() {
        assertEquals("<?>", CraftTweakerAPI.getScriptFileAndLine(new StackTraceElement[] {
                new StackTraceElement("example.Native", "run", "Native.java", 4)
        }));
        assertEquals("<?>", CraftTweakerAPI.getScriptFileAndLine(null));
    }
}
