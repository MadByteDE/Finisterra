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
		IslandBiomes biomes = IslandBiomes.of(layout.get(), biomeSource.get());
		FinisterraCommand.sendSuccess(source, ServerTexts.translatable(KEY + "header", biomes.ids().size()), false);
		groups(biomes, biomeSource.get().modBiomeClimates())
				.forEach((group, members) -> FinisterraCommand.sendLine(source, groupLine(group, members, biomes)));
		FinisterraCommand.sendLine(source, ChatLines.hint(ServerTexts.translatable(KEY + "hint")));
		return biomes.ids().size();
	}

	/** The biomes by climate group, each group largest first. */
	private static Map<BiomeClimateGroup, List<String>> groups(IslandBiomes biomes, Map<String, ModBiomeClimate> modClimates) {
		return biomes.ids().stream()
				.sorted(biomes.largestFirst())
				.collect(Collectors.groupingBy(biome -> BiomeClimateGroup.of(biome, modClimates), () -> new EnumMap<>(BiomeClimateGroup.class),
						Collectors.toList()));
	}

	private static Component groupLine(BiomeClimateGroup group, List<String> members, IslandBiomes biomes) {
		double groupShare = members.stream().mapToDouble(biomes::share).sum();
		Component label = ServerTexts.translatable(KEY + "group." + group.name().toLowerCase(Locale.ROOT))
				.append(String.format(Locale.ROOT, " %.0f %%", 100.0 * groupShare));
		int shown = shownBiomes(label, members, biomes);
		List<Component> entries = new ArrayList<>(members.subList(0, shown).stream().map(biome -> entry(biome, biomes)).toList());
		if (shown < members.size()) {
			Component rest = ChatLines.joined(members.subList(shown, members.size()).stream().map(biome -> entry(biome, biomes)).toList());
			entries.add(ChatLines.withDetails(ChatLines.hint(ServerTexts.translatable(KEY + "more", members.size() - shown)), rest));
		}
		return ChatLines.line(label, color(group), entries);
	}

	/** Name and share; hovering shows cells and mod, clicking puts {@code /locate biome} into the chat field. */
	private static Component entry(String biome, IslandBiomes biomes) {
		Component name = ServerTexts.biomeName(biome);
		String share = percent(biomes.share(biome));
		String namespace = Identifier.parse(biome).getNamespace();
		Component details = ServerTexts.translatable(KEY + "details", name, biomes.cells(biome), share,
				Platform.INSTANCE.modName(namespace).orElse(namespace), biome);
		return Component.empty()
				.append(ChatLines.suggesting(ChatLines.withDetails(name, details), "/locate biome " + biome))
				.append(ChatLines.muted(Component.literal(" " + share)));
	}

	/**
	 * How many biomes of a group fit onto one line, at least one. Names are measured in the server's language, which is the
	 * player's in singleplayer and English on a dedicated server.
	 */
	private static int shownBiomes(Component label, List<String> members, IslandBiomes biomes) {
		int used = ChatLines.width(" ", false) + ChatLines.width(label.getString(), true) + ChatLines.width(": ", false);
		for (int i = 0; i < members.size(); i++) {
			String biome = members.get(i);
			String name = Language.getInstance().getOrDefault(Util.makeDescriptionId("biome", Identifier.parse(biome)), biome);
			int entry = ChatLines.width(name + " " + percent(biomes.share(biome)), false) + (i > 0 ? ChatLines.SEPARATOR_WIDTH : 0);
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

	/** Cells and estimated surface share of each biome in the world. */
	private record IslandBiomes(Map<String, Integer> counts, Map<String, Double> shares) {
		static IslandBiomes of(BiomeLayout layout, FiniteBiomeSource biomeSource) {
			// On a single-biome island, the land biomes of the layout all count for the single biome.
			Map<String, Integer> counts = new HashMap<>();
			layout.cellCounts().forEach((biome, count) -> counts.merge(biomeSource.biomeInWorld(biome), count, Integer::sum));
			// The layout estimates with every biome; the ones it leaves out hand their climate to others in the world.
			Set<String> leftOut = layout.leftOutBiomes();
			Map<String, Double> shares = new HashMap<>();
			layout.estimatedSurfaceShares().forEach((biome, share) -> {
				if (!leftOut.contains(biome)) {
					shares.merge(biomeSource.biomeInWorld(biome), share, Double::sum);
				}
			});
			return new IslandBiomes(counts, shares);
		}

		/** Biomes without cells of their own count as well, e.g. plains in the lowlands of mountain cells. */
		Set<String> ids() {
			Set<String> ids = new HashSet<>(counts.keySet());
			ids.addAll(shares.keySet());
			return ids;
		}

		int cells(String biome) {
			return counts.getOrDefault(biome, 0);
		}

		double share(String biome) {
			return shares.getOrDefault(biome, 0.0);
		}

		Comparator<String> largestFirst() {
			return Comparator.comparingDouble(this::share).reversed()
					.thenComparing(Comparator.comparingInt(this::cells).reversed())
					.thenComparing(Comparator.naturalOrder());
		}
	}
}
