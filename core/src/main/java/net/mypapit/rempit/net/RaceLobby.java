/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.RiderOutfit;

/** Pairs two phones and keeps their race setup in step. Call {@link #update} every frame. */
public final class RaceLobby {
	public enum State {
		IDLE, WAITING, SEARCHING, CONNECTING, CONFIRMING, LOBBY, PROBLEM
	}

	public static final class Found {
		public final String id, name;

		Found(String id, String name) {
			this.id = id;
			this.name = name;
		}
	}

	/** Same rate as the bike positions will have, so the measured delay is a fair preview of a race. */
	static final long PING_EVERY = 50;
	static final long SILENCE = 10000;

	private final RaceLink link;
	private final String app;
	private final LongSupplier clock;
	private final List<Found> found = new ArrayList<>();
	private ClockSync sync = new ClockSync();

	private State state = State.IDLE;
	private boolean host, greeted, accepted;
	private int revision;
	private String name = "Rider", peerName = "", digits = "", problem = "";
	private RaceSetup setup = new RaceSetup();
	private BikeClass bike = BikeClass.SUPERBIKE_1000, peerBike = BikeClass.SUPERBIKE_1000;
	private RiderOutfit outfit = RiderOutfit.STOCK, peerOutfit = RiderOutfit.STOCK;
	private boolean ready, peerReady;
	private long lastPing, lastHeard;
	private RaceSession race;

	public RaceLobby(RaceLink link, String app, LongSupplier clock) {
		this.link = link;
		this.app = app;
		this.clock = clock;
		link.setListener(listener);
	}

	public void host(String riderName, RaceSetup first, BikeClass firstBike, RiderOutfit clothes) {
		if (!begin(riderName, firstBike, clothes)) return;
		host = true;
		setup = first;
		setup.revision = 1;
		go(State.WAITING);
		link.host(name);
	}

	public void search(String riderName, BikeClass firstBike, RiderOutfit clothes) {
		if (!begin(riderName, firstBike, clothes)) return;
		host = false;
		setup = new RaceSetup();
		go(State.SEARCHING);
		link.search(name);
	}

	private boolean begin(String riderName, BikeClass firstBike, RiderOutfit clothes) {
		leave();
		name = Wire.cleanName(riderName);
		bike = peerBike = firstBike;
		outfit = clothes;
		peerOutfit = RiderOutfit.STOCK;
		String reason = link.unavailableReason();
		if (reason == null) return true;
		fail(reason);
		return false;
	}

	public void connect(Found rider) {
		if (state != State.SEARCHING) return;
		peerName = rider.name;
		go(State.CONNECTING);
		link.connect(rider.id);
	}

	public void confirm(boolean yes) {
		if (state != State.CONFIRMING || accepted) return;
		if (!yes) {
			link.confirm(false);
			leave();
			return;
		}
		accepted = true;
		revision++;
		link.confirm(true);
	}

	/** Ends whatever is going on and goes back to the start. */
	public void leave() {
		if (state == State.LOBBY) link.send(Wire.bye());
		if (state != State.IDLE) link.stop();
		reset();
		go(State.IDLE);
	}

	private void reset() {
		if (race != null) race.peerGone();
		race = null;
		found.clear();
		greeted = accepted = ready = peerReady = false;
		peerName = digits = problem = "";
		sync = new ClockSync();
	}

	private void fail(String message) {
		link.stop();
		reset();
		problem = message;
		go(State.PROBLEM);
	}

	private void go(State next) {
		state = next;
		revision++;
	}

	/** Host only: sends the edited setup. Both riders have to tap Ready again. */
	public void setupChanged() {
		if (!host || state != State.LOBBY) return;
		setup.revision++;
		ready = peerReady = false;
		revision++;
		link.send(Wire.setup(setup));
		sendRider();
	}

	public void setBike(BikeClass choice) {
		if (state != State.LOBBY || !canChooseBike()) return;
		bike = choice;
		ready = false;
		// With one bike for both, the other rider agreed to the old one.
		if (host && setup.sameBike) {
			setupChanged();
			return;
		}
		revision++;
		sendRider();
	}

	public boolean canChooseBike() {
		return host || !setup.sameBike;
	}

	public void setReady(boolean on) {
		if (state != State.LOBBY || !greeted || !host && setup.revision == 0) return;
		ready = on;
		revision++;
		sendRider();
	}

	public boolean canStart() {
		return host && state == State.LOBBY && race == null && ready && peerReady;
	}

	/** Host only: opens a race. The other phone joins when it receives the track. */
	public void start() {
		if (canStart()) open(true, bike(), peerBike());
	}

	private void open(boolean asHost, BikeClass own, BikeClass other) {
		race = new RaceSession(link, clock, sync, asHost, setup.copy(), name, peerName, own, other,
				asHost ? outfit : outfit.apartFrom(peerOutfit), asHost ? peerOutfit.apartFrom(outfit) : peerOutfit);
		ready = peerReady = false;
		revision++;
	}

	/** The race that is being loaded or ridden, or null. Lost connections end it here, but not for its screen. */
	public RaceSession race() {
		return race;
	}

	/** Back in the lobby after a race, still connected. */
	public void endRace() {
		if (race == null) return;
		race = null;
		revision++;
		sendRider();
	}

	private void sendRider() {
		link.send(Wire.rider(setup.revision, bike(), outfit, ready));
	}

	public void update() {
		if (state != State.LOBBY) return;
		long now = clock.getAsLong();
		if (now - lastHeard > (race == null ? SILENCE : race.silenceLimit())) {
			fail(peerName + "'s phone stopped answering. Keep Rempit open on both phones and stay close together.");
			return;
		}
		if (race != null && race.isStuck()) {
			link.send(Wire.bye());
			fail(peerName + "'s phone did not load the track.");
			return;
		}
		if (now - lastPing >= (race == null ? PING_EVERY : RaceSession.PING_EVERY)) {
			lastPing = now;
			link.send(Wire.ping(now));
		}
	}

