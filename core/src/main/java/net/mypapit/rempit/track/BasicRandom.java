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
