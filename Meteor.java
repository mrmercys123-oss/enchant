package com.example.gojo;

import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class Meteor {
    private static final int GOJO_DELAY = 20 * 60;       // метеорит Годжо: через 1 минуту
    private static final int SUKUNA_DELAY = 20 * 60 * 2; // метеорит Сукуны: через 2 минуты
    private static final String GOJO_TAG = "gojo_meteor_eye";
    private static final String SUKUNA_TAG = "gojo_meteor_sukuna";
    private static final String SAITAMA_TAG = "gojo_meteor_saitama";
    private static final Map<UUID, Integer> TIMERS = new HashMap<>();

    static void clear() { TIMERS.clear(); }

    static void tick(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        if (world.getRegistryKey() != World.OVERWORLD || player.isSpectator()) return;
        boolean gojoDone = player.getCommandTags().contains(GOJO_TAG);
        boolean sukunaDone = player.getCommandTags().contains(SUKUNA_TAG);
        // Метеорит Сайтамы: после победы над драконом, когда игрок в обычном мире
        if (player.age % 100 == 0 && !player.getCommandTags().contains(SAITAMA_TAG) && killedDragon(player)) {
            drop(player, world, 2);
        }
        if (gojoDone && sukunaDone) return;

        int time = TIMERS.merge(player.getUuid(), 1, Integer::sum);
        if (!gojoDone && time >= GOJO_DELAY) drop(player, world, 0);
        if (!sukunaDone && time >= SUKUNA_DELAY) drop(player, world, 1);
    }

    private static void drop(ServerPlayerEntity player, ServerWorld world, int hero) {
        double angle = world.random.nextDouble() * Math.PI * 2;
        int distance = 80 + world.random.nextInt(71); // 80..150 блоков
        int x = player.getBlockX() + (int) (Math.cos(angle) * distance);
        int z = player.getBlockZ() + (int) (Math.sin(angle) * distance);
        world.getChunk(x >> 4, z >> 4); // прогружаем чанк
        int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;

        ItemStack relic = heroItem(hero);
        Block rock = hero == 1 ? Blocks.NETHERRACK : hero == 2 ? Blocks.YELLOW_TERRACOTTA : Blocks.BLACKSTONE;
        BlockPos chestPos = impact(world, new BlockPos(x, y, z), rock, relic);

        player.addCommandTag(new String[]{GOJO_TAG, SUKUNA_TAG, SAITAMA_TAG}[hero]);
        world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(),
                SoundCategory.AMBIENT, 2.0f, 0.5f);
        String title = new String[]{"§b☄ Метеорит Годжо упал!", "§c☄ Метеорит Сукуны упал!",
                "§e☄ Метеорит Сайтамы упал!"}[hero];
        player.sendMessage(Text.literal(title + " Координаты: X=" + chestPos.getX()
                + " Y=" + chestPos.getY() + " Z=" + chestPos.getZ()), false);
    }

    private static boolean killedDragon(ServerPlayerEntity player) {
        AdvancementEntry entry = player.getServer().getAdvancementLoader()
                .get(Identifier.ofVanilla("end/kill_dragon"));
        return entry != null && player.getAdvancementTracker().getProgress(entry).isDone();
    }

    /** 0 Годжо, 1 Сукуна, 2 Сайтама. Нужен и метеоритам, и креативному меню. */
    static ItemStack heroItem(int hero) {
        return switch (hero) {
            case 0 -> relic(Items.ENDER_EYE, "gojo_eye", "§bОко Шести Глаз");
            case 1 -> relic(Items.BONE, "sukuna_finger", "§cПроклятый палец");
            default -> relic(Items.LEATHER, "saitama_glove", "§eПерчатка Сайтамы");
        };
    }

    private static BlockPos impact(ServerWorld world, BlockPos ground, Block rock, ItemStack relic) {
        int r = 4;
        for (BlockPos p : BlockPos.iterate(ground.add(-r, -r, -r), ground.add(r, r, r))) {
            double d = Math.sqrt(p.getSquaredDistance(ground));
            if (d > r || world.getBlockState(p).isOf(Blocks.BEDROCK)) continue;
            if (p.getY() > ground.getY() - 3) {
                world.setBlockState(p, Blocks.AIR.getDefaultState());
            } else {
                world.setBlockState(p, (world.random.nextBoolean()
                        ? Blocks.MAGMA_BLOCK : rock).getDefaultState());
            }
        }
        BlockPos chestPos = ground.down(2);
        world.setBlockState(chestPos.down(), Blocks.CRYING_OBSIDIAN.getDefaultState());
        world.setBlockState(chestPos, Blocks.CHEST.getDefaultState());
        if (world.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            chest.setStack(13, relic);
        }
        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER,
                ground.getX(), ground.getY(), ground.getZ(), 3, 2, 1, 2, 0);
        return chestPos;
    }

    private static ItemStack relic(Item item, String key, String name) {
        ItemStack stack = new ItemStack(item);
        NbtCompound nbt = new NbtCompound();
        nbt.putBoolean(key, true);
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(name));
        return stack;
    }
}
