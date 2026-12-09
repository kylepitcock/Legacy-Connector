package org.kylepitcock.legacyconnector.v1_7_10.client;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.client.Minecraft;
import legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition;
import legacyconnector.v1_7_10.net.minecraft.util.Vec3;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge;
import org.slf4j.LoggerFactory;

/**
 * Forge's {@code Block.addDestroyEffects} and {@code addHitEffects}: a block whose look comes from its tile entity (cables, facades,
 * multiparts) spawns its own breaking and digging particles there and returns true; otherwise the game spawns the usual ones.
 */
final class LegacyBlockEffects implements IClientBlockExtensions {
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    private final Block block;

    private LegacyBlockEffects(Block block) {
        this.block = block;
    }

    static void register(RegisterClientExtensionsEvent event, Block block, net.minecraft.world.level.block.Block[] modern) {
        try {
            event.registerBlock(new LegacyBlockEffects(block), modern);
        } catch (RuntimeException e) {
            // a block that already has client extensions keeps those
            LoggerFactory.getLogger("LegacyConnector/Client").debug("No particle hooks for {}: {}", block.getClass().getName(), e.toString());
        }
    }

    @Override
    public boolean addDestroyEffects(BlockState state, Level level, BlockPos pos, ParticleEngine manager) {
        try {
            return block.addDestroyEffects(World.mcc$wrap(level), pos.getX(), pos.getY(), pos.getZ(), BlockBridge.legacyMeta(state),
                    Minecraft.getMinecraft().effectRenderer);
        } catch (RuntimeException | LinkageError e) {
            failed(e);
            return false;
        }
    }

    @Override
    public boolean addHitEffects(BlockState state, Level level, HitResult target, ParticleEngine manager) {
        if (!(target instanceof BlockHitResult hit)) return false;
        try {
            BlockPos pos = hit.getBlockPos();
            var at = hit.getLocation();
            return block.addHitEffects(World.mcc$wrap(level), new MovingObjectPosition(pos.getX(), pos.getY(), pos.getZ(),
                    hit.getDirection().get3DDataValue(), Vec3.createVectorHelper(at.x, at.y, at.z)), Minecraft.getMinecraft().effectRenderer);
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
