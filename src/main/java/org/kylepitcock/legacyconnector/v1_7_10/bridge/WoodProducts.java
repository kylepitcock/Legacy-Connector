package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import java.util.Locale;
import java.util.regex.Pattern;

/** Names of things made from logs, which are not logs. */
final class WoodProducts {
    private static final Pattern NAME = Pattern.compile("plank|fence|stair|slab|door");

    private WoodProducts() {}

    static boolean named(String name) {
        return name != null && NAME.matcher(name.toLowerCase(Locale.ROOT)).find();
    }
}
