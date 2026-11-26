// Settings shared by build.fabric.gradle.kts and build.neoforge.gradle.kts.

// Short commit id of the build, with "-dirty" for uncommitted changes, so that every jar can be traced back to its
// source. Builds outside a git repository or before the first commit go without it.
fun git(vararg command: String): String = providers.exec {
	commandLine(*command)
	isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim() }.getOrElse("")

var commit = git("git", "rev-parse", "--short", "HEAD").takeIf { it.matches(Regex("[0-9a-f]+")) } ?: ""
if (commit.isNotEmpty() && git("git", "status", "--porcelain").isNotEmpty()) {
	commit += "-dirty"
}

configure<JavaPluginExtension> {
	toolchain.languageVersion = JavaLanguageVersion.of(25)
	withSourcesJar()
}

tasks.withType<JavaCompile>().configureEach {
	options.encoding = "UTF-8"
}

// Empty folders that Claude Code's sandbox leaves in source directories.
tasks.withType<AbstractCopyTask>().configureEach {
	exclude("**/.claude/**")
}

tasks.withType<AbstractArchiveTask>().configureEach {
	if (commit.isNotEmpty()) {
		archiveVersion = "${project.version}-$commit"
	}
}

tasks.named<Jar>("jar") {
	// The LGPL builds on the GPL, so both texts ship with the mod, along with the additional terms; the suffix avoids
	// clashes with other mods' files.
	from(rootProject.file("COPYING")) { rename { "${it}_finisterra" } }
	from(rootProject.file("COPYING.LESSER")) { rename { "${it}_finisterra" } }
	from(rootProject.file("ADDITIONAL-TERMS.md")) { rename { "ADDITIONAL-TERMS_finisterra.md" } }
}
