package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.mypapit.rempit.ConfigHelper.BikeClass;

class StuntTuningTest {
	@Test
	void largerBikesKeepScaledWikangEntry() {
		assertEquals(70f, StuntTuning.wikangMinEntry(BikeClass.SUPERBIKE_1000.maxEngineOutput), 1e-4f);
		assertEquals(57.75f, StuntTuning.wikangMinEntry(BikeClass.SPORT_250.maxEngineOutput), 1e-4f);
	}

	@Test
	void kapcaiWikangEntryUsesFloor() {
		float entry = StuntTuning.wikangMinEntry(BikeClass.KAPCAI_125.maxEngineOutput);
		assertEquals(StuntTuning.wikangMinEntryFloor, entry, 1e-4f);
	}

	@Test
	void everyBikeCanWikangButNotFromAShortPullAway() {
		for (BikeClass bc : BikeClass.values()) {
			float entry = StuntTuning.wikangMinEntry(bc.maxEngineOutput);
			// Reachable below top speed, so the stunt still exists on every bike.
			assertTrue(entry < 0.9f * bc.maxEngineOutput, bc + " entry " + entry);
			// Half a second of throttle from the idle output must not be enough for a wikang.
			float afterPullAway = 20f + bc.accelRate * 0.5f;
			assertTrue(afterPullAway < entry, bc + " pull-away " + afterPullAway + " vs entry " + entry);
		}
	}
}
