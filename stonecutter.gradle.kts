stonecutter active "26.4-fabric"

stonecutter parameters {
	val loader = current.project.substringAfter('-')

	// Version and loader tables of gradle/stonecutter.properties.toml.
	properties {
		load(layout.projectDirectory.file("gradle/stonecutter.properties.toml"))
		tags(current.version, loader)
	}

	// For "//? if fabric {" and "//? if neoforge {" in the sources.
	constants {
		match(loader, "fabric", "neoforge")
	}

	// Renamed classes; each pair is swapped back for versions where the condition is false. Stonecutter also applies them
	// forwards to the 26.x sources, so each left side must not occur in the 26.x code.
	replacements {
		string(current.parsed >= "1.21.11") {
			replace("ResourceLocation", "Identifier")
			replace(".location()", ".identifier()")
			replace("import net.minecraft.Util;", "import net.minecraft.util.Util;")
		}
		string(current.parsed >= "26.1") {
			// Also covers DensityFunctions.
			replace("net.minecraft.world.level.levelgen.DensityFunction", "net.minecraft.world.level.levelgen.densityfunction.DensityFunction")
			// The exclusion zone moved from every placement to the spreading ones.
			replace("import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;",
					"import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;")
			replace("import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement.FrequencyReductionMethod;",
					"import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement.FrequencyReductionMethod;")
			replace("(StructurePlacement.class)", "(AbstractSpreadingStructurePlacement.class)")
			replace("<StructurePlacement.ExclusionZone>", "<AbstractSpreadingStructurePlacement.ExclusionZone>")
			replace("instanceof StructurePlacement ", "instanceof AbstractSpreadingStructurePlacement ")
		}
		string(current.parsed > "26.3") {
			replace("import net.minecraft.world.level.biome.BiomeResolver;", "import net.minecraft.world.level.biome.NoiseBiomeResolver;")
			replace("public BiomeResolver create", "public NoiseBiomeResolver create")
		}
	}
}
