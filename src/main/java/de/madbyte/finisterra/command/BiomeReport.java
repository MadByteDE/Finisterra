package de.madbyte.finisterra.command;

import de.madbyte.finisterra.ServerTexts;
import de.madbyte.finisterra.config.BiomeClimateGroup;
import de.madbyte.finisterra.config.ModBiomeClimate;
import de.madbyte.finisterra.platform.Platform;
import de.madbyte.finisterra.worldgen.FiniteBiomeSource;
import de.madbyte.finisterra.worldgen.biome.BiomeLayout;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/**
 * {@code /finisterra biomes}: the biomes of the island by climate group, sorted by their estimated share, as many per line
 * as fit; the rest of a group shows on hover.
 */
final class BiomeReport {
	private static final String KEY = "commands.finisterra.biomes.";
	/** Estimated width of "+n" after the biomes of a group, see {@link ChatLines#width}. */
	private static final int MORE_WIDTH = 20;

	private BiomeReport() {
	}

	static int send(CommandSourceStack source) {
		Optional<FiniteBiomeSource> biomeSource = FinisterraCommand.finiteBiomeSource(source);
		Optional<BiomeLayout> layout = biomeSource.flatMap(finite -> finite.layouts().current());
		if (layout.isEmpty()) {
			return FinisterraCommand.notFinite(source);
		}
		// On a single-biome island, the land biomes of the layout all count for the single biome.
		Map<String, Integer> counts = new HashMap<>();
		layout.get().cellCounts().forEach((biome, count) -> counts.merge(biomeSource.get().biomeInWorld(biome), count, Integer::sum));
		Map<String, Double> shares = new HashMap<>();
		// The layout estimates with every biome; the ones it leaves out hand their climate to others in the world.
		Set<String> leftOut = layout.get().leftOutBiomes();
		layout.get().estimatedSurfaceShares().forEach((biome, share) -> {
			if (!leftOut.contains(biome)) {
				shares.merge(biomeSource.get().biomeInWorld(biome), share, Double::sum);
			}
		});
		Map<String, ModBiomeClimate> modClimates = biomeSource.get().modBiomeClimates();
		// Biomes without cells of their own count as well, e.g. plains in the lowlands of mountain cells.
		Set<String> biomes = new HashSet<>(counts.keySet());
		biomes.addAll(shares.keySet());
		FinisterraCommand.sendSuccess(source, ServerTexts.translatable(KEY + "header", biomes.size()), false);
		Map<BiomeClimateGroup, List<String>> groups = biomes.stream()
				.sorted(Comparator.comparingDouble((String biome) -> shares.getOrDefault(biome, 0.0)).reversed()
						.thenComparing(Comparator.comparingInt((String biome) -> counts.getOrDefault(biome, 0)).reversed())
						.thenComparing(Comparator.naturalOrder()))
				.collect(Collectors.groupingBy(biome -> BiomeClimateGroup.of(biome, modClimates), () -> new EnumMap<>(BiomeClimateGroup.class),
						Collectors.toList()));
		groups.forEach((group, members) -> FinisterraCommand.sendLine(source, groupLine(group, members, counts, shares)));
		FinisterraCommand.sendLine(source, ChatLines.hint(ServerTexts.translatable(KEY + "hint")));
		return biomes.size();
	}

	private static Component groupLine(BiomeClimateGroup group, List<String> members, Map<String, Integer> counts, Map<String, Double> shares) {
		double groupShare = members.stream().mapToDouble(biome -> shares.getOrDefault(biome, 0.0)).sum();
		Component label = ServerTexts.translatable(KEY + "group." + group.name().toLowerCase(Locale.ROOT))
				.append(String.format(Locale.ROOT, " %.0f %%", 100.0 * groupShare));
		int shown = shownBiomes(label, members, shares);
		List<Component> entries = new ArrayList<>(members.subList(0, shown).stream().map(biome -> entry(biome, counts, shares)).toList());
		if (shown < members.size()) {
			Component rest = ChatLines.joined(members.subList(shown, members.size()).stream().map(biome -> entry(biome, counts, shares)).toList());
			entries.add(ChatLines.withDetails(ChatLines.hint(ServerTexts.translatable(KEY + "more", members.size() - shown)), rest));
		}
		return ChatLines.line(label, color(group), entries);
	}

	/** Name and share; hovering shows cells and mod, clicking puts {@code /locate biome} into the chat field. */
	private static Component entry(String biome, Map<String, Integer> counts, Map<String, Double> shares) {
		Component name = ServerTexts.biomeName(biome);
		String share = percent(shares.getOrDefault(biome, 0.0));
		String namespace = Identifier.parse(biome).getNamespace();
		Component details = ServerTexts.translatable(KEY + "details", name, counts.getOrDefault(biome, 0), share,
				Platform.INSTANCE.modName(namespace).orElse(namespace), biome);
		return Component.empty()
				.append(ChatLines.suggesting(ChatLines.withDetails(name, details), "/locate biome " + biome))
				.append(ChatLines.muted(Component.literal(" " + share)));
	}

	/**
	 * How many biomes of a group fit onto one line, at least one. Names are measured in the server's language, which is the
	 * player's in singleplayer and English on a dedicated server.
	 */
	private static int shownBiomes(Component label, List<String> members, Map<String, Double> shares) {
		int used = ChatLines.width(" ", false) + ChatLines.width(label.getString(), true) + ChatLines.width(": ", false);
		for (int i = 0; i < members.size(); i++) {
			String biome = members.get(i);
			String name = Language.getInstance().getOrDefault(Util.makeDescriptionId("biome", Identifier.parse(biome)), biome);
			int entry = ChatLines.width(name + " " + percent(shares.getOrDefault(biome, 0.0)), false) + (i > 0 ? ChatLines.SEPARATOR_WIDTH : 0);
			int more = i + 1 < members.size() ? ChatLines.SEPARATOR_WIDTH + MORE_WIDTH : 0;
			if (i > 0 && used + entry + more > ChatLines.CHAT_WIDTH) {
				return i;
			}
			used += entry;
		}
		return members.size();
	}

	private static ChatFormatting color(BiomeClimateGroup group) {
		return switch (group) {
			case SNOW -> ChatFormatting.AQUA;
			case COLD -> ChatFormatting.DARK_AQUA;
			case TEMPERATE -> ChatFormatting.GREEN;
			case WARM -> ChatFormatting.GOLD;
			case NEUTRAL -> ChatFormatting.GRAY;
		};
	}

	private static String percent(double share) {
		return String.format(Locale.ROOT, "%.1f", 100.0 * share);
	}
}
