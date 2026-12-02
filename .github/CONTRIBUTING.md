# Contributing to Finisterra

Thanks for your interest in Finisterra! Bug reports, ideas and pull requests are welcome.

## Reporting a problem

- Include the Minecraft version, the loader (Fabric or NeoForge), the Finisterra version and your other mods.
- For worldgen issues, add the seed, the island size and the coordinates (F3), ideally with a screenshot. `/finisterra info` shows the world's settings and warnings.
- Check [COMPATIBILITY.md](../docs/COMPATIBILITY.md) first; known limits with other mods are listed there.

## Pull requests

- Read [AGENTS.md](../AGENTS.md) first. It is the development reference: architecture, rules that must not be broken, and links to the detailed docs in `docs/agents/`.
- Open an issue before larger changes, so we can agree on the approach first. The mod deliberately stays lean: small, focused changes are much easier to accept than large additions.
- Build and test with a Java 25 JDK: `./gradlew build` must pass.
- Code, comments and docs are in English. Commit messages follow [Conventional Commits](https://www.conventionalcommits.org/), e.g. `fix(worldgen): …`.
- Only contribute code you wrote yourself or may contribute under the license below; do not copy code from other mods.
- Finisterra is an AI-assisted project. Contributions must not add support for, or content from, Terralith or other projects of Stardust Labs, whose license does not allow their works to be used in such projects.

## License of contributions

Finisterra is licensed under the [LGPL-3.0-only](../COPYING.LESSER) with [additional terms](../ADDITIONAL-TERMS.md). By submitting a contribution, you agree that it is licensed under the same terms.

The additional terms only concern distributing modified versions of Finisterra (keeping the author attribution, marking the changes, using a different name). They put no extra duties on contributing to Finisterra itself. Your contributions stay credited to you in the project's history.
