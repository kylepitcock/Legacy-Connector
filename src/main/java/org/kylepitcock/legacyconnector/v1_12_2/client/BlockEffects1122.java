package org.kylepitcock.legacyconnector.v1_12_2.client;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.client.Minecraft;
import legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.BlockBridge1122;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.StatesBridge1122;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldBridge1122;
import org.slf4j.LoggerFactory;

/**
 * Forge's {@code Block.addDestroyEffects} and {@code addHitEffects}: a block whose look comes from its tile entity (cables, facades)
 * spawns its own breaking and digging particles there and returns true; otherwise the game spawns the usual ones.
 */
final class BlockEffects1122 implements IClientBlockExtensions {
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    private final Block block;

    private BlockEffects1122(Block block) {
        this.block = block;
    }

    static void register(RegisterClientExtensionsEvent event) {
        for (Block block : BlockBridge1122.modBlocks()) {
            for (var part : org.kylepitcock.legacyconnector.v1_12_2.bridge.SubtypeBlocks1122.parts(block)) {
                try {
                    event.registerBlock(new BlockEffects1122(block), part.block());
                } catch (RuntimeException e) {
                    // a block that already has client extensions (fluids) keeps those
                    LoggerFactory.getLogger("LegacyConnector/Client").debug("No particle hooks for {}: {}", block.getClass().getName(), e.toString());
                }
            }
        }
    }

    @Override
    public boolean addDestroyEffects(BlockState state, Level level, BlockPos pos, ParticleEngine manager) {
        try {
            return block.addDestroyEffects(WorldBridge1122.wrap(level), new legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos(pos.getX(), pos.getY(), pos.getZ()),
                    Minecraft.getMinecraft().effectRenderer);
        } catch (RuntimeException | LinkageError e) {
            failed(e);
            return false;
        }
    }

    @Override
    public boolean addHitEffects(BlockState state, Level level, HitResult target, ParticleEngine manager) {
        if (!(target instanceof BlockHitResult)) return false;
        try {
            var legacy = StatesBridge1122.toLegacy(state);
            return legacy != null && block.addHitEffects(legacy, WorldBridge1122.wrap(level), RayTraceResult.mcc$of(target), Minecraft.getMinecraft().effectRenderer);
        } catch (RuntimeException | LinkageError e) {
            failed(e);
            return false;
        }
    }

    private void failed(Throwable e) {
        if (FAILED.add(block.getClass().getName())) {
            LoggerFactory.getLogger("LegacyConnector/Client").warn("Block particles of {} failed, drawing the usual ones: {}", block.getClass().getName(), e.toString(), e);
        }
    }
}
