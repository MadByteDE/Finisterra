plugins {
	// Loom with Mojang mappings for obfuscated versions (1.21.1), plain Loom for 26.x.
	id("dev.kikugie.loom-back-compat")
}

val minecraft = sc.current.version
// The project is <release>-<loader>; one jar covers all updates of a release (26.4 and 26.4.1).
val release = sc.current.project.substringBeforeLast('-')
val java = if (sc.current.parsed >= "26.1") 25 else 21
// Code that only 1.21.1 needs lives in the package de.madbyte.finisterra.legacy.
val legacy = sc.current.parsed < "26.1"
// 26.x classes whose API 1.21.1 lacks; their 1.21.1 counterparts live in the legacy package.
val modernOnly = listOf("CaveAquiferExclusion", "ColumnSampler", "ReplacedReference", "WindowSampler").map { "de/madbyte/finisterra/worldgen/density/$it.java" }

version = "${sc.properties["mod.version"]}"
// <modid>-<loader>-<minecraft version>-<mod version>-<commit>.jar; between releases <mod version> is "<last release>-snapshot"
base.archivesName = "finisterra-fabric-$release"

apply(from = rootProject.file("gradle/shared.gradle.kts"))

loom {
	fabricModJsonPath = rootProject.file("src/main/resources/fabric.mod.json")

	// The newest version shares run/ in the project root with the measurement scripts.
	val runRoot = if (sc.current.parsed > "26.3") "run" else "run/$minecraft/fabric"
	runConfigs.configureEach {
		runDir = rootProject.file(runRoot).relativeTo(projectDir).path
		// Dev-only aids such as the preview export (PreviewExport); never set outside these runs.
		property("finisterra.devTools", "true")
		// -PcountInjections: optional injections (require = 0) that find no target fail like the others.
		if (providers.gradleProperty("countInjections").isPresent) property("mixin.debug.countInjections", "true")
	}
	runConfigs.named("client") {
		// Under XWayland, SDL3 (MC 26.x) loses OpenGL and the mouse look snaps back; native Wayland avoids both.
		if (System.getenv("XDG_SESSION_TYPE") == "wayland" && System.getenv("SDL_VIDEO_DRIVER") == null) {
			environmentVariable("SDL_VIDEO_DRIVER", "wayland")
		}
	}
}

sourceSets.main {
	java.exclude("de/madbyte/finisterra/neoforge/**")
	if (legacy) {
		java.exclude(modernOnly)
	} else {
		java.exclude("de/madbyte/finisterra/legacy/**")
	}
}

dependencies {
	minecraft("com.mojang:minecraft:$minecraft")
	loomx.applyMojangMappings()
	modImplementation("net.fabricmc:fabric-loader:${sc.properties["deps.fabric_loader"]}")
	modImplementation("net.fabricmc.fabric-api:fabric-api:${sc.properties["deps.fabric_api"]}")
	// Biome regions of TerraBlender mods; compiled against only.
	modCompileOnly("maven.modrinth:terrablender:${sc.properties["deps.terrablender"]}")
	// Optional: without it the settings screen is off.
	modCompileOnly("maven.modrinth:yacl:${sc.properties["deps.yacl"]}")
	modLocalRuntime("maven.modrinth:yacl:${sc.properties["deps.yacl"]}")
	// YACL nests its JSON parsers, which the remapped jar no longer declares (1.21.1).
	if (legacy) {
		localRuntime("org.quiltmc.parsers:json:0.2.1")
		localRuntime("org.quiltmc.parsers:gson:0.2.1")
	}

	// Minecraft brings JSpecify's annotations from 26.1 on.
	if (legacy) {
		compileOnly("org.jspecify:jspecify:1.0.0")
	}

	testImplementation(platform("org.junit:junit-bom:${sc.properties["deps.junit"]}"))
	testImplementation("org.junit.jupiter:junit-jupiter")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
	options.release = java
}

tasks.test {
	useJUnitPlatform()
}

tasks.processResources {
	exclude("META-INF/neoforge.mods.toml")
	// The legacy config stays listed in the file itself, which Loom reads as JSON while configuring; its leading comma keeps
	// the list valid without the line.
	if (!legacy) {
		val unused = "finisterra.legacy.mixins.json"
		exclude(unused)
		filesMatching("fabric.mod.json") {
			filter { line -> if (line.contains(unused)) null else line }
		}
	}
	val props = mapOf(
		"version" to "${project.version}",
		"minecraft" to "${sc.properties["mod.mc_compat"]}",
		"loader" to "${sc.properties["mod.loader_compat"]}",
		"java" to "$java",
		"yacl" to "${sc.properties["deps.yacl"]}".substringBefore('+')
	)
	inputs.properties(props)
	filesMatching(listOf("fabric.mod.json", "*.mixins.json")) {
		expand(props)
	}
}
