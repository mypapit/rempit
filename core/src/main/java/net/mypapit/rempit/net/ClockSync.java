/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

import java.util.Arrays;

/**
 * Estimates the other phone's clock and the delay between the phones from the last few seconds
 * of ping replies. All times are in milliseconds.
 */
public final class ClockSync {
	private static final int WINDOW = 100;

	private final int[] trips = new int[WINDOW];
	private int next, count;
	/** The fastest round trip of the last minute, which has the least room for error. */
	private long bestTrip = Long.MAX_VALUE, bestOffset, bestAt;
	private static final long BEST_LASTS = 60000;

	/**
	 * @param t0 ping sent, own clock
	 * @param t1 ping received, other clock
	 * @param t2 reply sent, other clock
	 * @param t3 reply received, own clock
	 */
	public void add(long t0, long t1, long t2, long t3) {
		long trip = (t3 - t0) - (t2 - t1);
		if (trip < 0 || trip > 60000 || t2 < t1) return;
		trips[next] = (int) trip;
		long offset = ((t1 - t0) + (t2 - t3)) / 2;
		if (trip <= bestTrip || t3 - bestAt > BEST_LASTS) {
			bestTrip = trip;
			bestOffset = offset;
			bestAt = t3;
		}
		next = (next + 1) % WINDOW;
		if (count < WINDOW) count++;
	}

	public int count() {
		return count;
	}

	/** Other clock minus own clock, from the fastest round trip of the last minute. */
	public long offset() {
		return bestOffset;
	}

	/** Typical one-way delay: half the median round trip. */
	public int delayMs() {
		if (count == 0) return 0;
		int[] sorted = Arrays.copyOf(trips, count);
		Arrays.sort(sorted);
		return (sorted[count / 2] + 1) / 2;
	}

	/** Worst one-way delay in the window: half the longest round trip. */
	public int worstMs() {
		int worst = 0;
		for (int i = 0; i < count; i++) worst = Math.max(worst, trips[i]);
		return (worst + 1) / 2;
	}
}
