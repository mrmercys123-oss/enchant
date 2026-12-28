package com.example.moreenchants;

import net.minecraft.block.BlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

/** Вся логика работает только на сервере, в его основном потоке. */
public final class BreakHandler {
	private record Face(BlockPos pos, Direction side) {}

	private static final Map<ServerPlayerEntity, Face> FACES = new WeakHashMap<>();
	private static boolean breakingArea;
	private static ServerPlayerEntity magnetPlayer;

	private BreakHandler() {}

	public static void rememberFace(ServerPlayerEntity player, BlockPos pos, Direction side) {
		FACES.put(player, new Face(pos.toImmutable(), side));
	}

	/** Игрок, которому сейчас притягиваются дроп и опыт, или null. */
	public static ServerPlayerEntity magnetPlayer() {
		return magnetPlayer;
	}

	public static boolean handle(ServerPlayerEntity player, BlockPos pos, BooleanSupplier vanillaBreak) {
		// Дополнительные блоки ломаются как обычные и не запускают новое 3x3
		if (breakingArea) {
			return vanillaBreak.getAsBoolean();
		}

		ItemStack tool = player.getMainHandStack();
		boolean magnet = !player.isCreative() && has(tool, MoreEnchants.MAGNET);
		boolean drill = !player.isSneaking()
				&& has(tool, MoreEnchants.DRILL)
				&& canDrill(player.getServerWorld(), pos, tool);
		// Грань определяем до разрушения центрального блока
		Direction side = drill ? findSide(player, pos) : null;

		ServerPlayerEntity previous = magnetPlayer;
		magnetPlayer = magnet ? player : null;
		try {
			boolean broken = vanillaBreak.getAsBoolean();
			if (broken && drill) {
				breakArea(player, pos, side, tool);
			}
			return broken;
		} finally {
			magnetPlayer = previous;
		}
	}

	private static void breakArea(ServerPlayerEntity player, BlockPos center, Direction side, ItemStack tool) {
		ServerWorld world = player.getServerWorld();
		breakingArea = true;
		try {
			for (int a = -1; a <= 1; a++) {
				for (int b = -1; b <= 1; b++) {
					if (a == 0 && b == 0) continue;
					// Кирка сломалась или сменилась
					if (tool.isEmpty() || player.getMainHandStack() != tool) return;

					BlockPos target = switch (side.getAxis()) {
						case X -> center.add(0, a, b);
						case Y -> center.add(a, 0, b);
						case Z -> center.add(a, b, 0);
					};
					if (canDrill(world, target, tool) && world.canPlayerModifyAt(player, target)) {
						// Ванильное разрушение: Удача, Шёлковое касание, прочность, опыт, приваты
						player.interactionManager.tryBreakBlock(target);
					}
				}
			}
		} finally {
			breakingArea = false;
		}
	}

	private static boolean canDrill(ServerWorld world, BlockPos pos, ItemStack tool) {
		BlockState state = world.getBlockState(pos);
		return !state.isAir()
				&& !state.hasBlockEntity() // сундуки, печи, спавнеры и т. п.
				&& state.getHardness(world, pos) >= 0 // бедрок и другие неразрушимые
				&& state.isIn(BlockTags.PICKAXE_MINEABLE)
				&& tool.isSuitableFor(state);
	}

	private static Direction findSide(ServerPlayerEntity player, BlockPos pos) {
		Face face = FACES.get(player);
		if (face != null && face.pos().equals(pos)) return face.side();

		HitResult hit = player.raycast(player.getBlockInteractionRange() + 1.0, 1.0F, false);
		if (hit instanceof BlockHitResult blockHit && blockHit.getBlockPos().equals(pos)) {
			return blockHit.getSide();
		}
		return Direction.getFacing(player.getRotationVec(1.0F)).getOpposite();
	}

	private static boolean has(ItemStack stack, RegistryKey<Enchantment> key) {
		return stack.getEnchantments().getEnchantments().stream().anyMatch(entry -> entry.matchesKey(key));
	}
}
