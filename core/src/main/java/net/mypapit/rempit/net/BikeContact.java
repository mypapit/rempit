/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

/**
 * A gentle shove between the two bikes. Each phone moves only its own bike and the other phone
 * does the same, so nobody is thrown by a hit that their own screen did not show.
 */
public final class BikeContact {
	/** Between the middles of two touching bikes: end to end, and side by side. */
	static final float LENGTH = 5.5f, WIDTH = 2.6f;
	/** Sideways speed per unit of overlap, and its limit, in units per second. */
	private static final float STIFFNESS = 7, MAX_PUSH = 12;
	/** Speed lost per second: to rubbing, and by a bike that runs into the back of the other. */
	private static final float RUB = 4, BUMP = 45;
	/** Seconds for the push to build up and fade, so that small position errors do not shake the bike. */
	private static final float SMOOTH = .08f;
	/** Age in seconds of the last message at which contact starts to weaken, and at which it ends. */
	private static final float FRESH = .15f, STALE = .35f;
	/** Nobody is pushed further out than this. The rail is at 40. */
	static final float SAFE_SIDE = 34;

	private final RaceCourse course;
	private final int tie;
	private float push;

	/** Velocity to add to the own bike, in units per second. */
	public float pushX, pushZ;
	/** Speed that the own bike loses, in units per second squared. */
	public float drag;
	/** How much the bikes overlap: 0 is no contact, 1 is one inside the other. */
	public float depth;

	/** @param host decides who goes left when the bikes are exactly in line */
	public BikeContact(RaceCourse course, boolean host) {
		this.course = course;
		tie = host ? -1 : 1;
	}

	/**
	 * Call once per frame.
	 * @param own   the own bike now
	 * @param rival where the other bike is drawn
	 * @param age   seconds since the other bike's last message was sent
	 */
	public void update(RaceState own, RivalMotion rival, float age, boolean active, float delta) {
		float wanted = 0;
		drag = depth = 0;
		double heading = Math.toRadians(own.heading);
		float sin = (float) Math.sin(heading), cos = (float) Math.cos(heading);
		float trust = Math.max(0, Math.min(1, (STALE - age) / (STALE - FRESH)));
		if (active && trust > 0) {
			float dx = rival.x - own.x, dz = rival.z - own.z;
			float ahead = (dx * sin + dz * cos) / LENGTH, right = dx * cos - dz * sin;
			// Rounded ends, so that a bike coming from behind slides past instead of being thrown aside.
			float reach = Math.abs(ahead) < 1 ? WIDTH * (float) Math.sqrt(1 - ahead * ahead) : 0;
			float overlap = reach - Math.abs(right);
			if (overlap > 0) {
				depth = overlap / WIDTH;
				float away = Math.abs(right) < .2f ? tie : -Math.signum(right);
				wanted = away * trust * Math.min(MAX_PUSH, overlap * STIFFNESS);
				drag = trust * depth * RUB;
				if (ahead > 0 && own.speed > rival.speed) drag += trust * depth * Math.min(BUMP, 2 * (own.speed - rival.speed));
			}
		}
		push += (wanted - push) * (1 - (float) Math.exp(-delta / SMOOTH));
		if (wanted == 0 && Math.abs(push) < .01f) push = 0;
		pushX = push * cos;
		pushZ = -push * sin;
		if (push == 0) return;
		float side = course.side(own.distance, own.x, own.z);
		course.at(own.distance, 0);
		float outward = pushX * (float) Math.cos(course.outHeading) - pushZ * (float) Math.sin(course.outHeading);
		if (Math.abs(side) > SAFE_SIDE && side * outward > 0) push = pushX = pushZ = 0;
	}
}
