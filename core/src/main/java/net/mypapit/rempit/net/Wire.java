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
import net.mypapit.rempit.RiderOutfit;
import net.mypapit.rempit.scenery.Scenery;
import net.mypapit.rempit.track.CircuitPreset;

/** Messages between the two phones: big-endian, one type byte first. */
public final class Wire {
	/** Raise this when a message, an enum below or bike handling changes. */
	public static final int PROTOCOL = 4;
	public static final int MAX_NAME = 16;

	private static final byte HELLO = 1, SETUP = 2, RIDER = 3, PING = 4, PONG = 5, BYE = 6,
			TRACK = 7, LOADED = 8, GO = 9, STATE = 10, FINISH = 11;
	private static final int MAX_TEXT_BYTES = 64;
	/** Numbers per road segment: x, y, left, right and angle for both ends. */
	static final int SEGMENT_FLOATS = 10;
	/** Keeps the track message inside the 32 KB that Nearby allows. */
	static final int MAX_SEGMENTS = 800;
	/** No circuit reaches this far from the start, in game units. */
	private static final float FAR = 1e6f;

	public interface Handler {
		void onHello(int protocol, String app, String name);

		void onSetup(RaceSetup setup);

		void onRider(int revision, BikeClass bike, RiderOutfit outfit, boolean ready);

		void onPing(long t0);

		void onPong(long t0, long t1, long t2);

		void onBye();

		/** @param geometry {@link #SEGMENT_FLOATS} numbers for each road segment */
		void onTrack(BikeClass hostBike, BikeClass guestBike, float[] geometry);

		void onLoaded(int checksum);

		/** @param start when the race starts, on the host's clock */
		void onGo(long start);

		void onState(RaceState state);

		void onFinish(int raceMs);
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

	public static byte[] rider(int revision, BikeClass bike, RiderOutfit outfit, boolean ready) {
		return done(start(RIDER).putInt(revision).put((byte) bike.ordinal()).putShort((short) outfit.pack())
				.put((byte) (ready ? 1 : 0)));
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

	public static byte[] track(BikeClass hostBike, BikeClass guestBike, float[] geometry) {
		ByteBuffer b = ByteBuffer.allocate(5 + geometry.length * 4).put(TRACK);
		b.put((byte) hostBike.ordinal()).put((byte) guestBike.ordinal());
		b.putShort((short) (geometry.length / SEGMENT_FLOATS));
		for (float f : geometry) b.putFloat(f);
		return b.array();
	}

	public static byte[] loaded(int checksum) {
		return done(start(LOADED).putInt(checksum));
	}

	public static byte[] go(long start) {
		return done(start(GO).putLong(start));
	}

	public static byte[] state(RaceState s) {
		return done(start(STATE).putInt(s.time).putFloat(s.x).putFloat(s.z).putFloat(s.heading).putFloat(s.distance)
				.putFloat(s.speed).putShort(angle(s.lean)).putShort(angle(s.pitch))
				.put((byte) s.stunt).put((byte) s.phase).put((byte) s.flags));
	}

	public static byte[] finish(int raceMs) {
		return done(start(FINISH).putInt(raceMs));
	}

	/** Same track, same number, on both phones. */
	static int checksum(float[] geometry) {
		return Arrays.hashCode(geometry);
	}

	private static short angle(float degrees) {
		return (short) Math.round(Math.max(-180, Math.min(180, degrees)) * 100);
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
				RiderOutfit outfit = RiderOutfit.unpack(b.getShort());
				boolean ready = b.get() != 0;
				if (b.hasRemaining() || bike == null) return false;
				handler.onRider(revision, bike, outfit, ready);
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
			case TRACK: {
				BikeClass hostBike = pick(BikeClass.values(), b.get()), guestBike = pick(BikeClass.values(), b.get());
				int n = b.getShort();
				if (hostBike == null || guestBike == null || n < 2 || n > MAX_SEGMENTS
						|| b.remaining() != n * SEGMENT_FLOATS * 4) return false;
				float[] geometry = new float[n * SEGMENT_FLOATS];
				for (int i = 0; i < geometry.length; i++) {
					geometry[i] = b.getFloat();
					if (!within(geometry[i])) return false;
				}
				handler.onTrack(hostBike, guestBike, geometry);
				return true;
			}
			case LOADED: {
				int checksum = b.getInt();
				if (b.hasRemaining()) return false;
				handler.onLoaded(checksum);
				return true;
			}
			case GO: {
				long start = b.getLong();
				if (b.hasRemaining()) return false;
				handler.onGo(start);
				return true;
			}
			case STATE: {
				RaceState s = new RaceState();
				s.time = b.getInt();
				s.x = b.getFloat();
				s.z = b.getFloat();
				s.heading = b.getFloat();
				s.distance = b.getFloat();
				s.speed = b.getFloat();
				s.lean = b.getShort() / 100f;
				s.pitch = b.getShort() / 100f;
				s.stunt = b.get();
				s.phase = b.get();
				s.flags = b.get();
				if (b.hasRemaining() || !within(s.x) || !within(s.z) || !within(s.heading) || !within(s.distance)
						|| !(s.speed >= 0 && s.speed < 1000)) return false;
				handler.onState(s);
				return true;
			}
			case FINISH: {
				int raceMs = b.getInt();
				if (b.hasRemaining() || raceMs < 0) return false;
				handler.onFinish(raceMs);
				return true;
			}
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

	/** False for NaN and infinity too. */
	private static boolean within(float f) {
		return f > -FAR && f < FAR;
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
