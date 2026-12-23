/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.RiderOutfit;
import net.mypapit.rempit.net.RaceLobby.State;
import net.mypapit.rempit.track.CircuitPreset;

class RaceLobbyTest {
	private FakeLink.Air air;
	private RaceLobby host, guest;

	@BeforeEach
	void phones() {
		air = new FakeLink.Air();
		host = new RaceLobby(air.a, "1.0", air.a::clock);
		guest = new RaceLobby(air.b, "1.0", air.b::clock);
	}

	private void find() {
		RaceSetup setup = new RaceSetup();
		setup.circuit = CircuitPreset.TOUGE;
		setup.seed = 483920;
		host.host("Hafiz", setup, BikeClass.SPORT_250, RiderOutfit.STOCK);
		guest.search("Aiman", BikeClass.KAPCAI_125, RiderOutfit.STOCK);
	}

	private void pair() {
		find();
		guest.connect(guest.found().get(0));
		host.confirm(true);
		guest.confirm(true);
		air.run(200, host, guest);
	}

	@Test
	void bothRidersSeeTheSameCodeAndMustAccept() {
		find();
		assertEquals("Hafiz", guest.found().get(0).name);
		guest.connect(guest.found().get(0));
		assertEquals(State.CONFIRMING, host.state());
		assertEquals("Aiman", host.peerName());
		assertEquals(host.digits(), guest.digits());
		host.confirm(true);
		assertEquals(State.CONFIRMING, host.state());
		guest.confirm(true);
		assertEquals(State.LOBBY, host.state());
		assertEquals(State.LOBBY, guest.state());
	}

	@Test
	void sayingNoTellsTheOtherRider() {
		find();
		guest.connect(guest.found().get(0));
		host.confirm(false);
		assertEquals(State.IDLE, host.state());
		assertEquals(State.PROBLEM, guest.state());
	}

	@Test
	void theGuestGetsTheHostsChoicesAndBike() {
		pair();
		assertEquals(CircuitPreset.TOUGE, guest.setup().circuit);
		assertEquals(483920, guest.setup().seed);
		assertEquals(BikeClass.SPORT_250, guest.bike());
		assertFalse(guest.canChooseBike());
		host.setBike(BikeClass.SUPERBIKE_1000);
		air.run(100, host, guest);
		assertEquals(BikeClass.SUPERBIKE_1000, guest.bike());
	}

	@Test
	void freeChoiceLetsEachRiderPick() {
		pair();
		host.setup().sameBike = false;
		host.setupChanged();
		air.run(100, host, guest);
		assertTrue(guest.canChooseBike());
		guest.setBike(BikeClass.KAPCAI_125);
		air.run(100, host, guest);
		assertEquals(BikeClass.KAPCAI_125, host.peerBike());
		assertEquals(BikeClass.SPORT_250, host.bike());
		assertEquals(BikeClass.SPORT_250, guest.peerBike());
	}

	@Test
	void readyReachesTheOtherPhone() {
		pair();
		host.setReady(true);
		guest.setReady(true);
		air.run(100, host, guest);
		assertTrue(host.isReady() && host.isPeerReady() && guest.isReady() && guest.isPeerReady());
	}

	@Test
	void aSetupChangeCancelsReadyEvenWhenTheyCross() {
		pair();
		guest.setReady(true);
		host.setup().circuit = CircuitPreset.CITY;
		host.setupChanged();
		air.run(200, host, guest);
		assertFalse(host.isPeerReady());
		assertFalse(guest.isReady());
		assertEquals(CircuitPreset.CITY, guest.setup().circuit);
	}

	@Test
	void differentVersionsSayWhichPhoneToUpdate() {
		pair();
		byte[] newer = Wire.hello(Wire.PROTOCOL + 1, "2.0", "Aiman");
		air.a.listener.onMessage(newer, air.a.clock());
		assertEquals(State.PROBLEM, host.state());
		assertTrue(host.problem().startsWith("Update Rempit on this phone"), host.problem());
		byte[] older = Wire.hello(Wire.PROTOCOL - 1, "0.9", "Hafiz");
		air.b.listener.onMessage(older, air.b.clock());
		assertTrue(guest.problem().startsWith("Update Rempit on Hafiz's phone"), guest.problem());
	}

	@Test
	void silenceEndsTheLobby() {
		pair();
		air.run(20000, host, guest);
		assertEquals(State.LOBBY, host.state());
		air.silent = true;
		air.run(9000, host, guest);
		assertEquals(State.LOBBY, host.state());
		air.run(2000, host, guest);
		assertEquals(State.PROBLEM, host.state());
		assertEquals(State.PROBLEM, guest.state());
	}

	@Test
	void leavingTellsTheOtherRider() {
		pair();
		guest.leave();
		assertEquals(State.IDLE, guest.state());
		air.run(100, host);
		assertEquals("Aiman left.", host.problem());
	}

	@Test
	void lateCallbacksChangeNothing() {
		pair();
		host.leave();
		int before = host.revision();
		air.a.listener.onConfirm("Ghost", "1111");
		air.a.listener.onConnected();
		air.a.listener.onFound("x", "Ghost");
		air.a.listener.onDisconnected();
		air.a.listener.onProblem(RaceLink.Problem.FAILED, "");
		air.a.listener.onMessage(Wire.bye(), 0);
		assertEquals(State.IDLE, host.state());
		assertEquals(before, host.revision());
	}

	@Test
	void damagedMessagesAreIgnored() {
		pair();
		int before = host.revision();
		air.a.listener.onMessage(new byte[] { 2, 0 }, air.a.clock());
		assertEquals(State.LOBBY, host.state());
		assertEquals(before, host.revision());
	}

	@Test
	void measuresTheDelayAndTheOtherClock() {
		pair();
		air.run(3000, host, guest);
		assertEquals(20, host.sync().delayMs());
		assertEquals(5000, host.sync().offset());
		assertEquals(-5000, guest.sync().offset());
	}

	@Test
	void anUnusableLinkSaysWhy() {
		air.a.unavailable = "No Google Play services.";
		find();
		assertEquals(State.PROBLEM, host.state());
		assertEquals("No Google Play services.", host.problem());
	}

	@Test
	void theLobbyCanBeUsedAgainAfterAProblem() {
		pair();
		guest.leave();
		air.run(100, host);
		host.leave();
		pair();
		assertEquals(State.LOBBY, host.state());
		assertEquals(State.LOBBY, guest.state());
	}
}
