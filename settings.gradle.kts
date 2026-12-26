pluginManagement {
	repositories {
		mavenCentral()
		gradlePluginPortal()
		maven("https://maven.fabricmc.net/") { name = "Fabric" }
		maven("https://maven.neoforged.net/releases") { name = "NeoForged" }
		maven("https://maven.kikugie.dev/releases") { name = "KikuGie" }
	}
}

plugins {
	id("dev.kikugie.stonecutter") version "0.10"
	id("dev.kikugie.loom-back-compat") version "0.4.3"
}

// One source tree in src/ for every Minecraft version and loader; each pair is a project under versions/<mc>-<loader>.
stonecutter {
	create(rootProject) {
		// The project and its jars are named after the release; a pre-release or an update of it passes its full version.
		fun match(release: String, minecraft: String, vararg loaders: String) = loaders.forEach {
			version("$release-$it", minecraft).buildscript("gradle/build.$it.gradle.kts")
		}
		match("1.21.1", "1.21.1", "fabric", "neoforge")
		match("26.3", "26.3", "fabric", "neoforge")
		match("26.4", "26.4.1", "fabric", "neoforge")
		vcsVersion = "26.4-fabric"
	}
}

rootProject.name = "finisterra"
