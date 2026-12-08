/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.scenery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;

import org.junit.jupiter.api.Test;

import net.mypapit.rempit.track.CircuitPreset;

class SceneryTest {
	private static final File ASSETS = new File("../app/src/main/assets");

	@Test
	void autoGivesEveryCircuitAScenery() {
		for (CircuitPreset c : CircuitPreset.values()) {
			assertNotNull(Scenery.autoFor(c), c.name());
		}
		assertEquals(Scenery.PESISIR, Scenery.autoFor(CircuitPreset.HIGHWAY));
		assertEquals(Scenery.FLYOVER_KL, Scenery.autoFor(CircuitPreset.CLASSIC));
		assertEquals(Scenery.STREET, Scenery.autoFor(null));
	}

	@Test
	void storedChoiceResolves() {
		assertNull(Scenery.fromStoredName("AUTO"));
		assertNull(Scenery.fromStoredName(null));
		assertNull(Scenery.fromStoredName("BOGUS"));
		assertEquals(Scenery.PESISIR, Scenery.fromStoredName(" PESISIR "));
		assertEquals(Scenery.PESISIR, Scenery.resolve("AUTO", CircuitPreset.HIGHWAY));
		assertEquals(Scenery.STREET, Scenery.resolve("STREET", CircuitPreset.HIGHWAY));
		assertEquals(Scenery.FLYOVER_KL, Scenery.resolve(null, CircuitPreset.CLASSIC));
	}

	@Test
	void themeAssetsExist() {
		for (Scenery s : Scenery.values()) {
			if (s.usesOriginalAssets()) {
				assertNull(s.hillsTexture());
				assertNull(s.groundTexture);
				continue;
			}
			for (String face : Scenery.SKY_FACES) {
				assertAsset(s.skyFacePath(face));
			}
			assertAsset(s.hillsTexture());
			assertAsset(s.skylineTexture());
			assertAsset(s.trackTexture());
			assertAsset(s.groundTexture);
		}
	}

	@Test
	void fogStaysInRange() {
		for (Scenery s : Scenery.values()) {
			for (float v : new float[] { s.dayFogR, s.dayFogG, s.dayFogB, s.nightFogR, s.nightFogG, s.nightFogB }) {
				assertTrue(v >= 0f && v <= 1f, s.name());
			}
			assertTrue(s.dayFogDensity > 0f && s.dayFogDensity < 0.005f, s.name());
			assertTrue(s.nightFogDensity > 0f && s.nightFogDensity < 0.005f, s.name());
		}
	}

	private static void assertAsset(String path) {
		assertNotNull(path);
		assertTrue(new File(ASSETS, path).isFile(), "missing asset " + path);
	}
}
