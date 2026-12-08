package net.mypapit.rempit;

/** Metric/Imperial speed display. The game runs in km/h internally. */
public final class SpeedUnits {
	public static final float MPH_PER_KMH = 0.621371f;

	private SpeedUnits() {
	}

	public static int display(float kmh, boolean imperial) {
		return Math.round(imperial ? kmh * MPH_PER_KMH : kmh);
	}

	public static String unit(boolean imperial) {
		return imperial ? "MPH" : "KM/H";
	}
}
