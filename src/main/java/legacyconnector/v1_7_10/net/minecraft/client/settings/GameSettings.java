package legacyconnector.v1_7_10.net.minecraft.client.settings;

/**
 * 1.7.10's options. Values are the vanilla defaults; mods read a few (mipmaps, graphics, language). The shim does not
 * write to the modern options.
 */
public class GameSettings {
    public int mipmapLevels = 4;
    public int anisotropicFiltering = 1;
    public boolean fancyGraphics = true;
    /** 0 off, 1 minimum, 2 maximum (an int in 1.7.10). */
    public int ambientOcclusion = 2;
    public int renderDistanceChunks = 8;
    public int particleSetting = 0;
    public float gammaSetting = 0.0F;
    /** Phantom: 1.7.10 third-person camera mode (0 first-person, 1 third-person back, 2 third-person front). */
    @Deprecated
    public int thirdPersonView;

    public static int mcc$get$thirdPersonView(GameSettings s) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) return 0;
        try {
            return Client.thirdPersonView();
        } catch (RuntimeException | LinkageError e) {
            return 0;
        }
    }

    public static void mcc$set$thirdPersonView(GameSettings s, int v) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) return;
        try {
            Client.setThirdPersonView(v);
        } catch (RuntimeException | LinkageError ignored) {
        }
    }

    /** Client-only camera access in its own class so a dedicated server never loads {@code CameraType} while verifying {@link GameSettings}. */
    @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
    private static final class Client {
        static int thirdPersonView() {
            return switch (modern().getCameraType()) {
                case FIRST_PERSON -> 0;
                case THIRD_PERSON_BACK -> 1;
                case THIRD_PERSON_FRONT -> 2;
            };
        }

        static void setThirdPersonView(int v) {
            var type = switch (Math.floorMod(v, 3)) {
                case 1 -> net.minecraft.client.CameraType.THIRD_PERSON_BACK;
                case 2 -> net.minecraft.client.CameraType.THIRD_PERSON_FRONT;
                default -> net.minecraft.client.CameraType.FIRST_PERSON;
            };
            modern().setCameraType(type);
        }
    }

    /** Phantom: mouse sensitivity (0.0-1.0, default 0.5). */
    @Deprecated
    public float mouseSensitivity;

    public static float mcc$get$mouseSensitivity(GameSettings s) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) return 0.5F;
        try {
            return modern().sensitivity().get().floatValue();
        } catch (RuntimeException | LinkageError e) {
            return 0.5F;
        }
    }

    public static void mcc$set$mouseSensitivity(GameSettings s, float v) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) return;
        try {
            modern().sensitivity().set((double) v);
        } catch (RuntimeException | LinkageError ignored) {
        }
    }

    /** Phantom: whether Y-axis mouse look is inverted. */
    @Deprecated
    public boolean invertMouse;

    public static boolean mcc$get$invertMouse(GameSettings s) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) return false;
        try {
            return modern().invertYMouse().get();
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    public static void mcc$set$invertMouse(GameSettings s, boolean v) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) return;
        try {
            modern().invertYMouse().set(v);
        } catch (RuntimeException | LinkageError ignored) {
        }
    }
    public boolean hideGUI = false;
    public boolean showDebugInfo = false;
    public String language = "en_US";
    public boolean advancedItemTooltips = false;
    public int guiScale = 0;
    public boolean anaglyph = false;

    public KeyBinding keyBindForward = vanilla("key.forward", m -> m.keyUp);
    public KeyBinding keyBindLeft = vanilla("key.left", m -> m.keyLeft);
    public KeyBinding keyBindBack = vanilla("key.back", m -> m.keyDown);
    public KeyBinding keyBindRight = vanilla("key.right", m -> m.keyRight);
    public KeyBinding keyBindJump = vanilla("key.jump", m -> m.keyJump);
    public KeyBinding keyBindSneak = vanilla("key.sneak", m -> m.keyShift);
    public KeyBinding keyBindSprint = vanilla("key.sprint", m -> m.keySprint);
    public KeyBinding keyBindInventory = vanilla("key.inventory", m -> m.keyInventory);
    public KeyBinding keyBindDrop = vanilla("key.drop", m -> m.keyDrop);
    public KeyBinding keyBindChat = vanilla("key.chat", m -> m.keyChat);
    public KeyBinding keyBindAttack = vanilla("key.attack", m -> m.keyAttack);
    public KeyBinding keyBindUseItem = vanilla("key.use", m -> m.keyUse);
    public KeyBinding keyBindPickBlock = vanilla("key.pickItem", m -> m.keyPickItem);
    public KeyBinding keyBindPlayerList = vanilla("key.playerlist", m -> m.keyPlayerList);
    public KeyBinding[] keyBindsHotbar = hotbar();
    public KeyBinding[] keyBindings = new KeyBinding[0];

    public static boolean isKeyDown(KeyBinding key) {
        int code = key.getKeyCode();
        if (code == 0 || code < 0 && org.kylepitcock.legacyconnector.core.input.MouseButtons.fromLegacyBinding(code) < 0) return false;
        long window = net.minecraft.client.Minecraft.getInstance().getWindow().getWindow();
        return code < 0
            ? org.lwjgl.glfw.GLFW.glfwGetMouseButton(window, code + 100) == org.lwjgl.glfw.GLFW.GLFW_PRESS
            : legacyconnector.v1_7_10.org.lwjgl.input.Keyboard.isKeyDown(code);
    }

    public static String getKeyDisplayString(int code) {
        return code < 0
            ? legacyconnector.v1_7_10.net.minecraft.client.resources.I18n.format("key.mouseButton", code + 101)
            : legacyconnector.v1_7_10.org.lwjgl.input.Keyboard.getKeyName(code);
    }

    private static KeyBinding vanilla(String name, java.util.function.Function<net.minecraft.client.Options, net.minecraft.client.KeyMapping> get) {
        try {
            return new KeyBinding(get.apply(net.minecraft.client.Minecraft.getInstance().options));
        } catch (RuntimeException | LinkageError e) {
            return new KeyBinding(name, 0, "key.categories.misc");
        }
    }

    private static KeyBinding[] hotbar() {
        KeyBinding[] keys = new KeyBinding[9];
        for (int i = 0; i < 9; i++) {
            int slot = i;
            keys[i] = vanilla("key.hotbar." + (i + 1), o -> o.keyHotbarSlots[slot]);
        }
        return keys;
    }

    /** Sends the language and view distance to the server; the modern client does this itself. */
    public void sendSettingsToServer() {
    }

    private static net.minecraft.client.Options modern() {
        return net.minecraft.client.Minecraft.getInstance().options;
    }

    /** Phantom: the enabled resource packs (the modern option list, live: "file/<name>" for packs in the folder). */
    @Deprecated
    public java.util.List resourcePacks;

    public static java.util.List mcc$get$resourcePacks(GameSettings s) {
        return modern().resourcePacks;
    }

    public static void mcc$set$resourcePacks(GameSettings s, java.util.List packs) {
        modern().resourcePacks.clear();
        if (packs != null) for (Object o : packs) modern().resourcePacks.add(String.valueOf(o));
    }

    /** Phantom: which chat messages show (the game's chat visibility option; FULL on a server). */
    @Deprecated
    public legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer.EnumChatVisibility chatVisibility;

    public static legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer.EnumChatVisibility mcc$get$chatVisibility(GameSettings s) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) return legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer.EnumChatVisibility.FULL;
        return legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer.EnumChatVisibility.mcc$of(modern().chatVisibility().get());
    }

    public static void mcc$set$chatVisibility(GameSettings s, legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer.EnumChatVisibility v) {
        if (v != null && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) modern().chatVisibility().set(v.mcc$modern());
    }

    /**
     * Volumes of the categories mods added (EnumHelper): they play as master, so they keep their own level here (1 until set, as 1.7.10's
     * options gave a category without a saved level) instead of moving the master slider.
     */
    private static final java.util.Map<legacyconnector.v1_7_10.net.minecraft.client.audio.SoundCategory, Float> mcc$addedLevels =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** The volume of a slider, 0-1. */
    public float getSoundLevel(legacyconnector.v1_7_10.net.minecraft.client.audio.SoundCategory category) {
        if (category == null) return 1.0F;
        if (!category.mcc$ownSlider()) return mcc$addedLevels.getOrDefault(category, 1.0F);
        return modern().getSoundSourceVolume(category.mcc$source());
    }

    public void setSoundLevel(legacyconnector.v1_7_10.net.minecraft.client.audio.SoundCategory category, float volume) {
        if (category == null) return;
        if (!category.mcc$ownSlider()) mcc$addedLevels.put(category, volume);
        else modern().getSoundSourceOptionInstance(category.mcc$source()).set((double) volume);
    }

    /**
     * Phantom: every category's volume (field_151446_aD). A live view of the sliders: mods that add a category copy it into a map of their own
     * with the new category and put that back, which sets each volume it holds.
     */
    @Deprecated
    public java.util.Map<legacyconnector.v1_7_10.net.minecraft.client.audio.SoundCategory, Float> mapSoundLevels;

    public static java.util.Map<legacyconnector.v1_7_10.net.minecraft.client.audio.SoundCategory, Float> mcc$get$mapSoundLevels(GameSettings s) {
        return new java.util.AbstractMap<>() {
            @Override
            public Float get(Object key) {
                return key instanceof legacyconnector.v1_7_10.net.minecraft.client.audio.SoundCategory c ? s.getSoundLevel(c) : null;
            }

            @Override
            public boolean containsKey(Object key) {
                return key instanceof legacyconnector.v1_7_10.net.minecraft.client.audio.SoundCategory;
            }

            @Override
            public Float put(legacyconnector.v1_7_10.net.minecraft.client.audio.SoundCategory key, Float value) {
                if (key == null || value == null) return null;
                Float old = s.getSoundLevel(key);
                s.setSoundLevel(key, value);
                return old;
            }

            @Override
            public java.util.Set<Entry<legacyconnector.v1_7_10.net.minecraft.client.audio.SoundCategory, Float>> entrySet() {
                java.util.Set<Entry<legacyconnector.v1_7_10.net.minecraft.client.audio.SoundCategory, Float>> out = new java.util.LinkedHashSet<>();
                for (var c : legacyconnector.v1_7_10.net.minecraft.client.audio.SoundCategory.values()) out.add(new SimpleEntry<>(c, s.getSoundLevel(c)));
                return out;
            }
        };
    }

    public static void mcc$set$mapSoundLevels(GameSettings s, java.util.Map<legacyconnector.v1_7_10.net.minecraft.client.audio.SoundCategory, Float> levels) {
        if (levels == null) return;
        for (var e : levels.entrySet()) {
            if (e.getKey() != null && e.getValue() != null) s.setSoundLevel(e.getKey(), e.getValue());
        }
    }

    public void saveOptions() {
        // mods call this from loading threads; saving broadcasts the settings to the server, which wants the client thread
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc != null && !mc.isSameThread()) mc.execute(() -> modern().save());
        else modern().save();
    }

    public void loadOptions() {
        modern().load();
    }

    public boolean shouldRenderClouds() {
        return modern().getCloudsType() != net.minecraft.client.CloudStatus.OFF;
    }

    public void setOptionKeyBinding(KeyBinding key, int code) {
        if (key != null) key.setKeyCode(code);
    }

    /** An on/off option's state. */
    public boolean getOptionOrdinalValue(Options option) {
        var o = modern();
        return switch (option) {
            case INVERT_MOUSE -> o.invertYMouse().get();
            case VIEW_BOBBING -> o.bobView().get();
            case FBO_ENABLE -> true;
            case RENDER_CLOUDS -> o.getCloudsType() != net.minecraft.client.CloudStatus.OFF;
            case CHAT_COLOR -> o.chatColors().get();
            case CHAT_LINKS -> o.chatLinks().get();
            case CHAT_LINKS_PROMPT -> o.chatLinksPrompt().get();
            case USE_FULLSCREEN -> o.fullscreen().get();
            case ENABLE_VSYNC -> o.enableVsync().get();
            case SHOW_CAPE -> o.isModelPartEnabled(net.minecraft.world.entity.player.PlayerModelPart.CAPE);
            case TOUCHSCREEN -> o.touchscreen().get();
            case FORCE_UNICODE_FONT -> o.forceUnicodeFont().get();
            default -> false;
        };
    }

    /** A slider option's value in its own unit (FOV in degrees, render distance in chunks, ...). */
    public float getOptionFloatValue(Options option) {
        var o = modern();
        return switch (option) {
            case FOV -> o.fov().get();
            case GAMMA -> o.gamma().get().floatValue();
            case SENSITIVITY -> o.sensitivity().get().floatValue();
            case RENDER_DISTANCE -> o.renderDistance().get();
            case FRAMERATE_LIMIT -> o.framerateLimit().get();
            case CHAT_OPACITY -> o.chatOpacity().get().floatValue();
            case CHAT_SCALE -> o.chatScale().get().floatValue();
            case CHAT_WIDTH -> o.chatWidth().get().floatValue();
            case CHAT_HEIGHT_FOCUSED -> o.chatHeightFocused().get().floatValue();
            case CHAT_HEIGHT_UNFOCUSED -> o.chatHeightUnfocused().get().floatValue();
            case MIPMAP_LEVELS -> o.mipmapLevels().get();
            case ANISOTROPIC_FILTERING -> 1.0F;
            case SOUND -> o.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).get().floatValue();
            case MUSIC -> o.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MUSIC).get().floatValue();
            default -> 0.0F;
        };
    }

    public void setOptionFloatValue(Options option, float value) {
        var o = modern();
        switch (option) {
            case FOV -> o.fov().set(Math.round(value));
            case GAMMA -> o.gamma().set((double) value);
            case SENSITIVITY -> o.sensitivity().set((double) value);
            case RENDER_DISTANCE -> o.renderDistance().set(Math.round(value));
            case FRAMERATE_LIMIT -> o.framerateLimit().set(Math.round(value));
            case CHAT_OPACITY -> o.chatOpacity().set((double) value);
            case CHAT_SCALE -> o.chatScale().set((double) value);
            case CHAT_WIDTH -> o.chatWidth().set((double) value);
            case CHAT_HEIGHT_FOCUSED -> o.chatHeightFocused().set((double) value);
            case CHAT_HEIGHT_UNFOCUSED -> o.chatHeightUnfocused().set((double) value);
            case SOUND -> o.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set((double) value);
            case MUSIC -> o.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MUSIC).set((double) value);
            default -> {
            }
        }
    }

    /** Steps a button option (on/off ones toggle). */
    public void setOptionValue(Options option, int step) {
        var o = modern();
        switch (option) {
            case INVERT_MOUSE -> o.invertYMouse().set(!o.invertYMouse().get());
            case VIEW_BOBBING -> o.bobView().set(!o.bobView().get());
            case CHAT_COLOR -> o.chatColors().set(!o.chatColors().get());
            case CHAT_LINKS -> o.chatLinks().set(!o.chatLinks().get());
            case CHAT_LINKS_PROMPT -> o.chatLinksPrompt().set(!o.chatLinksPrompt().get());
            case ENABLE_VSYNC -> o.enableVsync().set(!o.enableVsync().get());
            case SHOW_CAPE -> o.toggleModelPart(net.minecraft.world.entity.player.PlayerModelPart.CAPE,
                    !o.isModelPartEnabled(net.minecraft.world.entity.player.PlayerModelPart.CAPE));
            case TOUCHSCREEN -> o.touchscreen().set(!o.touchscreen().get());
            case FORCE_UNICODE_FONT -> o.forceUnicodeFont().set(!o.forceUnicodeFont().get());
            default -> {
            }
        }
    }

    /** The button text of an option ("FOV: 70"). */
    public String getKeyBinding(Options option) {
        String name = legacyconnector.v1_7_10.net.minecraft.client.resources.I18n.format(option.getEnumString()) + ": ";
        if (option.getEnumFloat()) return name + (int) getOptionFloatValue(option);
        if (option.getEnumBoolean()) return name + legacyconnector.v1_7_10.net.minecraft.client.resources.I18n.format(getOptionOrdinalValue(option) ? "options.on" : "options.off");
        return name;
    }

    /** 1.7.10's option list: sliders carry their range and step. */
    public enum Options {
        INVERT_MOUSE("options.invertMouse", false, true),
        SENSITIVITY("options.sensitivity", true, false),
        FOV("options.fov", true, false, 30.0F, 110.0F, 1.0F),
        GAMMA("options.gamma", true, false),
        SATURATION("options.saturation", true, false),
        RENDER_DISTANCE("options.renderDistance", true, false, 2.0F, 16.0F, 1.0F),
        VIEW_BOBBING("options.viewBobbing", false, true),
        ANAGLYPH("options.anaglyph", false, true),
        ADVANCED_OPENGL("options.advancedOpengl", false, true),
        FRAMERATE_LIMIT("options.framerateLimit", true, false, 10.0F, 260.0F, 10.0F),
        FBO_ENABLE("options.fboEnable", false, true),
        DIFFICULTY("options.difficulty", false, false),
        GRAPHICS("options.graphics", false, false),
        AMBIENT_OCCLUSION("options.ao", false, false),
        GUI_SCALE("options.guiScale", false, false),
        RENDER_CLOUDS("options.renderClouds", false, true),
        PARTICLES("options.particles", false, false),
        CHAT_VISIBILITY("options.chat.visibility", false, false),
        CHAT_COLOR("options.chat.color", false, true),
        CHAT_LINKS("options.chat.links", false, true),
        CHAT_OPACITY("options.chat.opacity", true, false),
        CHAT_LINKS_PROMPT("options.chat.links.prompt", false, true),
        SNOOPER_ENABLED("options.snooper", false, true),
        USE_FULLSCREEN("options.fullscreen", false, true),
        ENABLE_VSYNC("options.vsync", false, true),
        SHOW_CAPE("options.showCape", false, true),
        TOUCHSCREEN("options.touchscreen", false, true),
        CHAT_SCALE("options.chat.scale", true, false),
        CHAT_WIDTH("options.chat.width", true, false),
        CHAT_HEIGHT_FOCUSED("options.chat.height.focused", true, false),
        CHAT_HEIGHT_UNFOCUSED("options.chat.height.unfocused", true, false),
        MIPMAP_LEVELS("options.mipmapLevels", true, false, 0.0F, 4.0F, 1.0F),
        ANISOTROPIC_FILTERING("options.anisotropicFiltering", true, false, 1.0F, 16.0F, 0.0F),
        FORCE_UNICODE_FONT("options.forceUnicodeFont", false, true),
        STREAM_BYTES_PER_PIXEL("options.stream.bytesPerPixel", true, false),
        STREAM_VOLUME_MIC("options.stream.micVolumne", true, false),
        STREAM_VOLUME_SYSTEM("options.stream.systemVolume", true, false),
        STREAM_KBPS("options.stream.kbps", true, false),
        STREAM_FPS("options.stream.fps", true, false),
        STREAM_COMPRESSION("options.stream.compression", false, false),
        STREAM_SEND_METADATA("options.stream.sendMetadata", false, true),
        STREAM_CHAT_ENABLED("options.stream.chat.enabled", false, false),
        STREAM_CHAT_USER_FILTER("options.stream.chat.userFilter", false, false),
        STREAM_MIC_TOGGLE_BEHAVIOR("options.stream.micToggleBehavior", false, false),
        /** Minecraft 1.2.5 to 1.6.4: the master volume slider (1.7 moved it to the sound categories). Last, so the ordinals of the others stay. */
        SOUND("options.sound", true, false),
        /** Minecraft 1.2.5 to 1.6.4: the music volume slider. */
        MUSIC("options.music", true, false),
        /** Minecraft 1.4.7 to 1.6.4: the "use server textures" toggle. */
        USE_SERVER_TEXTURES("options.serverTextures", false, true);

        private final boolean enumFloat;
        private final boolean enumBoolean;
        private final String enumString;
        private final float valueStep;
        private float valueMin;
        private float valueMax;

        Options(String name, boolean isFloat, boolean isBoolean) {
            this(name, isFloat, isBoolean, 0.0F, 1.0F, 0.0F);
        }

        Options(String name, boolean isFloat, boolean isBoolean, float min, float max, float step) {
            this.enumString = name;
            this.enumFloat = isFloat;
            this.enumBoolean = isBoolean;
            this.valueMin = min;
            this.valueMax = max;
            this.valueStep = step;
        }

        public static Options getEnumOptions(int ordinal) {
            for (Options o : values()) if (o.returnEnumOrdinal() == ordinal) return o;
            return null;
        }

        public boolean getEnumFloat() {
            return enumFloat;
        }

        public boolean getEnumBoolean() {
            return enumBoolean;
        }

        public int returnEnumOrdinal() {
            return ordinal();
        }

        public String getEnumString() {
            return enumString;
        }

        public float getValueMax() {
            return valueMax;
        }

        public void setValueMax(float max) {
            this.valueMax = max;
        }

        public float normalizeValue(float value) {
            return Math.max(0.0F, Math.min(1.0F, (snapToStepClamp(value) - valueMin) / (valueMax - valueMin)));
        }

        public float denormalizeValue(float value) {
            return snapToStepClamp(valueMin + (valueMax - valueMin) * Math.max(0.0F, Math.min(1.0F, value)));
        }

        public float snapToStepClamp(float value) {
            return Math.max(valueMin, Math.min(valueMax, snapToStep(value)));
        }

        public float snapToStep(float value) {
            if (valueStep > 0.0F) value = valueStep * Math.round(value / valueStep);
            return value;
        }
    }
}
