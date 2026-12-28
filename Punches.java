package com.example.gojo;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public final class Punches {
    static void use(ServerPlayerEntity p, int type) {
        ServerWorld world = p.getServerWorld();
        Vec3d dir = p.getRotationVector();
        Vec3d start = p.getEyePos();
        p.swingHand(net.minecraft.util.Hand.MAIN_HAND, true);

        switch (type) {
            case 0 -> hit(p, start, dir, 5, 1.5, 100);
            case 1 -> {
                carve(world, start, dir);
                hit(p, start, dir, 60, 8, 100000);
            }
            default -> hit(p, start, dir, 8, 3, 300);
        }

        double reach = type == 1 ? 40 : 4;
        for (double d = 2; d <= reach; d += type == 1 ? 4 : 1) {
            Vec3d at = start.add(dir.multiply(d));
            world.spawnParticles(type == 1 ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION,
                    at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        world.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(),
                SoundCategory.PLAYERS, type == 1 ? 3.0f : 0.8f, type == 1 ? 0.6f : 1.6f);
    }

    private static void hit(ServerPlayerEntity p, Vec3d start, Vec3d dir,
                            double range, double width, float amount) {
        ServerWorld world = p.getServerWorld();
        for (Entity e : world.getOtherEntities(p, p.getBoundingBox().expand(range + width),
                t -> t instanceof LivingEntity && t.isAlive())) {
            Vec3d rel = e.getBoundingBox().getCenter().subtract(start);
            double forward = rel.dotProduct(dir);
            if (forward < 0 || forward > range) continue;
            if (rel.subtract(dir.multiply(forward)).length() > width + e.getWidth() / 2) continue;
            e.damage(world, world.getDamageSources().playerAttack(p), amount);
            e.addVelocity(dir.x, 0.4, dir.z);
            e.velocityModified = true;
        }
    }

    private static void carve(ServerWorld world, Vec3d start, Vec3d dir) {
        for (int d = 6; d <= 60; d += 2) {
            int r = Math.min(2 + d / 8, 8);
            BlockPos c = BlockPos.ofFloored(start.add(dir.multiply(d)));
            for (BlockPos pos : BlockPos.iterate(c.add(-r, -r, -r), c.add(r, r, r))) {
                if (pos.getSquaredDistance(c) > r * r || world.isOutOfHeightLimit(pos)) continue;
                var state = world.getBlockState(pos);
                if (state.isAir() || state.isOf(Blocks.BEDROCK)) continue;
                world.setBlockState(pos, Blocks.AIR.getDefaultState(),
                        Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
            }
        }
    }
}
