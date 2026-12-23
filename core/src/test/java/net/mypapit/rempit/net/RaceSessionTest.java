/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.RiderOutfit;
import net.mypapit.rempit.RiderOutfit.Dye;
import net.mypapit.rempit.RiderOutfit.Garment;
import net.mypapit.rempit.net.RaceLobby.State;
import net.mypapit.rempit.net.RaceSession.Result;
import net.mypapit.rempit.track.CircuitPreset;
import net.mypapit.rempit.track.TrackData;
import net.mypapit.rempit.track.TrackSegment;

class RaceSessionTest {
	private FakeLink.Air air;
	private RaceLobby host, guest;
	private RiderOutfit hostClothes = RiderOutfit.STOCK, guestClothes = RiderOutfit.STOCK;
	private RaceSession hosted, joined;

	@BeforeEach
	void lobby() {
		air = new FakeLink.Air();
		host = new RaceLobby(air.a, "1.0", air.a::clock);
		guest = new RaceLobby(air.b, "1.0", air.b::clock);
		RaceSetup setup = new RaceSetup();
		setup.circuit = CircuitPreset.CITY;
		setup.seed = 483920;
		setup.sameBike = false;
		host.host("Hafiz", setup, BikeClass.SPORT_250, hostClothes);
		guest.search("Aiman", BikeClass.KAPCAI_125, guestClothes);
		guest.connect(guest.found().get(0));
		host.confirm(true);
		guest.confirm(true);
		air.run(1000, host, guest);
	}

	private void open() {
		host.setReady(true);
		guest.setReady(true);
		air.run(1000, host, guest);
		assertTrue(host.canStart());
		assertFalse(guest.canStart());
		host.start();
		hosted = host.race();
		hosted.provideTrack(hosted.setup().circuit.createDuelGenerator(hosted.setup().seed).generate());
		air.run(1000, host, guest);
		joined = guest.race();
		assertNotNull(joined);
	}

	private void ride() {
		open();
		hosted.loaded();
		air.run(700, host, guest);
		assertFalse(hosted.isScheduled());
		joined.loaded();
		air.run(1000, host, guest);
		assertTrue(hosted.isScheduled() && joined.isScheduled());
		air.run(RaceSession.COUNTDOWN, host, guest);
		assertTrue(hosted.isStarted() && joined.isStarted());
	}

	@Test
	void theGuestGetsExactlyTheHostsTrack() {
		open();
		TrackData a = hosted.track(), b = joined.track();
		assertArrayEquals(RaceSession.pack(a), RaceSession.pack(b));
		TrackSegment before = null;
		for (int i = 0; i < b.trackSegments.size(); i++) {
			TrackSegment s = b.trackSegments.get(i);
			assertEquals(before, s.prev);
			if (before != null) assertEquals(s, before.next);
			assertNotNull(s.attributes.get("lines"));
			before = s;
		}
		assertEquals(BikeClass.SPORT_250, joined.peerBike());
		assertEquals(BikeClass.KAPCAI_125, joined.bike());
		assertEquals(BikeClass.KAPCAI_125, hosted.peerBike());
	}

	@Test
	void bothPhonesShowTheClothesEachRiderPicked() {
		hostClothes = RiderOutfit.STOCK.with(Garment.SHIRT, Dye.GREEN);
		guestClothes = RiderOutfit.STOCK.with(Garment.HELMET, Dye.PINK);
		lobby();
		open();
		assertEquals(hostClothes, hosted.outfit());
		assertEquals(hostClothes, joined.peerOutfit());
		assertEquals(guestClothes, joined.outfit());
		assertEquals(guestClothes, hosted.peerOutfit());
	}

	@Test
	void sameClothesChangeTheGuestOnBothPhones() {
		open();
		RiderOutfit changed = RiderOutfit.STOCK.with(Garment.SHIRT, Dye.RED);
		assertEquals(RiderOutfit.STOCK, hosted.outfit());
		assertEquals(RiderOutfit.STOCK, joined.peerOutfit());
		assertEquals(changed, joined.outfit());
		assertEquals(changed, hosted.peerOutfit());
	}

	@Test
	void everyCircuitFitsInOneMessage() {
		for (CircuitPreset c : CircuitPreset.values()) {
			int bytes = Wire.track(BikeClass.KAPCAI_125, BikeClass.KAPCAI_125,
					RaceSession.pack(c.createDuelGenerator(1).generate())).length;
			assertTrue(bytes < 32768, c + " " + bytes);
		}
	}

	@Test
	void bothPhonesStartAtTheSameMoment() {
		for (int delay : new int[] { 15, 200 }) {
			lobby();
			air.delay = delay;
			air.jitter = delay * 3 / 4;
			ride();
			assertTrue(Math.abs(hosted.raceMs() - joined.raceMs()) <= air.jitter / 2 + 10,
					delay + " ms: " + hosted.raceMs() + " and " + joined.raceMs());
		}
	}

