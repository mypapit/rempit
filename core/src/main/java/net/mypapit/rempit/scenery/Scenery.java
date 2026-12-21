/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.scenery;

import net.mypapit.rempit.track.CircuitPreset;

/**
 * Visual environment around the track: sky, distant hills, skyline ring, ground and fog.
 * Scenery is cosmetic only. It never changes the track, physics, ghosts or leaderboards.
 *
 * Theme textures live in data/scenery/ and are produced by tools/scenery/gen_scenery.py.
 * {@link #STREET} keeps the original Motoman assets.
 */
public enum Scenery {
	STREET("Bandar Lama", "The original street circuit look", null, null,
			0.62f, 0.72f, 0.86f, 0.00055f,
			0.03f, 0.04f, 0.09f, 0.0014f),
	PESISIR("Jambatan Pesisir", "Coastal causeway at golden hour", "pesisir", "data/scenery/pesisir_ground.jpg",
			0.93f, 0.70f, 0.55f, 0.00060f,
			0.02f, 0.04f, 0.10f, 0.0012f),
	FLYOVER_KL("Flyover KL", "City lights and jerebu haze", "flyover", "data/scenery/flyover_ground.jpg",
			0.74f, 0.72f, 0.66f, 0.00085f,
			0.11f, 0.07f, 0.09f, 0.0016f);

	/** Sky face names, in the order {@link #skyFacePath(String)} expects. Match skybox.mtl materials. */
	public static final String[] SKY_FACES = { "Front", "Back", "Left", "Right", "Top" };

	public final String displayName;
	public final String tagline;
	/** File prefix in data/scenery/, or null for the original assets. */
	public final String assetPrefix;
	/** Ground texture path, or null for the original tile texture. */
	public final String groundTexture;
	public final float dayFogR, dayFogG, dayFogB, dayFogDensity;
	public final float nightFogR, nightFogG, nightFogB, nightFogDensity;

	Scenery(String displayName, String tagline, String assetPrefix, String groundTexture,
			float dayFogR, float dayFogG, float dayFogB, float dayFogDensity,
			float nightFogR, float nightFogG, float nightFogB, float nightFogDensity) {
		this.displayName = displayName;
		this.tagline = tagline;
		this.assetPrefix = assetPrefix;
		this.groundTexture = groundTexture;
		this.dayFogR = dayFogR;
		this.dayFogG = dayFogG;
		this.dayFogB = dayFogB;
		this.dayFogDensity = dayFogDensity;
		this.nightFogR = nightFogR;
		this.nightFogG = nightFogG;
		this.nightFogB = nightFogB;
		this.nightFogDensity = nightFogDensity;
	}

	public boolean usesOriginalAssets() {
		return assetPrefix == null;
	}

	/** Path of a skybox face texture (face is one of {@link #SKY_FACES}), or null for the original. */
	public String skyFacePath(String face) {
		if (assetPrefix == null) return null;
		return "data/scenery/" + assetPrefix + "_sky_" + face.toLowerCase(java.util.Locale.US) + ".jpg";
	}

	public String hillsTexture() {
		return assetPrefix == null ? null : "data/scenery/" + assetPrefix + "_hills.jpg";
	}

	/** Road and barrier atlas with this theme's barrier pattern, or null for the original. */
	public String trackTexture() {
		return assetPrefix == null ? null : "data/scenery/" + assetPrefix + "_track.jpg";
	}

	public String skylineTexture() {
		return assetPrefix == null ? null : "data/scenery/" + assetPrefix + "_skyline.png";
	}

	/** Window and rooftop emission map in the same UV space as buildings.obj. */
	public String skylineLights() {
		return "data/scenery/" + (assetPrefix == null ? "street" : assetPrefix) + "_lights.png";
	}

	/** Scenery picked by the "Auto" choice for a circuit. */
	public static Scenery autoFor(CircuitPreset circuit) {
		if (circuit == null) return STREET;
		switch (circuit) {
		case HIGHWAY:
			return PESISIR;
		case CITY:
		case CLASSIC:
			return FLYOVER_KL;
		case STUNT_STRIP:
		case TOUGE:
		case GRAND_PRIX:
		default:
			return STREET;
		}
	}

	/** Stored choice ("AUTO" or an enum name) resolved for a circuit. */
	public static Scenery resolve(String storedChoice, CircuitPreset circuit) {
		Scenery s = fromStoredName(storedChoice);
		return s != null ? s : autoFor(circuit);
	}

	/** Parses a stored enum name. Returns null for "AUTO", unknown values or null. */
	public static Scenery fromStoredName(String raw) {
		if (raw != null) {
			for (Scenery s : values()) {
				if (s.name().equals(raw.trim())) return s;
			}
		}
		return null;
	}
}
