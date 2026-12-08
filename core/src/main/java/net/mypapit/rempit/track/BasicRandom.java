/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.track;

import java.util.Random;

public class BasicRandom implements IRandom {
	private Random random;

	public BasicRandom(int seed) {
		random = new Random(seed);
	}

	@Override
	public float next() {
		return random.nextFloat();
	}
}