	private final RaceLink.Listener listener = new RaceLink.Listener() {
		@Override
		public void onFound(String id, String riderName) {
			if (state != State.SEARCHING) return;
			drop(id);
			found.add(new Found(id, Wire.cleanName(riderName)));
			revision++;
		}

		@Override
		public void onLost(String id) {
			if (state == State.SEARCHING && drop(id)) revision++;
		}

		@Override
		public void onConfirm(String riderName, String code) {
			if (state != State.WAITING && state != State.CONNECTING) return;
			peerName = Wire.cleanName(riderName);
			digits = code;
			go(State.CONFIRMING);
		}

		@Override
		public void onConnected() {
			if (state != State.CONFIRMING) return;
			lastHeard = clock.getAsLong();
			lastPing = 0;
			go(State.LOBBY);
			link.send(Wire.hello(app, name));
		}

		@Override
		public void onDisconnected() {
			if (state == State.LOBBY || state == State.CONFIRMING) fail(peerName + " is no longer connected.");
		}

		@Override
		public void onProblem(RaceLink.Problem p, String detail) {
			if (state == State.IDLE || state == State.PROBLEM) return;
			String more = detail == null || detail.isEmpty() ? "" : "\n(" + detail + ")";
			switch (p) {
			case PERMISSION:
				fail("Rempit needs permission to find phones near you. Allow it, then try again.");
				break;
			case RADIO:
				fail("Turn on Bluetooth, Wi-Fi and Location on both phones, then try again." + more);
				break;
			case REJECTED:
				fail("The other phone did not accept.");
				break;
			default:
				fail("The phones could not connect. Move them closer and try again." + more);
			}
		}

		@Override
		public void onMessage(byte[] data, long receivedMs) {
			if (state != State.LOBBY) return;
			received = receivedMs;
			if (Wire.read(data, handler)) lastHeard = Math.max(lastHeard, receivedMs);
		}
	};

	private boolean drop(String id) {
		return found.removeIf(f -> f.id.equals(id));
	}

	private long received;

	private final Wire.Handler handler = new Wire.Handler() {
		@Override
		public void onHello(int protocol, String peerApp, String riderName) {
			peerName = Wire.cleanName(riderName);
			if (protocol != Wire.PROTOCOL) {
				boolean older = protocol < Wire.PROTOCOL;
				String who = peerName;
				mismatch(older
						? "Update Rempit on " + who + "'s phone. It has " + peerApp + " and yours has " + app + "."
						: "Update Rempit on this phone. It has " + app + " and " + who + "'s has " + peerApp + ".");
				return;
			}
			greeted = true;
			revision++;
			if (host) link.send(Wire.setup(setup));
			sendRider();
		}

		@Override
		public void onSetup(RaceSetup s) {
			if (host || s.revision <= setup.revision) return;
			setup = s;
			ready = peerReady = false;
			revision++;
			sendRider();
		}

		@Override
		public void onRider(int forRevision, BikeClass riderBike, RiderOutfit clothes, boolean isReady) {
			peerOutfit = clothes;
			peerBike = riderBike;
			peerReady = isReady && forRevision == setup.revision;
			revision++;
		}

		@Override
		public void onPing(long t0) {
			link.send(Wire.pong(t0, received, clock.getAsLong()));
		}

		@Override
		public void onPong(long t0, long t1, long t2) {
			sync.add(t0, t1, t2, received);
		}

		@Override
		public void onBye() {
			if (race != null) race.peerLeft();
			fail(peerName + " left.");
		}

		@Override
		public void onTrack(BikeClass hostBike, BikeClass guestBike, float[] geometry) {
			if (host || race != null || setup.revision == 0) return;
			open(false, guestBike, hostBike);
			race.receiveTrack(geometry);
		}

		@Override
		public void onLoaded(int checksum) {
			if (race == null || race.peerLoaded(checksum)) return;
			link.send(Wire.bye());
			fail("The two phones did not get the same track. Try again.");
		}

		@Override
		public void onGo(long start) {
			if (race != null) race.go(start);
		}

		@Override
		public void onState(RaceState s) {
			if (race != null) race.peerState(s);
		}

		@Override
		public void onFinish(int raceMs) {
			if (race != null) race.peerFinish(raceMs);
		}
	};

	/** Shows the version message without cutting the link, which could drop our own greeting on its way. */
	private void mismatch(String message) {
		reset();
		problem = message;
		go(State.PROBLEM);
	}

	public State state() {
		return state;
	}

	/** Goes up whenever something a screen shows has changed, except the delay. */
	public int revision() {
		return revision;
	}

	public boolean isHost() {
		return host;
	}

	/** True once the player has accepted the code and only the other rider's answer is missing. */
	public boolean isAccepted() {
		return accepted;
	}

	public List<Found> found() {
		return found;
	}

	public String digits() {
		return digits;
	}

	public String problem() {
		return problem;
	}

	public String name() {
		return name;
	}

	public String peerName() {
		return peerName;
	}

	/** The host may edit this and then call {@link #setupChanged}. */
	public RaceSetup setup() {
		return setup;
	}

	public BikeClass bike() {
		return !host && setup.sameBike ? peerBike : bike;
	}

	public BikeClass peerBike() {
		return host && setup.sameBike ? bike : peerBike;
	}

	public boolean isReady() {
		return ready;
	}

	public boolean isPeerReady() {
		return peerReady;
	}

	public ClockSync sync() {
		return sync;
	}
}
