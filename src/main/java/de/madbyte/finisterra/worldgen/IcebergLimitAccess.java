package de.madbyte.finisterra.worldgen;

import de.madbyte.finisterra.config.FiniteWorldSettings;

/** Lets the surface system of a finite world keep frozen ocean icebergs out of the ocean margin (see {@link SeamFilter#icebergScale}). */
public interface IcebergLimitAccess {
	void finisterra$limitIcebergs(FiniteWorldSettings settings);
}
