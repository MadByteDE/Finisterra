plugins {
	id("net.neoforged.moddev") version "2.0.148"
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
base.archivesName = "finisterra-neoforge-$release"

apply(from = rootProject.file("gradle/shared.gradle.kts"))

sourceSets.main {
	java.exclude("de/madbyte/finisterra/fabric/**")
	if (legacy) {
		java.exclude(modernOnly)
	} else {
		java.exclude("de/madbyte/finisterra/legacy/**")
	}
}

neoForge {
	version = "${sc.properties["deps.neoforge"]}"

	// Kept apart from the Fabric runs, whose mods folder holds Fabric jars.
	val runRoot = if (sc.current.parsed > "26.3") "run/neoforge" else "run/$minecraft/neoforge"
	runs {
		register("client") {
			client()
			gameDirectory = rootProject.file(runRoot)
			// Under XWayland, SDL3 (MC 26.x) loses OpenGL and the mouse look snaps back; native Wayland avoids both.
			if (System.getenv("XDG_SESSION_TYPE") == "wayland" && System.getenv("SDL_VIDEO_DRIVER") == null) {
				environment("SDL_VIDEO_DRIVER", "wayland")
			}
		}
		register("server") {
			server()
			gameDirectory = rootProject.file(runRoot)
			programArgument("--nogui")
		}
		// Dev-only aids such as the preview export (PreviewExport); never set outside these runs.
		configureEach {
			systemProperty("finisterra.devTools", "true")
			// -PcountInjections: optional injections (require = 0) that find no target fail like the others.
			if (providers.gradleProperty("countInjections").isPresent) systemProperty("mixin.debug.countInjections", "true")
		}
	}

	mods {
		register("finisterra") {
			sourceSet(sourceSets.main.get())
		}
	}
}

dependencies {
	// Minecraft brings JSpecify's annotations from 26.1 on.
	if (legacy) {
		compileOnly("org.jspecify:jspecify:1.0.1")
	}
	// Biome regions of TerraBlender mods; compiled against only.
	compileOnly("maven.modrinth:terrablender:${sc.properties["deps.terrablender"]}")
	// Optional: without it the settings screen is off.
	compileOnly("maven.modrinth:yacl:${sc.properties["deps.yacl"]}")
	runtimeOnly("maven.modrinth:yacl:${sc.properties["deps.yacl"]}")
}

tasks.withType<JavaCompile>().configureEach {
	options.release = java
}

tasks.named("createMinecraftArtifacts") {
	dependsOn("stonecutterGenerate")
}

// The unit tests run in the Fabric projects; without test sources here, IDEs do not look for JUnit either.
sourceSets.test {
	java.setSrcDirs(emptyList<File>())
	resources.setSrcDirs(emptyList<File>())
}

// Console commands (e.g. stop) reach the dev server; the measurement scripts rely on it.
tasks.named<JavaExec>("runServer") {
	standardInput = System.`in`
}

tasks.processResources {
	exclude("fabric.mod.json")
	if (!legacy) {
		exclude("finisterra.legacy.mixins.json")
	}
	val props = mapOf(
		"version" to "${project.version}",
		"minecraft" to "${sc.properties["mod.mc_compat"]}",
		"neoforge" to "${sc.properties["mod.neo_compat"]}",
		"java" to "$java",
		"yacl" to "${sc.properties["deps.yacl"]}".substringBefore('+'),
		"version_mixins" to listOfNotNull("client", if (legacy) "legacy" else null)
				.joinToString("") { "[[mixins]]\nconfig = \"finisterra.$it.mixins.json\"\n" }
	)
	inputs.properties(props)
	filesMatching(listOf("META-INF/neoforge.mods.toml", "*.mixins.json")) {
		expand(props)
	}
}
