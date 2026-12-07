package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.mypapit.rempit.ConfigHelper.BikeClass;

class TurboTest {

	@Test
	void onlyFourStrokeBikesHaveTurbo() {
		assertEquals(0f, MotorcycleSFX.turboGainFor(BikeClass.KAPCAI_125));
		assertTrue(MotorcycleSFX.turboGainFor(BikeClass.SPORT_250) > 0f);
		assertTrue(MotorcycleSFX.turboGainFor(BikeClass.SUPERBIKE_1000) > MotorcycleSFX.turboGainFor(BikeClass.SPORT_250));
	}

	@Test
	void boostSpoolsWithLagAndDropsFast() {
		float b = 0f;
		float t = 0f;
		while (b < 0.99f && t < 5f) {
			b = MotorcycleSFX.nextTurboBoost(b, true, 1f, 1 / 60f);
			t += 1 / 60f;
		}
		assertTrue(t > 0.5f && t < 1.2f, "spool-up took " + t + " s");
		float down = 0f;
		while (b > 0f && down < 5f) {
			b = MotorcycleSFX.nextTurboBoost(b, false, 1f, 1 / 60f);
			down += 1 / 60f;
		}
		assertTrue(down < t, "boost should bleed off faster than it builds");
		assertEquals(0f, b);
	}

	@Test
	void blowOffOnlyOnLiftWithBoost() {
		assertTrue(MotorcycleSFX.shouldBlowOff(true, false, 0.8f));
		assertFalse(MotorcycleSFX.shouldBlowOff(true, false, 0.2f));
		assertFalse(MotorcycleSFX.shouldBlowOff(true, true, 0.8f));
		assertFalse(MotorcycleSFX.shouldBlowOff(false, false, 0.8f));
	}
}
