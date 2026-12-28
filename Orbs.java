package com.example.gojo;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Шары способностей: считаются на сервере и рисуются частицами. */
public final class Orbs {
    private static final int PURPLE = 0, BLUE = 1, RED = 2, WORLD = 3, SLASH = 4, FUGA = 5;
    private static final int PURPLE_RADIUS = 20; // уменьши, если лагает

    private static final List<Orb> ACTIVE = new ArrayList<>();

    private static final class Orb {
        ServerWorld world;
        ServerPlayerEntity owner;
        int type, age, broken;
        Vec3d pos, dir, lastCarve;
        final Set<UUID> hit = new HashSet<>();
    }

    static void clear() { ACTIVE.clear(); }

    static void spawn(ServerPlayerEntity p, int type) {
        Orb o = new Orb();
        o.world = p.getServerWorld();
        o.owner = p;
        o.type = type;
        o.dir = p.getRotationVector();
        o.pos = p.getEyePos().add(o.dir.multiply(type == PURPLE ? 6 : 2));
        ACTIVE.add(o);
        o.world.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(),
                SoundCategory.PLAYERS, 1.0f, type == BLUE ? 1.8f : 1.2f);
    }

    static void tick() {
        ACTIVE.removeIf(o -> !step(o));
    }

    /** @return false, когда шар пора убрать */
    private static boolean step(Orb o) {
        o.age++;
        if (o.type == WORLD) return slash(o, 3.0, 20, 1, 30000, 500) && o.age < 60;
        if (o.type == SLASH) return slash(o, 2.5, 3, 0, 500, 50) && o.age < 20;
        if (o.type == FUGA) return fuga(o);
        double speed = o.type == PURPLE ? 2.0 : o.type == RED ? 1.5 : 0.8;
        o.pos = o.pos.add(o.dir.multiply(speed));
        draw(o);

        switch (o.type) {
            case PURPLE -> {
                carve(o, PURPLE_RADIUS);
                damage(o, PURPLE_RADIUS, 500);
                return o.age < 30;
            }
            case BLUE -> {
                for (Entity e : nearby(o, 10)) {
                    Vec3d pull = o.pos.subtract(e.getPos());
                    if (pull.length() > 0.5) {
                        e.setVelocity(pull.normalize().multiply(0.8));
                        e.velocityModified = true;
                    }
                }
                damage(o, 3, 25);
                return o.age < 60;
            }
            default -> {
                boolean impact = !nearby(o, 1.5).isEmpty()
                        || !o.world.getBlockState(BlockPos.ofFloored(o.pos)).isAir();
                carve(o, impact ? 4 : 2);
                damage(o, impact ? 4 : 2, 50);
                return !impact && o.age < 40;
            }
        }
    }

    /** Вертикальное лезвие. limit: сколько блоков можно сломать за весь полёт. */
    private static boolean slash(Orb o, double speed, int height, int width, int limit, float amount) {
        Vec3d side = o.dir.crossProduct(new Vec3d(0, 1, 0));
        side = side.lengthSquared() < 0.001 ? new Vec3d(1, 0, 0) : side.normalize();
        Vec3d up = side.crossProduct(o.dir).normalize();
        boolean world = o.type == WORLD;

        for (double s = 0.5; s <= speed; s += 0.5) {
            Vec3d center = o.pos.add(o.dir.multiply(s));
            for (int h = -height; h <= height && o.broken < limit; h++) {
                for (int w = -width; w <= width && o.broken < limit; w++) {
                    BlockPos p = BlockPos.ofFloored(center.add(up.multiply(h)).add(side.multiply(w)));
                    if (o.world.isOutOfHeightLimit(p)) continue;
                    BlockState state = o.world.getBlockState(p);
                    // Мировой разрез режет всё, кроме бедрока
                    if (state.isAir() || state.isOf(Blocks.BEDROCK)) continue;
                    if (!world && (state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.REINFORCED_DEEPSLATE))) continue;
                    o.world.setBlockState(p, Blocks.AIR.getDefaultState(),
                            Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                    o.broken++;
                }
            }
        }

        Box box = new Box(o.pos, o.pos).expand(height + speed + 2);
        for (Entity e : o.world.getOtherEntities(o.owner, box, t -> t instanceof LivingEntity && t.isAlive())) {
            if (e instanceof ServerPlayerEntity sp && (sp.isCreative() || sp.isSpectator())) continue;
            Vec3d rel = e.getBoundingBox().getCenter().subtract(o.pos);
            double forward = rel.dotProduct(o.dir);
            if (forward < -1 || forward > speed + 1) continue;
            if (Math.abs(rel.dotProduct(side)) > width + 1 + e.getWidth() / 2) continue;
            if (Math.abs(rel.dotProduct(up)) > height + e.getHeight() / 2) continue;
            if (!o.hit.add(e.getUuid())) continue;
            // genericKill обходит Бесконечность, броню и сопротивление
            e.damage(o.world, world ? o.world.getDamageSources().genericKill()
                    : o.world.getDamageSources().indirectMagic(o.owner, o.owner), amount);
        }

        o.pos = o.pos.add(o.dir.multiply(speed));
        for (int h = -height; h <= height; h++) {
            Vec3d q = o.pos.add(up.multiply(h));
            o.world.spawnParticles(new DustParticleEffect(world ? 0x101010 : 0xFF4040, 2.0f),
                    q.x, q.y, q.z, 2, 0.1, 0.1, 0.1, 0);
        }
        return o.broken < limit;
    }

    private static boolean fuga(Orb o) {
        o.pos = o.pos.add(o.dir.multiply(1.5));
        o.world.spawnParticles(ParticleTypes.FLAME, o.pos.x, o.pos.y, o.pos.z, 60, 0.4, 0.4, 0.4, 0.02);
        boolean impact = !nearby(o, 1.5).isEmpty()
                || !o.world.getBlockState(BlockPos.ofFloored(o.pos)).isAir();
        if (!impact && o.age < 50) return true;
        damage(o, 6, 150);
        o.world.createExplosion(o.owner, o.pos.x, o.pos.y, o.pos.z, 7.0f, true,
                World.ExplosionSourceType.TNT);
        return false;
    }

    private static List<Entity> nearby(Orb o, double r) {
        Box box = new Box(o.pos.x - r, o.pos.y - r, o.pos.z - r, o.pos.x + r, o.pos.y + r, o.pos.z + r);
        return o.world.getOtherEntities(o.owner, box,
                e -> e instanceof LivingEntity && e.isAlive()
                        && e.getPos().squaredDistanceTo(o.pos) <= (r + 1) * (r + 1));
    }

    private static void damage(Orb o, double r, float amount) {
        for (Entity e : nearby(o, r)) {
            if (o.hit.add(e.getUuid())) {
                e.damage(o.world, o.world.getDamageSources().indirectMagic(o.owner, o.owner), amount);
            }
        }
    }

    private static void carve(Orb o, int r) {
        BlockPos c = BlockPos.ofFloored(o.pos);
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    if (x * x + y * y + z * z > r * r) continue;
                    p.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                    // пропускаем то, что уже вырезано на прошлом шаге
                    if (o.lastCarve != null && o.lastCarve.squaredDistanceTo(
                            p.getX(), p.getY(), p.getZ()) < (r - 2) * (r - 2)) continue;
                    if (o.world.isOutOfHeightLimit(p)) continue;
                    BlockState state = o.world.getBlockState(p);
                    if (state.isAir() || state.isOf(Blocks.BEDROCK) || state.isOf(Blocks.OBSIDIAN)
                            || state.isOf(Blocks.REINFORCED_DEEPSLATE)) continue;
                    o.world.setBlockState(p, Blocks.AIR.getDefaultState(),
                            Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                }
            }
        }
        o.lastCarve = new Vec3d(c.getX(), c.getY(), c.getZ());
    }

    private static void draw(Orb o) {
        int color = o.type == PURPLE ? 0x9B30FF : o.type == BLUE ? 0x1E6BFF : 0xFF2020;
        double size = o.type == PURPLE ? 2.0 : 0.5;
        o.world.spawnParticles(new DustParticleEffect(color, 3.0f),
                o.pos.x, o.pos.y, o.pos.z, o.type == PURPLE ? 300 : 40,
                size, size, size, 0);
    }
}
