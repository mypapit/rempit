package net.mypapit.rempit;

/** Immutable budgets. Density is a stable cutoff, so higher presets retain lower preset placements. */
enum SceneryQuality {
	LOW(400, 50, .22f, .56f, .45f),
	MEDIUM(640, 75, .7f, .82f, .45f),
	HIGH(800, 100, 1f, 1f, .68f),
	PREVIEW(400, 40, .35f, .65f, .45f);

	final int range, density;
	final float motion, lights, shadow;

	SceneryQuality(int range, int density, float motion, float lights, float shadow) {
		this.range = range;
		this.density = density;
		this.motion = motion;
		this.lights = lights;
		this.shadow = shadow;
	}

	static SceneryQuality from(ConfigHelper.EffectsQuality preset, boolean orbit) {
		if (orbit) return PREVIEW;
		switch (preset) {
		case HIGH: return HIGH;
		case LOW: return LOW;
		default: return MEDIUM;
		}
	}

	int limit(boolean landmark) {
		return landmark ? (this == PREVIEW ? 1000 : 1500) : range;
	}

	static int lod(float distance) {
		return distance < 160 ? 0 : distance < 400 ? 1 : 2;
	}

	static float smooth(float distance, float start, float end) {
		float t = Math.max(0, Math.min(1, (distance - start) / (end - start)));
		return t * t * (3 - 2 * t);
	}
}
