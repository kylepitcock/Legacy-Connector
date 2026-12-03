package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 1.7.10 weather effects with their own behaviour (a mod's subclass of {@code EntityLightningBolt} that overrides
 * {@code onUpdate}): they were never entities of the world, only ticked from its weather list until they died. The
 * game draws a visual-only bolt for them and this list runs the mod's own update.
 */
public final class WeatherEffects1710 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Entities");
    /** No weather effect of 1.7.10 lasted more than a few ticks; one that never dies is dropped. */
    private static final int MAX_TICKS = 200;
    private static final List<Effect> ACTIVE = new ArrayList<>();
    private static boolean listening;

    private WeatherEffects1710() {}

    private static final class Effect {
        final Entity entity;
        final ServerLevel level;
        int ticks;

        Effect(Entity entity, ServerLevel level) {
            this.entity = entity;
            this.level = level;
        }
    }

    public static synchronized void add(ServerLevel level, Entity entity) {
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post event) -> tick(event));
            NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> clear());
        }
        ACTIVE.add(new Effect(entity, level));
    }

    private static synchronized void clear() {
        ACTIVE.clear();
    }

    private static void tick(LevelTickEvent.Post event) {
        List<Effect> mine = new ArrayList<>();
        synchronized (WeatherEffects1710.class) {
            for (Effect e : ACTIVE) if (e.level == event.getLevel()) mine.add(e);
        }
        for (Effect e : mine) {
            boolean done = true;
            try {
                e.entity.onUpdate();
                done = Entity.mcc$get$isDead(e.entity) || ++e.ticks >= MAX_TICKS;
            } catch (RuntimeException | LinkageError t) {
                LOG.warn("Legacy weather effect {} failed and was removed: {}", e.entity.getClass().getName(), t.toString());
            }
            if (done) {
                synchronized (WeatherEffects1710.class) {
                    ACTIVE.remove(e);
                }
            }
        }
    }
}
