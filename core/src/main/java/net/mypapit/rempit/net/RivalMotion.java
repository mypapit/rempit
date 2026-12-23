/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

/**
 * Turns the other rider's delayed positions into where that bike should be now. Between
 * messages the bike keeps its speed and follows the road, because a superbike covers 70 units
 * during the 350 ms that a weak link can take. Wrong guesses are corrected gradually.
 */
public final class RivalMotion {
	/** Seconds guessed at full trust. Beyond this the bike eases to a stop. */
	private static final float TRUST = .45f, EASE = .3f;
	/** Seconds for a rider who points across the road to straighten up. */
	private static final float STRAIGHTEN = .35f;
	/** Seconds over which about two thirds of an error is corrected. */
	private static final float BLEND = .15f;
	/** Errors larger than this are a jump, not a wrong guess. */
	private static final float SNAP = 80;
	/** Faster than any bike, so not a slide. */
	private static final float MAX_SLIDE = 250;

	private final RaceCourse course;
	private RaceState last;
	private float drawnAt;
	private float errorX, errorZ, errorHeading;
	private float guessX, guessZ, guessHeading, guessDistance;
	/** Speed of a fallen bike, in units per second. */
	private float slideX, slideZ;

	/** Where to draw the bike. The heading is in degrees. */
	public float x, z, heading, lean, pitch, speed, distance;

	public RivalMotion(RaceCourse course) {
		this.course = course;
	}

	/** Takes a new message. Late ones that arrive after a newer one are ignored. */
	public void add(RaceState s) {
		if (last != null && s.time <= last.time) return;
		boolean first = last == null, recovered = !first && last.is(RaceState.CRASHED) && !s.is(RaceState.CRASHED);
		slideX = slideZ = 0;
		if (!first && s.is(RaceState.CRASHED)) measureSlide(last, s);
		last = s;
		// Compared at the moment of the last drawing, or the bike's own movement would count as an error.
		guess(drawnAt);
		errorX = x - guessX;
		errorZ = z - guessZ;
		errorHeading = wrapDegrees(heading - guessHeading);
		if (first || recovered || errorX * errorX + errorZ * errorZ > SNAP * SNAP) {
			errorX = errorZ = errorHeading = 0;
			lean = s.lean;
			pitch = s.pitch;
		}
	}

	/** Fallen bikes report no speed, and they slide in any direction. */
	private void measureSlide(RaceState from, RaceState to) {
		float seconds = (to.time - from.time) / 1000f;
		float vx = (to.x - from.x) / seconds, vz = (to.z - from.z) / seconds;
		if (vx * vx + vz * vz > MAX_SLIDE * MAX_SLIDE) return;
		slideX = vx;
		slideZ = vz;
	}

	/** @param now race time in seconds */
	public void update(float now, float delta) {
		if (last == null) return;
		drawnAt = now;
		guess(now);
		float keep = (float) Math.exp(-delta / BLEND);
		errorX *= keep;
		errorZ *= keep;
		errorHeading *= keep;
		x = guessX + errorX;
		z = guessZ + errorZ;
		heading = guessHeading + errorHeading;
		distance = guessDistance;
		float follow = 1 - (float) Math.exp(-delta / .08f);
		lean += (last.lean - lean) * follow;
		pitch += (last.pitch - pitch) * follow;
		speed += (last.speed - speed) * follow;
	}

	/** Null until the first message. */
	public RaceState last() {
		return last;
	}

	private void guess(float now) {
		guessX = last.x;
		guessZ = last.z;
		guessHeading = last.heading;
		guessDistance = last.distance;
		// Slightly negative when the clocks disagree: then step back instead of jumping ahead.
		float age = Math.max(-.2f, now - last.time / 1000f);
		if (age > TRUST) age = TRUST + EASE * (1 - (float) Math.exp((TRUST - age) / EASE));
		if (last.is(RaceState.CRASHED)) {
			// It loses about two thirds of its speed every second.
			float slid = 1 - (float) Math.exp(-age);
			guessX += slideX * slid;
			guessZ += slideZ * slid;
			return;
		}
		if (last.speed == 0) return;

		float side = course.side(last.distance, last.x, last.z);
		course.at(last.distance, side);
		float fromX = course.outX, fromZ = course.outZ, road = course.outHeading;
		float across = RaceCourse.wrap((float) Math.toRadians(last.heading) - road);
		float straighter = (float) Math.exp(-age / STRAIGHTEN);
		guessDistance = last.distance + last.speed * age * (float) Math.cos(across);
		float drift = last.speed * (float) Math.sin(across) * STRAIGHTEN * (1 - straighter);
		course.at(guessDistance, RaceCourse.clampSide(side + drift));
		// Only the movement comes from the course, so the guess starts exactly at the reported place.
		guessX += course.outX - fromX;
		guessZ += course.outZ - fromZ;
		guessHeading = (float) Math.toDegrees(course.outHeading + across * straighter);
	}

	private static float wrapDegrees(float a) {
		return a - 360 * Math.round(a / 360);
	}
}
