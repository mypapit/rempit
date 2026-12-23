/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

/**
 * A connection to one other phone. The game talks only to this interface, so the library behind
 * it can be replaced. Every listener call arrives on the game thread.
 */
public interface RaceLink {
	enum Problem {
		/** The player refused a permission. */
		PERMISSION,
		/** Bluetooth, Wi-Fi or Location is off or not usable. */
		RADIO,
		/** The other rider said no, or the pairing timed out. */
		REJECTED,
		/** The connection could not be made for another reason. */
		FAILED
	}

	interface Listener {
		void onFound(String id, String name);

		void onLost(String id);

		/** Both phones show the same digits. Answer with {@link #confirm}. */
		void onConfirm(String name, String digits);

		void onConnected();

		void onDisconnected();

		void onProblem(Problem problem, String detail);

		/** @param receivedMs {@link #now} when the message reached this phone, before waiting for a frame */
		void onMessage(byte[] data, long receivedMs);
	}

	/** Null when the link can be used, otherwise a sentence for the player. */
	String unavailableReason();

	void setListener(Listener listener);

	/** Lets other phones find this one. */
	void host(String name);

	void search(String name);

	void connect(String id);

	void confirm(boolean accept);

	/** Messages arrive complete and in the order they were sent. */
	void send(byte[] data);

	/** Messages handed to {@link #send} that have not left this phone yet. */
	int pending();

	/** Drops the connection and stops hosting and searching. No listener call follows for it. */
	void stop();

	/** The clock used for all race messages. It never jumps, unlike the time of day. */
	static long now() {
		return System.nanoTime() / 1000000L;
	}
}
