/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

/** Where one bike is and what it is doing at one moment of the race. Angles are in degrees. */
public final class RaceState {
	public static final int THROTTLE = 1, CRASHED = 2, FINISHED = 4;

	/** Milliseconds since the start. Negative during the countdown. */
	public int time;
	public float x, z, heading;
	/** Along the course from the start line. */
	public float distance;
	public float speed, lean;
	/** Nose up for a wheelie, down for a stoppie. */
	public float pitch;
	public int stunt, phase, flags;

	public boolean is(int flag) {
		return (flags & flag) != 0;
	}
}
