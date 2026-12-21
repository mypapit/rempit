/* Rempit! © 2026 Mohammad Hafiz bin Ismail. GPL-3.0. */
package net.mypapit.rempit;

/** Angles in degrees. The dead zone is relative to the rider's neutral grip. */
final class TiltCalibration {
	static final TiltCalibration DEFAULT = new TiltCalibration(0, 0, 22.5f);
	final float centre, dead, full;

	TiltCalibration(float centre, float dead, float full) {
		this.centre = clamp(centre, -60, 60, 0);
		this.dead = clamp(dead, 0, 10, 0);
		this.full = clamp(full, this.dead + 2.5f, 45, 22.5f);
	}

	private static float clamp(float value, float min, float max, float fallback) {
		return Float.isFinite(value) ? Math.max(min, Math.min(max, value)) : fallback;
	}

	float steer(float angle) {
		float relative = angle - centre;
		return Math.signum(relative) * Math.min(1, Math.max(0, (Math.abs(relative) - dead) / (full - dead)));
	}

	/** Reject motion over the entire sample, including the first and last readings. */
	static final class Capture {
		private float min = Float.POSITIVE_INFINITY, max = Float.NEGATIVE_INFINITY, sum, elapsed;
		private int count;

		boolean add(float angle, float dt) {
			min = Math.min(min, angle);
			max = Math.max(max, angle);
			sum += angle;
			count++;
			elapsed += Math.min(.1f, dt);
			return elapsed >= .55f && count >= 6;
		}

		boolean stable() { return count >= 6 && max - min <= 2f && min >= -60 && max <= 60; }
		float mean() { return sum / count; }
	}
}
