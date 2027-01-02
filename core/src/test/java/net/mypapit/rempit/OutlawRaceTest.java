package net.mypapit.rempit;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.ConfigHelper.OutlawLevel;
import net.mypapit.rempit.track.CircuitPreset;

class OutlawRaceTest {
	@Test void rivalsFinishEverySprintAndResetOnAllBikes() {
		for (CircuitPreset circuit : CircuitPreset.values()) {
			var road = circuit.createStuntGenerator(999939).generate().trackSegments;
			for (BikeClass bike : BikeClass.values()) for (OutlawLevel level : OutlawLevel.values()) {
				OutlawRace race = new OutlawRace(road,40,bike,level);
				float start = race.grid[0].distance;
				assertEquals(4,race.place);
				for (int frame = 0; frame < 60*360; frame++) {
					race.step(1f/60,0,0,40);
					if (race.grid[0].finished && race.grid[1].finished && race.grid[2].finished) break;
				}
				race.present(0);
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
		var race = new OutlawRace(road,40,BikeClass.SPORT_250,OutlawLevel.EASY);
		race.grid[1].finished = true;
		race.finish();
		assertEquals(2,race.place);
	}

	private static OutlawRace cityRace() {
		return new OutlawRace(CircuitPreset.CITY.createStuntGenerator(123456).generate().trackSegments,40,BikeClass.SPORT_250,OutlawLevel.EASY);
	}

	private static float moved(OutlawRace.Rival r, float x, float z) {
		return (float)Math.hypot(r.x-x,r.z-z);
	}

	@Test void rivalsAreDrawnBetweenFixedSteps() {
		var race = cityRace();
		for (int i = 0; i < 180; i++) race.step(1f/60,0,0,40);
		var police = race.grid[0];
		race.present(0);
		float x = police.x, z = police.z;
		race.present(1f/120);
		float half = moved(police,x,z);
		assertTrue(half > 0);
		race.present(1f/60);
		assertEquals(2*half,moved(police,x,z),half*.05f);
	}

	@Test void rivalsKeepRidingAfterThePlayerFinishes() {
		var race = cityRace();
		for (int i = 0; i < 180; i++) race.step(1f/60,0,0,40);
		race.finish();
		int place = race.place;
		float distance = race.grid[0].distance;
		for (int i = 0; i < 60; i++) race.step(1f/60,0,0,40);
		assertTrue(race.grid[0].distance > distance+20);
		assertEquals(place,race.place);
	}

	@Test void rivalsRollToAStopBeyondTheLine() {
		var race = cityRace();
		var police = race.grid[0];
		int frame = 0;
		while (!police.finished && frame++ < 60*360) race.step(1f/60,0,0,40);
		assertTrue(police.finished);
		float line = police.distance;
		assertTrue(police.speed > 0);
		for (int i = 0; i < 60*20; i++) race.step(1f/60,0,0,40);
		assertEquals(0,police.speed);
		// Six 80-unit road segments are drawn from the line onwards.
		assertTrue(police.distance > line+100 && police.distance < line+480);
	}

	@Test void rivalMovesOverForAPlayerInItsLaneAndReturns() {
		var race = cityRace();
		var police = race.grid[0];
		// The police bike starts just ahead. Stand in its lane.
		race.present(0);
		float x = police.x, z = police.z;
		for (int i = 0; i < 45; i++) race.step(1f/60,0,x,z);
		assertEquals(5,Math.abs(police.shift),.01f);
		for (int i = 0; i < 60*4; i++) race.step(1f/60,0,x,z);
		assertEquals(0,police.shift);
	}

	/** Seconds each rival needs while the player stays level with the rival, so neither catch-up nor easing off acts. */
	private static float[] soloTimes(CircuitPreset circuit, OutlawLevel level) {
		var road = circuit.createStuntGenerator(999939).generate().trackSegments;
		float[] times = new float[3];
		for (int i = 0; i < times.length; i++) {
			var race = new OutlawRace(road,40,BikeClass.SPORT_250,level);
			var rival = race.grid[i];
			float length = (float)Math.hypot(road.get(0).x2-road.get(0).x1,road.get(0).y2-road.get(0).y1)*40;
			int frame = 0;
			while (!rival.finished && frame++ < 60*360) {
				int at = Math.min((int)(rival.distance/length),road.size()-1);
				var s = road.get(at);
				float t = rival.distance/length-at;
				race.step(1f/60,at,(s.x1+(s.x2-s.x1)*t)*40,(s.y1+(s.y2-s.y1)*t)*40);
			}
			assertTrue(rival.finished);
			times[i] = frame/60f;
		}
		return times;
	}

	@Test void everyRivalIsFasterOnEachHarderLevel() {
		for (CircuitPreset circuit : CircuitPreset.values()) {
			float[] easy = soloTimes(circuit,OutlawLevel.EASY);
			float[] normal = soloTimes(circuit,OutlawLevel.NORMAL);
			float[] hard = soloTimes(circuit,OutlawLevel.HARD);
			for (int i = 0; i < easy.length; i++) {
				assertTrue(normal[i] < easy[i],circuit+" rival "+i);
				assertTrue(hard[i] < normal[i],circuit+" rival "+i);
			}
		}
	}
}
