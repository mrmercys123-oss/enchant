package com.example.gojo;

import com.example.gojo.net.StatePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class Powers {
    public static final String TAG = "gojo_powers";
    public static final String SUKUNA = "gojo_sukuna";
    public static final String SAITAMA = "gojo_saitama";
    private static final String[] HEROES = {TAG, SUKUNA, SAITAMA};
    private static final String OWN = "gojo_own_";
    private static final String INF = "gojo_infinity";
    private static final String SIX_OFF = "gojo_six_off";
    private static final String CD = "gojo_cd:";
    private static final long INFINITY_COOLDOWN = 20 * 60 * 10;

    private static final Map<UUID, Integer> SELECTED = new HashMap<>();
    private static final Map<String, Long> LAST_USE = new HashMap<>();

    static void clear() { SELECTED.clear(); LAST_USE.clear(); }

    public static boolean has(ServerPlayerEntity p) { return p.getCommandTags().contains(TAG); }
    public static boolean sukuna(ServerPlayerEntity p) { return p.getCommandTags().contains(SUKUNA); }
    public static boolean infinity(ServerPlayerEntity p) { return p.getCommandTags().contains(INF); }
    private static boolean sixEyes(ServerPlayerEntity p) { return !p.getCommandTags().contains(SIX_OFF); }
    private static long now(ServerPlayerEntity p) { return p.getServer().getOverworld().getTime(); }

    private static int cooldownSeconds(ServerPlayerEntity p) {
        for (String tag : p.getCommandTags()) {
            if (tag.startsWith(CD)) {
                long left = Long.parseLong(tag.substring(CD.length())) - now(p);
                return (int) Math.max(0, (left + 19) / 20);
            }
        }
        return 0;
    }

    /** 1000 HP. Лечит до полного только в момент увеличения здоровья. */
    public static boolean saitama(ServerPlayerEntity p) { return p.getCommandTags().contains(SAITAMA); }
    public static boolean anyHero(ServerPlayerEntity p) { return has(p) || sukuna(p) || saitama(p); }

    static void boostHealth(ServerPlayerEntity p) {
        EntityAttributeInstance max = p.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (max != null && max.getBaseValue() < 1000) {
            max.setBaseValue(1000);
            p.setHealth(p.getMaxHealth());
        }
    }

    private static boolean owns(ServerPlayerEntity p, int hero) {
        return p.getCommandTags().contains(OWN + hero) || p.getCommandTags().contains(HEROES[hero]);
    }

    private static int active(ServerPlayerEntity p) {
        for (int i = 0; i < 3; i++) if (p.getCommandTags().contains(HEROES[i])) return i;
        return -1;
    }

    private static int ownedCount(ServerPlayerEntity p) {
        int n = 0;
        for (int i = 0; i < 3; i++) if (owns(p, i)) n++;
        return n;
    }

    /** Получить героя из предмета: сила запоминается и сразу включается. */
    static void choose(ServerPlayerEntity p, int hero) {
        p.addCommandTag(OWN + hero);
        activate(p, hero);
    }

    private static void activate(ServerPlayerEntity p, int hero) {
        int old = active(p);
        if (old >= 0) {
            p.addCommandTag(OWN + old);
            if (infinity(p)) toggleInfinity(p); // выключаем, начинается перезарядка
            p.removeCommandTag(HEROES[old]);
            p.removeStatusEffect(StatusEffects.REGENERATION);
            p.removeStatusEffect(StatusEffects.NIGHT_VISION);
            p.removeStatusEffect(StatusEffects.SPEED);
            p.removeStatusEffect(StatusEffects.JUMP_BOOST);
            if (!p.isCreative() && !p.isSpectator()) {
                p.getAbilities().allowFlying = false;
                p.getAbilities().flying = false;
                p.sendAbilitiesUpdate();
            }
        }
        p.addCommandTag(HEROES[hero]);
        SELECTED.put(p.getUuid(), 0);
        boostHealth(p);
        passives(p);
        sync(p);
    }

    static void handle(ServerPlayerEntity p, int action) {
        if (!anyHero(p) || p.isSpectator() || !p.isAlive()) return;
        UUID id = p.getUuid();
        switch (action) {
            case 0 -> SELECTED.put(id, (SELECTED.getOrDefault(id, 0) + 1) % 3);
            case 1 -> use(p);
            case 2 -> { if (has(p)) toggleInfinity(p); }
            case 3 -> {
                if (!has(p)) break;
                if (sixEyes(p)) {
                    p.addCommandTag(SIX_OFF);
                    p.removeStatusEffect(StatusEffects.REGENERATION);
                } else {
                    p.removeCommandTag(SIX_OFF);
                }
            }
            case 4 -> {
                int current = active(p);
                for (int step = 1; step < 3; step++) {
                    int next = (current + step) % 3;
                    if (owns(p, next)) {
                        activate(p, next);
                        break;
                    }
                }
            }
            default -> { }
        }
        sync(p);
    }

    private static void use(ServerPlayerEntity p) {
        UUID id = p.getUuid();
        int type = SELECTED.getOrDefault(id, 0);
        int hero = active(p);
        int[][] delays = {{40, 10, 10}, {100, 10, 40}, {8, 200, 40}};
        String key = hero + ":" + type + ":" + id;
        if (now(p) - LAST_USE.getOrDefault(key, -1000L) < delays[hero][type]) return;
        LAST_USE.put(key, now(p));
        if (hero == 2) Punches.use(p, type);
        else Orbs.spawn(p, hero == 1 ? type + 3 : type);
    }

    private static void toggleInfinity(ServerPlayerEntity p) {
        if (infinity(p)) {
            p.removeCommandTag(INF);
            p.getCommandTags().removeIf(t -> t.startsWith(CD));
            p.addCommandTag(CD + (now(p) + INFINITY_COOLDOWN));
        } else if (cooldownSeconds(p) > 0) {
            p.sendMessage(Text.literal("§cБесконечность перезаряжается: " + cooldownSeconds(p) + " с"), true);
        } else {
            p.addCommandTag(INF);
        }
    }

    static void tick(ServerPlayerEntity p) {
        if (infinity(p) && !p.isSpectator()) barrier(p);
        if (p.age % 20 != 0) return;
        if (anyHero(p) && p.isAlive()) {
            boostHealth(p);
            passives(p);
        }
        sync(p);
    }

    private static void passives(ServerPlayerEntity p) {
        if ((has(p) || saitama(p)) && !p.getAbilities().allowFlying) {
            p.getAbilities().allowFlying = true;
            p.sendAbilitiesUpdate();
        }
        if (has(p)) {
            refresh(p, new StatusEffectInstance(StatusEffects.NIGHT_VISION, 600, 0, false, false, true), 300);
            if (sixEyes(p)) {
                refresh(p, new StatusEffectInstance(StatusEffects.REGENERATION, 600, 1, false, false, true), 60);
            }
        }
        if (saitama(p)) {
            refresh(p, new StatusEffectInstance(StatusEffects.SPEED, 600, 2, false, false, true), 100);
            refresh(p, new StatusEffectInstance(StatusEffects.JUMP_BOOST, 600, 2, false, false, true), 100);
        }
    }

    // Обновляем эффект только когда он заканчивается, иначе регенерация не успевает лечить
    private static void refresh(ServerPlayerEntity p, StatusEffectInstance effect, int threshold) {
        StatusEffectInstance current = p.getStatusEffect(effect.getEffectType());
        if (current == null || current.getDuration() < threshold) p.addStatusEffect(effect);
    }

    private static void barrier(ServerPlayerEntity p) {
        final double radius = 3.0;
        for (Entity e : p.getServerWorld().getOtherEntities(p, p.getBoundingBox().expand(5))) {
            if (e instanceof ItemEntity || e instanceof ExperienceOrbEntity) continue;
            if (e instanceof ProjectileEntity projectile) {
                if (projectile.getOwner() != p) e.discard();
                continue;
            }
            if (Bosses.canPierce(e, p)) continue;
            Vec3d diff = e.getPos().subtract(p.getPos());
            double dist = diff.length();
            if (dist >= radius) continue;
            Vec3d dir = dist < 0.01 ? new Vec3d(1, 0, 0) : diff.normalize();
            Vec3d edge = p.getPos().add(dir.multiply(radius));
            e.requestTeleport(edge.x, edge.y, edge.z);
            e.setVelocity(dir.multiply(0.4));
            e.velocityModified = true;
        }
    }

    private static void sync(ServerPlayerEntity p) {
        int flags = (has(p) ? 1 : 0) | (infinity(p) ? 2 : 0) | (sixEyes(p) ? 4 : 0) | (sukuna(p) ? 8 : 0)
                | (saitama(p) ? 16 : 0) | (ownedCount(p) > 1 ? 32 : 0);
        ServerPlayNetworking.send(p, new StatePayload(flags,
                SELECTED.getOrDefault(p.getUuid(), 0), cooldownSeconds(p)));
    }
}
