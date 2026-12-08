/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

class AnnouncerTest {
	@Test
	void neverRepeatsLastVariation() {
		Random r = new Random(7);
		int last = -1;
		for (int i = 0; i < 2000; i++) {
			int v = Announcer.pickVariant(Announcer.VARIANTS, last, r);
			assertTrue(v >= 0 && v < Announcer.VARIANTS);
			assertNotEquals(last, v);
			last = v;
		}
	}

	@Test
	void usesAllVariationsEventually() {
		Random r = new Random(1);
		boolean[] seen = new boolean[Announcer.VARIANTS];
		int last = -1;
		for (int i = 0; i < 200; i++) {
			last = Announcer.pickVariant(Announcer.VARIANTS, last, r);
			seen[last] = true;
		}
		for (boolean s : seen) assertTrue(s);
	}

	@Test
	void crashTauntOncePerCrash() {
		assertTrue(Announcer.crashTauntReady(1000, -1));
		assertTrue(!Announcer.crashTauntReady(1400, 1000));
		assertTrue(Announcer.crashTauntReady(1000 + Announcer.CRASH_TAUNT_COOLDOWN_MS, 1000));
	}

	@Test
	void everyLineHasAllClips() {
		java.io.File dir = new java.io.File("../app/src/main/assets/data");
		for (Announcer.Line line : Announcer.Line.values()) {
			for (int i = 1; i <= Announcer.VARIANTS; i++) {
				String name = "announcer_" + line.key + "_" + i + ".wav";
				assertTrue(new java.io.File(dir, name).isFile(), "missing " + name);
			}
		}
	}

	@Test
	void singleVariationAlwaysZero() {
		assertEquals(0, Announcer.pickVariant(1, 0, new Random()));
	}

	@Test
	void speedUnitsConvert() {
		assertEquals(108, SpeedUnits.display(108f, false));
		assertEquals(67, SpeedUnits.display(108f, true));
		assertEquals("MPH", SpeedUnits.unit(true));
		assertEquals("KM/H", SpeedUnits.unit(false));
	}

	@Test
	void kapcaiTopSpeedIsRealistic() {
		float topKmh = ConfigHelper.BikeClass.KAPCAI_125.maxEngineOutput * StuntTuning.KMH_PER_OUTPUT;
		assertTrue(topKmh >= 100f && topKmh <= 110f, "Kapcai top speed " + topKmh);
		assertTrue(ConfigHelper.BikeClass.KAPCAI_125.supermanThreshold < ConfigHelper.BikeClass.KAPCAI_125.maxEngineOutput * 0.8f);
	}
}
