/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;

import org.junit.jupiter.api.Test;

import net.mypapit.rempit.ConfigHelper.BikeClass;

class EngineSoundTest {
	private static final String[] KINDS = { "Idle", "Exhaust", "High", "Overrun", "Crank", "Backfire" };

	@Test
	void everyBikeHasItsOwnEngineSounds() {
		File assets = new File("../app/src/main/assets/data");
		for (BikeClass bike : BikeClass.values()) {
			for (String kind : KINDS) {
				File f = new File(assets, MotorcycleSFX.engineSoundPrefix(bike) + kind + "Sound.wav");
				assertTrue(f.isFile(), "missing " + f);
			}
		}
		assertEquals(BikeClass.values().length, java.util.Arrays.stream(BikeClass.values())
				.map(MotorcycleSFX::engineSoundPrefix).distinct().count());
	}

	@Test
	void highRevLoopTakesOverAsRevsRise() {
		assertEquals(0f, MotorcycleSFX.highBlend(0.5f));
		assertEquals(1f, MotorcycleSFX.highBlend(2f));
		float last = 0f;
		for (float p = 0.5f; p <= 2.4f; p += 0.05f) {
			float h = MotorcycleSFX.highBlend(p);
			assertTrue(h >= last && h <= 1f, "blend at pitch " + p);
			last = h;
		}
	}

	@Test
	void loadOpensFasterThanItCloses() {
		assertTrue(MotorcycleSFX.nextEngineLoad(0f, true, 1 / 60f) > 1f - MotorcycleSFX.nextEngineLoad(1f, false, 1 / 60f));
		assertEquals(1f, MotorcycleSFX.nextEngineLoad(0.95f, true, 1f));
		assertEquals(0f, MotorcycleSFX.nextEngineLoad(0.05f, false, 1f));
	}
}
