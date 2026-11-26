package thaumcraft.common.lib;

import legacyconnector.v1_12_2.net.minecraft.block.SoundType;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraft.util.SoundEvent;

/** Sound views resolve Registry.SOUND_EVENT against the installed Thaumaturge sound bank. */
public final class SoundsTC {
    private SoundsTC() {}

    private static SoundEvent sound(String path) {
        return new SoundEvent(new ResourceLocation("thaumaturge", path));
    }

    public static final SoundEvent zap = sound("zap");
    public static final SoundEvent heartbeat = sound("heartbeat");
    public static final SoundEvent spill = sound("spill");
    public static final SoundEvent bubble = sound("bubble");
    public static final SoundEvent creak = sound("creak");
    public static final SoundEvent squeek = sound("squeek");
    public static final SoundEvent jar = sound("jar");
    public static final SoundEvent swarm = sound("swarm");
    public static final SoundEvent swarmattack = sound("swarmattack");
    public static final SoundEvent fly = sound("fly");
    public static final SoundEvent key = sound("key");
    public static final SoundEvent ticks = sound("ticks");
    public static final SoundEvent clack = sound("clack");
    public static final SoundEvent pump = sound("pump");
    public static final SoundEvent poof = sound("poof");
    public static final SoundEvent page = sound("page");
    public static final SoundEvent pageturn = sound("pageturn");
    public static final SoundEvent learn = sound("learn");
    public static final SoundEvent write = sound("write");
    public static final SoundEvent erase = sound("erase");
    public static final SoundEvent brain = sound("brain");
    public static final SoundEvent crystal = sound("crystal");
    public static final SoundEvent wispdead = sound("wispdead");
    public static final SoundEvent wisplive = sound("wisplive");
    public static final SoundEvent wand = sound("wand");
    public static final SoundEvent wandfail = sound("wandfail");
    public static final SoundEvent rumble = sound("rumble");
    public static final SoundEvent ice = sound("ice");
    public static final SoundEvent jacobs = sound("jacobs");
    public static final SoundEvent hhoff = sound("hhoff");
    public static final SoundEvent hhon = sound("hhon");
    public static final SoundEvent pech_idle = sound("pech_idle");
    public static final SoundEvent pech_trade = sound("pech_trade");
    public static final SoundEvent pech_dice = sound("pech_dice");
    public static final SoundEvent pech_hit = sound("pech_hit");
    public static final SoundEvent pech_death = sound("pech_death");
    public static final SoundEvent pech_charge = sound("pech_charge");
    public static final SoundEvent shock = sound("shock");
    public static final SoundEvent craftfail = sound("craftfail");
    public static final SoundEvent scan = sound("scan");
    public static final SoundEvent craftstart = sound("craftstart");
    public static final SoundEvent runicShieldEffect = sound("runicshieldeffect");
    public static final SoundEvent runicShieldCharge = sound("runicshieldcharge");
    public static final SoundEvent wind = sound("wind");
    public static final SoundEvent tool = sound("tool");
    public static final SoundEvent gore = sound("gore");
    public static final SoundEvent tentacle = sound("tentacle");
    public static final SoundEvent upgrade = sound("upgrade");
    public static final SoundEvent whispers = sound("whispers");
    public static final SoundEvent monolith = sound("monolith");
    public static final SoundEvent infuser = sound("infuser");
    public static final SoundEvent infuserstart = sound("infuserstart");
    public static final SoundEvent egidle = sound("egidle");
    public static final SoundEvent egattack = sound("egattack");
    public static final SoundEvent egdeath = sound("egdeath");
    public static final SoundEvent egscreech = sound("egscreech");
    public static final SoundEvent crabclaw = sound("crabclaw");
    public static final SoundEvent crabdeath = sound("crabdeath");
    public static final SoundEvent crabtalk = sound("crabtalk");
    public static final SoundEvent chant = sound("chant");
    public static final SoundEvent coins = sound("coins");
    public static final SoundEvent urnbreak = sound("urnbreak");
    public static final SoundEvent evilportal = sound("evilportal");
    public static final SoundEvent grind = sound("grind");
    public static final SoundEvent dust = sound("dust");

    public static final SoundType GORE = type(gore, 1F);
    public static final SoundType CRYSTAL = type(crystal, 1F);
    public static final SoundType JAR = type(jar, 1F);
    public static final SoundType URN = type(urnbreak, 1.5F);

    private static SoundType type(SoundEvent sound, float pitch) {
        return new SoundType(0.5F, pitch, sound, sound, sound, sound, sound);
    }
}