	@Test
	void statesFlowTwentyTimesASecondAndSlowDownOnABlockedLink() {
		ride();
		assertEquals(20, statesIn(1000), 1);
		air.a.pending = RaceSession.MAX_PENDING;
		assertEquals(4, statesIn(1000), 1);
	}

	/** Reports the host's bike every 10 ms and counts what the guest receives. */
	private int statesIn(int ms) {
		int received = 0;
		RaceState seen = joined.peerState();
		for (int i = 0; i < ms / 10; i++) {
			RaceState s = new RaceState();
			s.time = hosted.raceMs();
			hosted.report(s);
			air.run(10, host, guest);
			if (joined.peerState() != seen) received++;
			seen = joined.peerState();
		}
		return received;
	}

	@Test
	void theLowerTimeWinsOnBothPhones() {
		ride();
		joined.finish(61000);
		air.run(100, host, guest);
		assertEquals(Result.OPEN, joined.result());
		assertEquals(Result.OPEN, hosted.result());
		// Finishing later on the clock but with the lower time, as clocks can differ slightly.
		hosted.finish(60990);
		air.run(100, host, guest);
		assertEquals(Result.WON, hosted.result());
		assertEquals(Result.LOST, joined.result());
		assertEquals(60990, joined.peerFinishMs());
	}

	@Test
	void equalTimesAreADraw() {
		ride();
		joined.finish(61000);
		hosted.finish(61000);
		air.run(100, host, guest);
		assertEquals(Result.DRAW, hosted.result());
		assertEquals(Result.DRAW, joined.result());
	}

	@Test
	void fiveSecondsOfSilenceLeaveTheOtherRiderRacingAlone() {
		ride();
		air.silent = true;
		air.run(4000, host, guest);
		assertFalse(hosted.isPeerGone());
		air.run(2500, host, guest);
		assertTrue(hosted.isPeerGone() && joined.isPeerGone());
		assertEquals(State.PROBLEM, host.state());
		assertFalse(hosted.hasPeerLeft());
		hosted.finish(70000);
		// The other rider may well have been faster, so nobody is told that they won.
		assertEquals(Result.UNKNOWN, hosted.result());
	}

	@Test
	void theRiderWhoStaysWinsWhenTheOtherLeaves() {
		ride();
		guest.leave();
		air.run(100, host, guest);
		assertTrue(hosted.hasPeerLeft());
		assertEquals(Result.OPEN, hosted.result());
		hosted.finish(70000);
		assertEquals(Result.WON, hosted.result());
	}

	@Test
	void aTimeAlreadyReceivedCountsAfterTheOtherRiderLeaves() {
		ride();
		joined.finish(61000);
		air.run(100, host, guest);
		guest.leave();
		air.run(100, host, guest);
		assertTrue(hosted.isPeerGone());
		hosted.finish(70000);
		assertEquals(Result.LOST, hosted.result());
	}

	@Test
	void slowLoadingIsNotMistakenForALostPhone() {
		open();
		hosted.loaded();
		// The guest's game stands still while it loads, so nothing is answered.
		air.silent = true;
		air.run(20000, host);
		air.silent = false;
		assertFalse(hosted.isPeerGone());
		joined.loaded();
		air.run(500, host, guest);
		assertTrue(hosted.isScheduled() && joined.isScheduled());
	}

	@Test
	void aPhoneThatNeverLoadsEndsTheRace() {
		open();
		hosted.loaded();
		air.run(RaceSession.LOAD_SILENCE + 1000, host, guest);
		assertTrue(hosted.isPeerGone() && joined.isPeerGone());
		assertEquals("Aiman's phone did not load the track.", host.problem());
	}

	@Test
	void differentTracksStopTheRace() {
		open();
		joined.loaded();
		air.a.listener.onMessage(Wire.loaded(12345), air.a.clock());
		assertTrue(hosted.isPeerGone());
		assertEquals(State.PROBLEM, host.state());
	}

	@Test
	void bothCanRaceAgainFromTheLobby() {
		ride();
		hosted.finish(1);
		joined.finish(2);
		air.run(100, host, guest);
		guest.endRace();
		guest.setReady(true);
		air.run(100, host, guest);
		assertFalse(host.canStart());
		host.endRace();
		assertNull(host.race());
		host.setReady(true);
		air.run(100, host, guest);
		assertTrue(host.canStart());
		RaceSession first = joined;
		ride();
		assertTrue(joined != first && joined.finishMs() < 0 && joined.peerFinishMs() < 0);
	}
}
