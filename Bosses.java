package com.example.gojo;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.Heightmap;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Bosses {
    public static final String TAG = "gojo_boss";
    private static final long PIERCE_COOLDOWN = 20 * 60;
    private static final Map<MobEntity, ServerBossBar> ACTIVE = new HashMap<>();
    private static final Map<String, Long> LAST_PIERCE = new HashMap<>();
    private static int timer = 20 * 60 * 3; // первый босс через 2 минуты

    static void clear() {
        ACTIVE.values().forEach(ServerBossBar::clearPlayers);
        ACTIVE.clear();
        LAST_PIERCE.clear();
        timer = 20 * 60 * 3;
    }

    static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof MobEntity mob && mob.getCommandTags().contains(TAG)) {
                ACTIVE.put(mob, new ServerBossBar(mob.getName(), BossBar.Color.RED, BossBar.Style.PROGRESS));
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            ServerBossBar bar = ACTIVE.remove(entity);
            if (bar != null) bar.clearPlayers();
        });
    }

    private static String key(Entity boss, Entity player) {
        return boss.getUuidAsString() + player.getUuidAsString();
    }

    static boolean canPierce(Entity boss, ServerPlayerEntity player) {
        if (!boss.getCommandTags().contains(TAG)) return false;
        Long last = LAST_PIERCE.get(key(boss, player));
        return last == null || player.getServer().getOverworld().getTime() - last >= PIERCE_COOLDOWN;
    }

    static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayerEntity p)) return true;
        if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
        Entity attacker = source.getAttacker();
        boolean boss = attacker != null && attacker.getCommandTags().contains(TAG);
        boolean guarded = Powers.infinity(p) || (Powers.sukuna(p) && boss);
        if (!guarded) return true;
        if (boss && canPierce(attacker, p)) {
            LAST_PIERCE.put(key(attacker, p), p.getServer().getOverworld().getTime());
            return true;
        }
        return false;
    }

    static void tick(MinecraftServer server) {
        ServerWorld world = server.getOverworld();
        List<ServerPlayerEntity> heroes = server.getPlayerManager().getPlayerList().stream()
                .filter(p -> Powers.anyHero(p) && p.getServerWorld() == world
                        && p.isAlive() && !p.isSpectator())
                .toList();

        ACTIVE.forEach((mob, bar) -> {
            bar.setPercent(mob.getHealth() / mob.getMaxHealth());
            bar.setName(Text.literal(mob.getName().getString() + " " + (int) (mob.getHealth() * 10) + " HP"));
            if (!mob.isAlive()) {
                bar.clearPlayers();
                return;
            }
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                if (p.getServerWorld() == mob.getWorld() && p.squaredDistanceTo(mob) < 10000) bar.addPlayer(p);
                else bar.removePlayer(p);
            }
            if (mob.age % 40 == 0 && mob.getTarget() == null) {
                heroes.stream().filter(p -> !p.isCreative() && p.squaredDistanceTo(mob) < 4096)
                        .findFirst().ifPresent(mob::setTarget);
            }
        });
        ACTIVE.keySet().removeIf(mob -> !mob.isAlive());

        if (heroes.isEmpty() || world.getDifficulty() == Difficulty.PEACEFUL) return;
        if (++timer < 20 * 60 * 5) return;
        timer = 0;
        if (ACTIVE.isEmpty()) spawn(world, heroes.get(world.random.nextInt(heroes.size())));
    }

    private static void spawn(ServerWorld world, ServerPlayerEntity player) {
        int type = world.random.nextInt(3);
        MobEntity mob = switch (type) {
            case 0 -> EntityType.WITHER_SKELETON.create(world, SpawnReason.EVENT);
            case 1 -> EntityType.RAVAGER.create(world, SpawnReason.EVENT);
            default -> EntityType.VINDICATOR.create(world, SpawnReason.EVENT);
        };
        if (mob == null) return;
        String name = new String[]{"§8Костяной король", "§4Кровавый таран", "§5Палач бездны"}[type];

        double angle = world.random.nextDouble() * Math.PI * 2;
        int x = player.getBlockX() + (int) (Math.cos(angle) * 25);
        int z = player.getBlockZ() + (int) (Math.sin(angle) * 25);
        world.getChunk(x >> 4, z >> 4);
        int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);

        mob.refreshPositionAndAngles(x + 0.5, y, z + 0.5, 0, 0);
        mob.addCommandTag(TAG);
        mob.setCustomName(Text.literal(name));
        mob.setPersistent();
        mob.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(1000);
        mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(100);
        mob.getAttributeInstance(EntityAttributes.FOLLOW_RANGE).setBaseValue(64);
        mob.setHealth(1000);
        world.spawnEntity(mob);
        player.sendMessage(Text.literal("§c⚠ Появился босс: " + name + " §f("
                + new BlockPos(x, y, z).toShortString() + ")"), false);
    }
}
