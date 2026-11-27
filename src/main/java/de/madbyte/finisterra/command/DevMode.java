package de.madbyte.finisterra.command;

import de.madbyte.finisterra.VersionCompat;

import java.util.List;
import java.util.function.Predicate;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.Fireworks;

/** Elytra, rockets and effects for exploring a world; the items are marked, so that switching off removes them again. */
final class DevMode {
	private static final String MARK = "finisterra_dev";
	private static final List<Holder<MobEffect>> EFFECTS = List.of(MobEffects.NIGHT_VISION, MobEffects.DOLPHINS_GRACE);
	private static final int ROCKET_STACKS = 2;
	private static final int ROCKET_FLIGHT_DURATION = 3;

	private DevMode() {
	}

	static void enable(ServerPlayer player) {
		removeItems(player);
		ItemStack elytra = marked(new ItemStack(Items.ELYTRA));
		VersionCompat.makeUnbreakable(elytra);
		if (player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) {
			player.setItemSlot(EquipmentSlot.CHEST, elytra);
		} else {
			give(player, elytra);
		}
		for (int i = 0; i < ROCKET_STACKS; i++) {
			ItemStack rockets = marked(new ItemStack(Items.FIREWORK_ROCKET, Items.FIREWORK_ROCKET.getDefaultMaxStackSize()));
			rockets.set(DataComponents.FIREWORKS, new Fireworks(ROCKET_FLIGHT_DURATION, List.of()));
			give(player, rockets);
		}
		EFFECTS.forEach(effect -> player.addEffect(new MobEffectInstance(effect, MobEffectInstance.INFINITE_DURATION, 0, false, false, true)));
	}

	static void disable(ServerPlayer player) {
		removeItems(player);
		EFFECTS.forEach(player::removeEffect);
	}

	private static void removeItems(ServerPlayer player) {
		CompoundTag mark = new CompoundTag();
		mark.putBoolean(MARK, true);
		Predicate<ItemStack> marked = stack -> stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).matchedBy(mark);
		VersionCompat.clearItems(player, marked);
		player.inventoryMenu.broadcastChanges();
	}

	private static ItemStack marked(ItemStack stack) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(MARK, true));
		return stack;
	}

	private static void give(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) {
			VersionCompat.drop(player, stack);
		}
	}
}
