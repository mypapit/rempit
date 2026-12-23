/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.Random;

/** Two phones in one test, with a delay, a dropout switch and different clocks. */
final class FakeLink implements RaceLink {
	static final class Air {
		long time;
		int delay = 20;
		/** Extra delay for single messages. They still arrive in order. */
		int jitter;
		final Random random = new Random(7);
		boolean silent;
		final FakeLink a = new FakeLink(this, 0), b = new FakeLink(this, 5000);

		Air() {
			a.peer = b;
			b.peer = a;
		}

		/** Runs both lobbies for a while, one 10 ms step at a time. */
		void run(int ms, RaceLobby... lobbies) {
			for (long end = time + ms; time < end;) {
				time += 10;
				a.deliver();
				b.deliver();
				for (RaceLobby lobby : lobbies) lobby.update();
			}
		}
	}

	private record Packet(long at, byte[] data) {
	}

	private final Air air;
	private final long skew;
	private final Queue<Packet> inbox = new ArrayDeque<>();
	FakeLink peer;
	Listener listener;
	String unavailable, name;
	boolean accepted, connected;
	private long lastArrival;
	int pending;

	FakeLink(Air air, long skew) {
		this.air = air;
		this.skew = skew;
	}

	long clock() {
		return air.time + skew;
	}

	private void deliver() {
		while (!inbox.isEmpty() && inbox.peek().at <= air.time) {
			Packet p = inbox.poll();
			if (connected) listener.onMessage(p.data, clock());
		}
	}

	@Override
	public String unavailableReason() {
		return unavailable;
	}

	@Override
	public void setListener(Listener l) {
		listener = l;
	}

	@Override
	public void host(String n) {
		name = n;
		peer.listener.onFound("host", n);
	}

	@Override
	public void search(String n) {
		name = n;
		if (peer.name != null) listener.onFound("host", peer.name);
	}

	@Override
	public void connect(String id) {
		listener.onConfirm(peer.name, "4821");
		peer.listener.onConfirm(name, "4821");
	}

	@Override
	public void confirm(boolean yes) {
		if (!yes) {
			peer.listener.onProblem(Problem.REJECTED, "");
			return;
		}
		accepted = true;
		if (!peer.accepted) return;
		connected = peer.connected = true;
		listener.onConnected();
		peer.listener.onConnected();
	}

	@Override
	public void send(byte[] data) {
		if (!connected || air.silent) return;
		lastArrival = Math.max(lastArrival, air.time + air.delay + (air.jitter > 0 ? air.random.nextInt(air.jitter) : 0));
		peer.inbox.add(new Packet(lastArrival, data));
	}

	@Override
	public int pending() {
		return pending;
	}

	@Override
	public void stop() {
		connected = accepted = false;
		name = null;
	}
}
