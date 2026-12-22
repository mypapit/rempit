package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.track.CircuitPreset;

class OutlawRaceTest {
	@Test void rivalsFinishEverySprintAndResetOnAllBikes() {
		for (CircuitPreset circuit : CircuitPreset.values()) {
			var road = circuit.createStuntGenerator(999939).generate().trackSegments;
			for (BikeClass bike : BikeClass.values()) {
				OutlawRace race = new OutlawRace(road,40,bike);
				float start = race.grid[0].distance;
				assertEquals(4,race.place);
				for (int frame = 0; frame < 60*360; frame++) {
					race.step(1f/60,0,0,40);
					if (race.grid[0].finished && race.grid[1].finished && race.grid[2].finished) break;
				}
				for (var rival : race.grid) {
					assertTrue(rival.finished);
					assertTrue(Float.isFinite(rival.yaw));
				}
				race.finish();
				assertEquals(4,race.place);
				race.reset();
				assertEquals(start,race.grid[0].distance);
				assertFalse(race.grid[0].finished);
				race.step(1f/60,2,0,160);
				assertEquals(1,race.place);
				race.finish();
				race.step(1f/60,0,0,40);
				assertEquals(1,race.place);
			}
		}
	}

	@Test void crossingOrderIsLockedAtFinish() {
		var road = CircuitPreset.CITY.createStuntGenerator(123456).generate().trackSegments;
		var race = new OutlawRace(road,40,BikeClass.SPORT_250);
		race.grid[1].finished = true;
		race.finish();
		assertEquals(2,race.place);
	}
}
