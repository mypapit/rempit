/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

class ClockSyncTest {
	@Test
	void findsTheOtherClockThroughUnevenDelays() {
		ClockSync sync = new ClockSync();
		Random random = new Random(3);
		int shortest = Integer.MAX_VALUE;
		for (int i = 0; i < 100; i++) {
			int out = 8 + random.nextInt(60), back = 8 + random.nextInt(60);
			shortest = Math.min(shortest, out + back);
			long t0 = i * 50L, t1 = t0 + out + 5000, t2 = t1 + 16, t3 = t2 - 5000 + back;
			sync.add(t0, t1, t2, t3);
		}
		assertTrue(Math.abs(sync.offset() - 5000) <= shortest / 2 + 1, "offset " + sync.offset());
	}

	@Test
	void leavesTheWaitOnTheOtherPhoneOutOfTheDelay() {
		ClockSync sync = new ClockSync();
		sync.add(0, 20, 520, 540);
		assertEquals(20, sync.delayMs());
	}

	@Test
	void reportsTypicalAndWorstDelay() {
		ClockSync sync = new ClockSync();
		for (int i = 0; i < 9; i++) sync.add(0, 10, 10, 20);
		sync.add(0, 100, 100, 200);
		assertEquals(10, sync.delayMs());
		assertEquals(100, sync.worstMs());
	}

	@Test
	void ignoresImpossibleReplies() {
		ClockSync sync = new ClockSync();
		sync.add(100, 0, 0, 50);
		sync.add(0, 10, 5, 20);
		assertEquals(0, sync.count());
		assertEquals(0, sync.offset());
	}
}
