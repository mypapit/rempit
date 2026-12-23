/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

import java.util.List;

import net.mypapit.rempit.track.TrackSegment;

/** The middle of the road as one line, to measure progress and to follow bends. */
public final class RaceCourse {
	/** Half the road. Riders cannot get past the rails. */
	private static final float EDGE = 40;

	private final float[] x, z, heading, bend;
	private final float length;

	/** Result of {@link #at}. The heading is in radians. */
	float outX, outZ, outHeading;

	public RaceCourse(List<TrackSegment> road, float scale) {
		int n = road.size();
		x = new float[n + 1];
		z = new float[n + 1];
		heading = new float[n];
		bend = new float[n + 1];
		for (int i = 0; i < n; i++) {
			TrackSegment s = road.get(i);
			x[i] = s.x1 * scale;
			z[i] = s.y1 * scale;
			heading[i] = (float) Math.atan2(s.x2 - s.x1, s.y2 - s.y1);
			if (i > 0) bend[i] = wrap(heading[i] - heading[i - 1]);
		}
		TrackSegment last = road.get(n - 1);
		x[n] = last.x2 * scale;
		z[n] = last.y2 * scale;
		// All circuit generators use segments of one length.
		length = (float) Math.hypot(x[1] - x[0], z[1] - z[0]);
	}

	/** Distance along the course of a point beside the given segment. */
	public float distance(int segment, float px, float pz) {
		int i = Math.max(0, Math.min(heading.length - 1, segment));
		float along = (float) ((px - x[i]) * Math.sin(heading[i]) + (pz - z[i]) * Math.cos(heading[i]));
		return i * length + Math.max(0, Math.min(length, along));
	}

	/** How far right of the middle a point is. */
	float side(float distance, float px, float pz) {
		at(distance, 0);
		float side = (float) ((px - outX) * Math.cos(outHeading) - (pz - outZ) * Math.sin(outHeading));
		return clampSide(side);
	}

	static float clampSide(float side) {
		return Math.max(-EDGE, Math.min(EDGE, side));
	}

	/** The point {@code side} units right of the middle. The heading turns smoothly through each bend. */
	void at(float distance, float side) {
		int i = Math.max(0, Math.min(heading.length - 1, (int) Math.floor(distance / length)));
		float t = distance / length - i;
		float turn = Math.max(-.5f, Math.min(.5f, t - .5f));
		outHeading = heading[i] + turn * bend[turn < 0 ? i : i + 1];
		outX = x[i] + (x[i + 1] - x[i]) * t + side * (float) Math.cos(outHeading);
		outZ = z[i] + (z[i + 1] - z[i]) * t - side * (float) Math.sin(outHeading);
	}

	static float wrap(float radians) {
		return (float) Math.atan2(Math.sin(radians), Math.cos(radians));
	}
}
