/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.net;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.ConfigHelper.RideTime;
import net.mypapit.rempit.scenery.Scenery;
import net.mypapit.rempit.track.CircuitPreset;

/** Messages between the two phones: big-endian, one type byte first. */
public final class Wire {
	/** Raise this when a message, an enum below or bike handling changes. */
	public static final int PROTOCOL = 1;
	public static final int MAX_NAME = 16;

	private static final byte HELLO = 1, SETUP = 2, RIDER = 3, PING = 4, PONG = 5, BYE = 6;
	private static final int MAX_TEXT_BYTES = 64;

	public interface Handler {
		void onHello(int protocol, String app, String name);

		void onSetup(RaceSetup setup);

		void onRider(int revision, BikeClass bike, boolean ready);

		void onPing(long t0);

		void onPong(long t0, long t1, long t2);

		void onBye();
	}

	private Wire() {
	}

	public static byte[] hello(String app, String name) {
		return hello(PROTOCOL, app, name);
	}

	static byte[] hello(int protocol, String app, String name) {
		ByteBuffer b = start(HELLO).putShort((short) protocol);
		text(b, app);
		text(b, name);
		return done(b);
	}

	public static byte[] setup(RaceSetup s) {
		return done(start(SETUP).putInt(s.revision).put((byte) s.circuit.ordinal()).putInt(s.seed)
				.put((byte) s.scenery.ordinal()).put((byte) s.time.ordinal()).put((byte) (s.sameBike ? 1 : 0)));
	}

	public static byte[] rider(int revision, BikeClass bike, boolean ready) {
		return done(start(RIDER).putInt(revision).put((byte) bike.ordinal()).put((byte) (ready ? 1 : 0)));
	}

	public static byte[] ping(long t0) {
		return done(start(PING).putLong(t0));
	}

	public static byte[] pong(long t0, long t1, long t2) {
		return done(start(PONG).putLong(t0).putLong(t1).putLong(t2));
	}

	public static byte[] bye() {
		return new byte[] { BYE };
	}

	/** Passes one message to the handler. Returns false, without calling it, when the data is not valid. */
	public static boolean read(byte[] data, Handler handler) {
		if (data == null || data.length == 0) return false;
		ByteBuffer b = ByteBuffer.wrap(data);
		try {
			switch (b.get()) {
			case HELLO: {
				int protocol = b.getShort() & 0xffff;
				// A newer version may add fields, but must keep these first, so mismatches can be reported.
				String app = text(b);
				String name = text(b);
				if (app == null || name == null) return false;
				if (protocol == PROTOCOL && b.hasRemaining()) return false;
				handler.onHello(protocol, app, name);
				return true;
			}
			case SETUP: {
				RaceSetup s = new RaceSetup();
				s.revision = b.getInt();
				s.circuit = pick(CircuitPreset.values(), b.get());
				s.seed = b.getInt();
				s.scenery = pick(Scenery.values(), b.get());
				s.time = pick(RideTime.values(), b.get());
				s.sameBike = b.get() != 0;
				if (b.hasRemaining() || s.circuit == null || s.scenery == null || s.time == null || s.seed <= 0) return false;
				handler.onSetup(s);
				return true;
			}
			case RIDER: {
				int revision = b.getInt();
				BikeClass bike = pick(BikeClass.values(), b.get());
				boolean ready = b.get() != 0;
				if (b.hasRemaining() || bike == null) return false;
				handler.onRider(revision, bike, ready);
				return true;
			}
			case PING: {
				long t0 = b.getLong();
				if (b.hasRemaining()) return false;
				handler.onPing(t0);
				return true;
			}
			case PONG: {
				long t0 = b.getLong(), t1 = b.getLong(), t2 = b.getLong();
				if (b.hasRemaining()) return false;
				handler.onPong(t0, t1, t2);
				return true;
			}
			case BYE:
				if (b.hasRemaining()) return false;
				handler.onBye();
				return true;
			default:
				return false;
			}
		} catch (BufferUnderflowException e) {
			return false;
		}
	}

	/** Trims a rider name to what the messages and the screens can hold. */
	public static String cleanName(String raw) {
		StringBuilder out = new StringBuilder();
		String s = raw == null ? "" : raw.trim();
		for (int i = 0; i < s.length() && out.length() < MAX_NAME; i++) {
			char c = s.charAt(i);
			// The menu fonts hold Latin letters only.
			if (c >= ' ' && c < 0x7f || c >= 0xa0 && c <= 0xff) out.append(c);
		}
		String name = out.toString().trim();
		return name.isEmpty() ? "Rider" : name;
	}

	private static <T> T pick(T[] values, byte index) {
		return index >= 0 && index < values.length ? values[index] : null;
	}

	private static ByteBuffer start(byte type) {
		return ByteBuffer.allocate(160).put(type);
	}

	private static byte[] done(ByteBuffer b) {
		return Arrays.copyOf(b.array(), b.position());
	}

	private static void text(ByteBuffer b, String s) {
		byte[] raw = s.getBytes(StandardCharsets.UTF_8);
		int n = Math.min(raw.length, MAX_TEXT_BYTES);
		b.put((byte) n).put(raw, 0, n);
	}

	private static String text(ByteBuffer b) {
		int n = b.get();
		if (n < 0 || n > MAX_TEXT_BYTES || n > b.remaining()) return null;
		byte[] raw = new byte[n];
		b.get(raw);
		return new String(raw, StandardCharsets.UTF_8);
	}
}
