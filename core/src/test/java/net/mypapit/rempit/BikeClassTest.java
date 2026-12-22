/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import javax.imageio.ImageIO;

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
	void kapcaiSmokesAtIdleAndUnderThrottle() {
		MotorcycleFX.ExhaustProfile kapcai = MotorcycleFX.exhaustProfileFor(BikeClass.KAPCAI_125);
		assertEquals(8f, kapcai.idleRatePerSecond);
		assertEquals(44f, kapcai.ratePerSecond);
		for (BikeClass bike : new BikeClass[] { BikeClass.SPORT_250, BikeClass.SUPERBIKE_1000 }) {
			MotorcycleFX.ExhaustProfile profile = MotorcycleFX.exhaustProfileFor(bike);
			assertEquals(0f, profile.idleRatePerSecond);
			assertTrue(profile.ratePerSecond < kapcai.ratePerSecond);
		}
	}

	@Test
	void selectorHasATransparentCaptureForEachBike() throws java.io.IOException {
		var atlas = ImageIO.read(new File("../app/src/main/assets/data/selector/bikes.png"));
		assertEquals(480, atlas.getWidth());
		assertEquals(272 * BikeClass.values().length, atlas.getHeight());
		for (BikeClass bike : BikeClass.values()) {
			var capture = atlas.getSubimage(0, bike.ordinal() * 272 + 4, 480, 264);
			assertTrue(capture.getColorModel().hasAlpha());
			assertEquals(0, capture.getRGB(0, 0) >>> 24);
			assertTrue((capture.getRGB(240, 132) >>> 24) > 0);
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
