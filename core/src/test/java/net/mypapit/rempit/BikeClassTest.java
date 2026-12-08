/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.mypapit.rempit.ConfigHelper.BikeClass;

class BikeClassTest {
	@Test
	void legacyKapcaiNamesMapTo125() {
		assertEquals(BikeClass.KAPCAI_125, BikeClass.fromStoredName("KAPCAI_150"));
		assertEquals(BikeClass.KAPCAI_125, BikeClass.fromStoredName("Kapcai 150"));
		assertEquals(BikeClass.KAPCAI_125, BikeClass.fromStoredName("Kapcai 125"));
	}

	@Test
	void kapcaiPullsSlowerThanItBrakes() {
		BikeClass k = BikeClass.KAPCAI_125;
		assertTrue(k.accelRate < k.brakeRate);
		for (BikeClass bc : BikeClass.values()) {
			if (bc != k) assertTrue(k.accelRate < bc.accelRate, bc.name());
			assertTrue(bc.brakeRate > 0f, bc.name());
		}
	}

	@Test
	void currentNamesAndLabelsResolve() {
		for (BikeClass bc : BikeClass.values()) {
			assertEquals(bc, BikeClass.fromStoredName(bc.name()));
			assertEquals(bc, BikeClass.fromStoredName(bc.displayName));
		}
		assertNull(BikeClass.fromStoredName("Moped 50"));
		assertNull(BikeClass.fromStoredName(null));
	}
}
