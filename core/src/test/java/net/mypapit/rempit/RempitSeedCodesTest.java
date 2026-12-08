/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class RempitSeedCodesTest {
	@Test
	void formatsInGroupsOfThree() {
		assertEquals("228-309", RempitSeedCodes.format(228309));
		assertEquals("12-345", RempitSeedCodes.format(12345));
		assertEquals("7", RempitSeedCodes.format(7));
		assertEquals("123-456-789", RempitSeedCodes.format(123456789));
	}

	@Test
	void parseAcceptsFormattedAndRawCodes() {
		assertEquals(228309, RempitSeedCodes.parse("228-309"));
		assertEquals(228309, RempitSeedCodes.parse(" 228 309 "));
		assertEquals(-1, RempitSeedCodes.parse(""));
		assertEquals(-1, RempitSeedCodes.parse("0"));
		assertEquals(-1, RempitSeedCodes.parse("1234567890"));
		for (int s : new int[] { 1, 999939, 100000, 999999999 }) {
			assertEquals(s, RempitSeedCodes.parse(RempitSeedCodes.format(s)));
		}
	}

	@Test
	void namesAreStableAndVaried() {
		assertEquals(RempitSeedCodes.name(999939), RempitSeedCodes.name(999939));
		Set<String> names = new HashSet<String>();
		for (int s = 100000; s < 100200; s++) names.add(RempitSeedCodes.name(s));
		assertTrue(names.size() > 120, "only " + names.size() + " distinct names");
	}
}
