/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;

import org.junit.jupiter.api.Test;

class TrackPropsTest {
	@Test
	void jitterIsDeterministicAndBounded() {
		for (int seg = 0; seg < 500; ++seg) {
			int h = TrackProps.hash(seg);
			assertTrue(h >= 0);
			assertEquals(h, TrackProps.hash(seg));
			for (int slot = 0; slot < 8; ++slot) {
				float j = TrackProps.jitter(h, slot);
				assertTrue(j >= -1f && j <= 1f, "jitter " + j);
			}
		}
	}

	@Test
	void propAssetsExist() {
		File dir = new File("../app/src/main/assets/data/scenery");
		for (String name : new String[] { "prop_palm.obj", "prop_boat.obj", "prop_flyover.obj", "prop_sign.obj",
				"prop.mtl", "prop_atlas.png" }) {
			assertTrue(new File(dir, name).isFile(), "missing " + name);
		}
	}
}
