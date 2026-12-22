package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;

import org.junit.jupiter.api.Test;

class RivalEffectsTest {
	@Test
	void pitchRisesOnApproachAndDropsAfterPassing() {
		// The rival is 30 units behind and 40 units/s faster, then the same distance ahead.
		float before = RivalSFX.doppler(5, 0, -30, 0, 40), after = RivalSFX.doppler(5, 0, 30, 0, 40);
		assertTrue(before > 1.1f, "approaching " + before);
		assertTrue(after < .9f, "receding " + after);
		assertEquals(1f, RivalSFX.doppler(5, 0, 30, 0, 0), "same speed");
		assertEquals(1f, RivalSFX.doppler(5, 0, 0, 0, 40), 1e-6f, "alongside");
	}

	@Test
	void pitchShiftStaysInRange() {
		assertEquals(RivalSFX.MAX_DOPPLER, RivalSFX.doppler(0, 0, -50, 0, 400));
		assertEquals(RivalSFX.MIN_DOPPLER, RivalSFX.doppler(0, 0, 50, 0, 400));
		assertEquals(1f, RivalSFX.doppler(0, 0, 0, 0, 400));
	}

	@Test
	void distantRivalsFallSilent() {
		assertEquals(1f, RivalSFX.rangeFade(0, 300));
		assertEquals(0f, RivalSFX.rangeFade(300, 300));
		assertEquals(0f, RivalSFX.rangeFade(900, 300));
		assertTrue(RivalSFX.rangeFade(200, 300) > RivalSFX.rangeFade(260, 300));
	}

	@Test
	void sirenAssetExists() {
		assertTrue(new File("../app/src/main/assets/data/policeSirenSound.wav").isFile());
	}

	@Test
	void lightsAlternateBelowThreeFlashesPerSecond() {
		assertTrue(2 / PatrolKit.CYCLE < 3, "both colours together");
		float dt = .01f;
		int flashes = 0;
		boolean lit = false;
		for (float t = 0; t < PatrolKit.CYCLE * 10; t += dt) {
			float blue = PatrolKit.strobe(t, 0), red = PatrolKit.strobe(t, .5f);
			assertTrue(blue >= 0 && blue <= 1);
			assertTrue(Math.min(blue, red) < .1f, "both lit at " + t);
			if (blue > .5f && !lit) flashes++;
			lit = blue > .5f;
		}
		assertEquals(10, flashes);
	}
}
