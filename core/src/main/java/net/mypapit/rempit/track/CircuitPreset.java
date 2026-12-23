/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.track;

/**
 * Selectable circuit layouts. Each preset tunes the procedural generator so the same seed
 * gives a different style of road. Segment size and width stay fixed, so the renderer,
 * physics barriers and minimap work unchanged for every preset.
 */
public enum CircuitPreset {
	CLASSIC("Classic Circuit", "The original street loop", 500, 0.30f, 90f, 75f),
	HIGHWAY("Highway Sprint", "Long straights, fast sweepers", 640, 0.70f, 42f, 40f),
	TOUGE("Touge Hairpins", "Tight switchbacks, brake hard", 420, 0.06f, 90f, 88f),
	STUNT_STRIP("Stunt Strip", "Short and open, built for tricks", 260, 0.55f, 55f, 50f),
	GRAND_PRIX("GP Circuit", "Straights, hairpins and chicanes", 520, 0.30f, 90f, 75f, TrackGenerator.Layout.GRAND_PRIX),
	CITY("City Circuit", "City blocks and gentle bends", 480, 0.5f, 12f, 12f, TrackGenerator.Layout.CITY);

	public final String displayName;
	public final String tagline;
	public final float trackLen;
	public final float turnAngleZeroFactor;
	public final float maxTurnAngle;
	public final float sharpAngleReference;
	private final TrackGenerator.Layout layout;

	CircuitPreset(String displayName, String tagline, float trackLen, float turnAngleZeroFactor,
			float maxTurnAngle, float sharpAngleReference) {
		this(displayName, tagline, trackLen, turnAngleZeroFactor, maxTurnAngle, sharpAngleReference, TrackGenerator.Layout.RANDOM);
	}

	CircuitPreset(String displayName, String tagline, float trackLen, float turnAngleZeroFactor,
			float maxTurnAngle, float sharpAngleReference, TrackGenerator.Layout layout) {
		this.layout = layout;
		this.displayName = displayName;
		this.tagline = tagline;
		this.trackLen = trackLen;
		this.turnAngleZeroFactor = turnAngleZeroFactor;
		this.maxTurnAngle = maxTurnAngle;
		this.sharpAngleReference = sharpAngleReference;
	}

	/** Creates a race generator for this preset and seed. */
	public TrackGenerator createGenerator(int seed) {
		TrackGenerator tg = new TrackGenerator();
		tg.random = new BasicRandom(seed);
		tg.trackDataRandomSeed = seed;
		tg.trackLen = trackLen;
		tg.turnAngleZeroFactor = turnAngleZeroFactor;
		tg.maxTurnAngle = maxTurnAngle;
		tg.sharpAngleReference = sharpAngleReference;
		tg.layout = layout;
		tg.segLen = 2;
		tg.segWidth = 1;
		tg.segPad = 0.5f;
		return tg;
	}

	/** Stunt Show uses a sprint distance. Leave the full Time Attack route and ghosts intact. */
	public TrackGenerator createStuntGenerator(int seed) {
		TrackGenerator tg = createGenerator(seed);
		tg.trackLen *= 0.25f;
		return tg;
	}

	/** Two-player races: half the Time Attack route, about a minute or two of riding. */
	public TrackGenerator createDuelGenerator(int seed) {
		TrackGenerator tg = createGenerator(seed);
		tg.trackLen *= 0.5f;
		return tg;
	}

	/** Short generator for the title screen backdrop: same style, a fraction of the length. */
	public TrackGenerator createPreviewGenerator(int seed) {
		TrackGenerator tg = createGenerator(seed);
		tg.trackLen = 60;
		return tg;
	}

	public static CircuitPreset fromStoredName(String raw) {
		if (raw != null) {
			for (CircuitPreset c : values()) {
				if (c.name().equals(raw.trim())) return c;
			}
		}
		return null;
	}
}
