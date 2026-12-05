package de.madbyte.finisterra.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

/** Reads the internals of biome mods that have no API for their requests, with no compile dependency on them. */
final class ModInternals {
	private ModInternals() {
	}

	static Object field(Class<?> owner, String name, Object instance) throws ReflectiveOperationException {
		Field field = owner.getDeclaredField(name);
		field.setAccessible(true);
		return field.get(instance);
	}

	static Object component(Object record, String name) throws ReflectiveOperationException {
		Method accessor = record.getClass().getDeclaredMethod(name);
		accessor.setAccessible(true);
		return accessor.invoke(record);
	}

	@SuppressWarnings("unchecked")
	static ResourceKey<Biome> biomeKey(Object key) {
		return (ResourceKey<Biome>) key;
	}
}
