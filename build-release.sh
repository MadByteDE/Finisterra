#!/usr/bin/env bash
# Builds the mod for every Minecraft version and loader, runs the tests, copies the release jars to dist/ and writes their SHA-256 checksums.
set -euo pipefail
cd "$(dirname "$0")"

version=$(sed -n 's/^mod.version = "\(.*\)"/\1/p' gradle/stonecutter.properties.toml)
minecraft_versions=(26.4 26.3 1.21.1)
commit=$(git rev-parse --short HEAD)
# The build names jars by the version only on a clean tree at the release tag; anything else is a snapshot.
if [ -n "$(git status --porcelain)" ] || ! git tag --points-at HEAD | grep -qx "v${version}"; then
	echo "Error: release builds need a clean tree at the tag v${version} (commit chore(release): ${version}, then tag it)." >&2
	exit 1
fi

tasks=()
for minecraft in "${minecraft_versions[@]}"; do
	tasks+=(":${minecraft}-fabric:build" ":${minecraft}-neoforge:build")
done
./gradlew clean "${tasks[@]}"
mkdir -p dist
for minecraft in "${minecraft_versions[@]}"; do
	jars=()
	for loader in fabric neoforge; do
		jar="finisterra-${loader}-${minecraft}-${version}-${commit}.jar"
		cp "versions/${minecraft}-${loader}/build/libs/${jar}" dist/
		jars+=("${jar}")
		echo "Jar: dist/${jar}"
	done

	# For the release notes, so that players can check their download (sha256sum -c).
	checksums="finisterra-${minecraft}-${version}-${commit}.sha256"
	(cd dist && sha256sum "${jars[@]}" > "${checksums}")
	echo "Checksums: dist/${checksums}"
	cat "dist/${checksums}"
done
