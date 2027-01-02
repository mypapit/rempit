/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

import net.mypapit.rempit.track.CircuitPreset;

public class ConfigHelper {
	public static final String PREFS_NAME = "net.mypapit.rempit.prefs";
	public static final int DEFAULT_TRACK_SEED = 999939;
	private static final String KEY_CONTROL_MODE = "control_mode";
	private static final String KEY_STICK_SENSITIVITY = "stick_sensitivity";
	public static final int STICK_SENSITIVITY_MIN = 1;
	public static final int STICK_SENSITIVITY_MAX = 10;
	public static final int STICK_SENSITIVITY_DEFAULT = 4;
	private static final String KEY_RIDE_TIME = "ride_time";
	private static final String KEY_BLOOM = "bloom_enabled";
	private static final String KEY_MOTION_BLUR = "motion_blur_enabled";
	private static final String KEY_ANTI_ALIASING = "anti_aliasing_enabled";
	private static final String KEY_RESOLUTION_SCALE = "resolution_scale";
	private static final String KEY_EFFECTS_QUALITY = "effects_quality";
	private static final String KEY_REDUCED_MOTION = "reduced_motion";
	private static final String KEY_GHOST = "ghost_enabled";
	private static final String KEY_IMPERIAL = "units_imperial";
	private static final String KEY_ANNOUNCER = "announcer_enabled";
	private static final String KEY_TRACK_SEED = "track_seed";
	private static final String KEY_USE_CUSTOM_SEED = "use_custom_seed";
	private static final String KEY_BIKE_CLASS = "bike_class";
	private static final String KEY_GAME_MODE = "game_mode";
	private static final String KEY_OUTLAW_LEVEL = "outlaw_level";
	private static final String KEY_CIRCUIT = "circuit_preset";
	private static final String KEY_SCENERY = "scenery_choice";
	private static final String KEY_RIDER_OUTFIT = "rider_outfit";
	public static final String SCENERY_AUTO = "AUTO";

	public enum BikeClass {
		// Top speed 72 x 1.5 = 108 km/h, like a real 125 cc underbone. Superman from 82 km/h.
		// Kapcai pulls slower (26) than it brakes (38), so braking and wikang entry are unchanged.
		KAPCAI_125("Kapcai 125", 0.80f, 72f, 26f, 38f, 0.60f, 55f, 1.08f, 1, BikeHandling.AGILE),
		SPORT_250("Sport 250", 0.90f, 165f, 44f, 44f, 0.80f, 96f, 1.12f, 2, BikeHandling.BALANCED),
		SUPERBIKE_1000("Superbike 1000", 1.00f, 200f, 50f, 50f, 1.00f, 110f, 1.00f, 0, BikeHandling.STABLE);

		public final String displayName;
		public final float visualScale;
		public final float maxEngineOutput;
		/** Engine output gained per second at full throttle. */
		public final float accelRate;
		/** Engine output shed per second at full brake. */
		public final float brakeRate;
		public final float scoreMultiplier;
		public final float supermanThreshold;
		public final float enginePitchScale;
		public final int liveryId;
		public final BikeHandling handling;

		BikeClass(String displayName, float visualScale, float maxEngineOutput, float accelRate, float brakeRate,
				float scoreMultiplier, float supermanThreshold, float enginePitchScale, int liveryId, BikeHandling handling) {
			this.displayName = displayName;
			this.visualScale = visualScale;
			this.maxEngineOutput = maxEngineOutput;
			this.accelRate = accelRate;
			this.brakeRate = brakeRate;
			this.scoreMultiplier = scoreMultiplier;
			this.supermanThreshold = supermanThreshold;
			this.enginePitchScale = enginePitchScale;
			this.liveryId = liveryId;
			this.handling = handling;
		}

		/**
		 * Resolves a stored enum name or display label, including labels saved by older
		 * builds (the Kapcai was called "Kapcai 150" / KAPCAI_150 before it became a 125).
		 * Returns null when nothing matches.
		 */
		public static BikeClass fromStoredName(String raw) {
			if (raw == null) return null;
			String key = raw.trim();
			if (key.equals("KAPCAI_150") || key.equalsIgnoreCase("Kapcai 150")) return KAPCAI_125;
			for (BikeClass bc : values()) {
				if (bc.name().equals(key) || bc.displayName.equalsIgnoreCase(key)) return bc;
			}
			return null;
		}
	}

	public enum EffectsQuality {
		LOW(0.75f, false, false, false, 1, 0.25f),
		MEDIUM(0.85f, true, true, true, 1, 0.38f),
		HIGH(1.00f, true, true, true, 2, 0.50f);

		public final float resolutionScale;
		public final boolean defaultBloom;
		public final boolean defaultMotionBlur;
		public final boolean defaultAntiAliasing;
		public final int blurPasses;
		public final float maxMotionBlur;

		EffectsQuality(float resolutionScale, boolean defaultBloom, boolean defaultMotionBlur,
				boolean defaultAntiAliasing, int blurPasses, float maxMotionBlur) {
			this.resolutionScale = resolutionScale;
			this.defaultBloom = defaultBloom;
			this.defaultMotionBlur = defaultMotionBlur;
			this.defaultAntiAliasing = defaultAntiAliasing;
			this.blurPasses = blurPasses;
			this.maxMotionBlur = maxMotionBlur;
		}
	}

	/** What a run is scored on. */
	public enum GameMode {
		TIME("Time Attack", "Race the clock to the finish line"),
		STUNTS("Stunt Show", "Chain tricks for marks, then finish"),
		OUTLAW("Outlaw", "Beat the police and two street racers");

		public final String displayName;
		public final String tagline;

		GameMode(String displayName, String tagline) {
			this.displayName = displayName;
			this.tagline = tagline;
		}

		public static GameMode fromStoredName(String raw) {
			if (raw != null) {
				for (GameMode m : values()) {
					if (m.name().equals(raw.trim())) return m;
				}
			}
			return null;
		}
	}

	/** How hard the Outlaw rivals ride. */
	public enum OutlawLevel {
		EASY("Easy"),
		NORMAL("Normal"),
		HARD("Hard");

		public final String displayName;

		OutlawLevel(String displayName) {
			this.displayName = displayName;
		}

		public static OutlawLevel fromStoredName(String raw) {
			if (raw != null) {
				for (OutlawLevel level : values()) {
					if (level.name().equals(raw.trim())) return level;
				}
			}
			return null;
		}
	}

	/** The mode as shown to the player. Outlaw includes its level. */
	static String modeLabel(GameMode mode, OutlawLevel level) {
		return mode == GameMode.OUTLAW && level != null ? mode.displayName + " " + level.displayName : mode.displayName;
	}

	public enum RideTime {
		DAY,
		NIGHT
	}

	public static enum MotorcycleControlMode {
		CombinedButton,
		CombinedDeviceRot,
		CombinedJoystick,
		CSButtonLeanButton,
		CSButtonLeanDeviceRot,
		CSJoystickLeanDeviceRot,
		/** Floating stick that appears under the thumb; sideways steers, up/down = throttle/brake. */
		FloatingStick
	}

	private static Preferences prefs() {
		return Gdx.app.getPreferences(PREFS_NAME);
	}

	public static float getResolutionReduction() {
		EffectsQuality q = getEffectsQuality();
		return prefs().getFloat(KEY_RESOLUTION_SCALE, q.resolutionScale);
	}

	public static EffectsQuality getEffectsQuality() {
		String saved = prefs().getString(KEY_EFFECTS_QUALITY, EffectsQuality.MEDIUM.name());
		try {
			return EffectsQuality.valueOf(saved);
		} catch (IllegalArgumentException e) {
			return EffectsQuality.MEDIUM;
		}
	}

	public static void setEffectsQuality(EffectsQuality quality) {
		Preferences p = prefs();
		p.putString(KEY_EFFECTS_QUALITY, quality.name());
		p.putFloat(KEY_RESOLUTION_SCALE, quality.resolutionScale);
		p.putBoolean(KEY_BLOOM, quality.defaultBloom);
		p.putBoolean(KEY_MOTION_BLUR, quality.defaultMotionBlur);
		p.putBoolean(KEY_ANTI_ALIASING, quality.defaultAntiAliasing);
		p.flush();
	}

	public static float getLookIntoCornerLevel() {
		return 0.8f;
	}

	public static boolean turnOnBloomEffect() {
		return prefs().getBoolean(KEY_BLOOM, getEffectsQuality().defaultBloom);
	}

	public static void setTurnOnBloomEffect(boolean enabled) {
		Preferences p = prefs();
		p.putBoolean(KEY_BLOOM, enabled);
		p.flush();
	}

	public static boolean turnOnMotionBlurEffect() {
		return prefs().getBoolean(KEY_MOTION_BLUR, getEffectsQuality().defaultMotionBlur);
	}

	public static void setTurnOnMotionBlurEffect(boolean enabled) {
		Preferences p = prefs();
		p.putBoolean(KEY_MOTION_BLUR, enabled);
		p.flush();
	}

	public static boolean isReducedMotion() {
		return prefs().getBoolean(KEY_REDUCED_MOTION, false);
	}

	public static void setReducedMotion(boolean reducedMotion) {
		Preferences p = prefs();
		p.putBoolean(KEY_REDUCED_MOTION, reducedMotion);
		p.flush();
	}

	/** Time Attack ghost bike of your best run. On by default. */
	public static boolean isGhostEnabled() {
		return prefs().getBoolean(KEY_GHOST, true);
	}

	public static void setGhostEnabled(boolean enabled) {
		Preferences p = prefs();
		p.putBoolean(KEY_GHOST, enabled);
		p.flush();
	}

	/** Announcer voice for stunts and combos. On by default. */
	public static boolean isAnnouncerEnabled() {
		return prefs().getBoolean(KEY_ANNOUNCER, true);
	}

	public static void setAnnouncerEnabled(boolean enabled) {
		Preferences p = prefs();
		p.putBoolean(KEY_ANNOUNCER, enabled);
		p.flush();
	}

	private static Boolean imperialCache;

	/** Speed units: false = metric (km/h, default), true = imperial (mph). */
	public static boolean isImperialUnits() {
		if (imperialCache == null) imperialCache = prefs().getBoolean(KEY_IMPERIAL, false);
		return imperialCache;
	}

	public static void setImperialUnits(boolean imperial) {
		imperialCache = imperial;
		Preferences p = prefs();
		p.putBoolean(KEY_IMPERIAL, imperial);
		p.flush();
	}

	public static boolean isEffectiveMotionBlurEnabled() {
		return turnOnMotionBlurEffect() && !isReducedMotion();
	}

	public static boolean turnOnFrameBufferLinearFilter() {
		return true;
	}

	public static boolean turnOnModelTextureLinearFilter() {
		return true;
	}

	public static void setTurnOnModelTextureLinearFilter(boolean b) {
		StaticModelTextureFilterConfigManager.updateFilter();
	}

	public static boolean turnOnAntiAliasing() {
		return prefs().getBoolean(KEY_ANTI_ALIASING, getEffectsQuality().defaultAntiAliasing);
	}

	public static void setTurnOnAntiAliasing(boolean enabled) {
		Preferences p = prefs();
		p.putBoolean(KEY_ANTI_ALIASING, enabled);
		p.flush();
	}

	static boolean usesTilt(MotorcycleControlMode mode) {
		return mode == MotorcycleControlMode.CombinedDeviceRot || mode == MotorcycleControlMode.CSButtonLeanDeviceRot
				|| mode == MotorcycleControlMode.CSJoystickLeanDeviceRot;
	}

	public static boolean turnOnCameraDeviceRot() {
		return usesTilt(getMotorcycleControlMode());
	}

	static TiltCalibration tilt() {
		Preferences p = prefs();
		return new TiltCalibration(p.getFloat("tilt_centre", 0), p.getFloat("tilt_dead", 0),
				p.getFloat("tilt_full", 22.5f));
	}

	static void saveTilt(TiltCalibration tilt) {
		prefs().putFloat("tilt_centre", tilt.centre).putFloat("tilt_dead", tilt.dead)
				.putFloat("tilt_full", tilt.full).flush();
	}

	static boolean mirrored() { return prefs().getBoolean("mirrored", false); }
	static int controlSize() { return Math.max(80, Math.min(120, prefs().getInteger("control_size", 100))); }
	static void saveLayout(boolean mirrored, int size) {
		prefs().putBoolean("mirrored", mirrored).putInteger("control_size", size).flush();
	}

	static boolean stickPedals() { return prefs().getBoolean("stick_pedals", true); }
	static void setStickPedals(boolean enabled) { prefs().putBoolean("stick_pedals", enabled).flush(); }
	static boolean vibration() { return prefs().getBoolean("vibration", true); }
	static void setVibration(boolean enabled) { prefs().putBoolean("vibration", enabled).flush(); }
	static void vibrate(int ms) {
		if (vibration() && Gdx.input.isPeripheralAvailable(com.badlogic.gdx.Input.Peripheral.Vibrator))
			Gdx.input.vibrate(ms);
	}

	static int seenHints() { return prefs().getInteger("ride_hints", 0); }
	static void setSeenHints(int mask) { prefs().putInteger("ride_hints", mask).flush(); }

	public static float getCombinedLeanAndCounterSteeringBlendingFactor() {
		return 0.75f;
	}

	public static MotorcycleControlMode getMotorcycleControlMode() {
		// New installs start on the Floating Stick. Players who already picked a mode keep it.
		String saved = prefs().getString(KEY_CONTROL_MODE, MotorcycleControlMode.FloatingStick.name());
		try {
			return MotorcycleControlMode.valueOf(saved);
		} catch (IllegalArgumentException e) {
			return MotorcycleControlMode.FloatingStick;
		}
	}

	/** Floating Stick steering sensitivity, 1 (gentle) to 10 (twitchy). */
	public static int getStickSensitivity() {
		if (cachedStickSensitivity < 0) {
			cachedStickSensitivity = clampStickSensitivity(prefs().getInteger(KEY_STICK_SENSITIVITY, STICK_SENSITIVITY_DEFAULT));
		}
		return cachedStickSensitivity;
	}

	public static void setStickSensitivity(int level) {
		cachedStickSensitivity = clampStickSensitivity(level);
		Preferences p = prefs();
		p.putInteger(KEY_STICK_SENSITIVITY, cachedStickSensitivity);
		p.flush();
	}

	/** Read every frame by the stick, so it is cached instead of hitting preferences. */
	private static int cachedStickSensitivity = -1;

	public static int clampStickSensitivity(int level) {
		return Math.max(STICK_SENSITIVITY_MIN, Math.min(STICK_SENSITIVITY_MAX, level));
	}

	public static void setMotorcycleControlMode(MotorcycleControlMode mode) {
		Preferences p = prefs();
		p.putString(KEY_CONTROL_MODE, mode.name());
		p.flush();
	}

	/** Set during a two-player race, which uses the host's choice without changing the saved one. */
	private static RideTime raceRideTime;

	static void setRaceRideTime(RideTime rideTime) {
		raceRideTime = rideTime;
	}

	static boolean isRideTimeFixed() {
		return raceRideTime != null;
	}

	public static RideTime getRideTime() {
		if (raceRideTime != null) return raceRideTime;
		String saved = prefs().getString(KEY_RIDE_TIME, RideTime.DAY.name());
		try {
			return RideTime.valueOf(saved);
		} catch (IllegalArgumentException e) {
			return RideTime.DAY;
		}
	}

	public static void setRideTime(RideTime rideTime) {
		Preferences p = prefs();
		p.putString(KEY_RIDE_TIME, rideTime.name());
		p.flush();
	}

	public static int getTrackDecorationQuota() {
		return 5;
	}

	public static boolean isUseCustomSeed() {
		return prefs().getBoolean(KEY_USE_CUSTOM_SEED, false);
	}

	public static void setUseCustomSeed(boolean enabled) {
		Preferences p = prefs();
		p.putBoolean(KEY_USE_CUSTOM_SEED, enabled);
		p.flush();
	}

	public static int getTrackSeed() {
		int saved = prefs().getInteger(KEY_TRACK_SEED, DEFAULT_TRACK_SEED);
		return sanitizeSeed(saved);
	}

	public static void setTrackSeed(int seed) {
		Preferences p = prefs();
		p.putInteger(KEY_TRACK_SEED, sanitizeSeed(seed));
		p.flush();
	}

	public static int sanitizeSeed(int seed) {
		if (seed <= 0) return DEFAULT_TRACK_SEED;
		return Math.min(seed, 999999999);
	}

	/** A random six-digit track code. */
	static int randomSeed() {
		return 100000 + new java.util.Random().nextInt(900000);
	}

	public static int randomizeTrackSeed() {
		int seed = randomSeed();
		Preferences p = prefs();
		p.putInteger(KEY_TRACK_SEED, seed);
		p.putBoolean(KEY_USE_CUSTOM_SEED, true);
		p.flush();
		return seed;
	}

	public static BikeClass getBikeClass() {
		String saved = prefs().getString(KEY_BIKE_CLASS, BikeClass.SUPERBIKE_1000.name());
		BikeClass bc = BikeClass.fromStoredName(saved);
		return bc != null ? bc : BikeClass.SUPERBIKE_1000;
	}

	public static void setBikeClass(BikeClass bikeClass) {
		Preferences p = prefs();
		p.putString(KEY_BIKE_CLASS, bikeClass.name());
		p.flush();
	}

	/** The clothes the player chose for their own rider. */
	public static RiderOutfit getRiderOutfit() {
		return RiderOutfit.unpack(prefs().getInteger(KEY_RIDER_OUTFIT, RiderOutfit.STOCK.pack()));
	}

	public static void setRiderOutfit(RiderOutfit outfit) {
		Preferences p = prefs();
		p.putInteger(KEY_RIDER_OUTFIT, outfit.pack());
		p.flush();
	}

	public static GameMode getGameMode() {
		GameMode m = GameMode.fromStoredName(prefs().getString(KEY_GAME_MODE, GameMode.STUNTS.name()));
		return m != null ? m : GameMode.STUNTS;
	}

	public static void setGameMode(GameMode mode) {
		Preferences p = prefs();
		p.putString(KEY_GAME_MODE, mode.name());
		p.flush();
	}

	public static OutlawLevel getOutlawLevel() {
		OutlawLevel level = OutlawLevel.fromStoredName(prefs().getString(KEY_OUTLAW_LEVEL, OutlawLevel.NORMAL.name()));
		return level != null ? level : OutlawLevel.NORMAL;
	}

	public static void setOutlawLevel(OutlawLevel level) {
		Preferences p = prefs();
		p.putString(KEY_OUTLAW_LEVEL, level.name());
		p.flush();
	}

	public static CircuitPreset getCircuit() {
		CircuitPreset c = CircuitPreset.fromStoredName(prefs().getString(KEY_CIRCUIT, CircuitPreset.CLASSIC.name()));
		return c != null ? c : CircuitPreset.CLASSIC;
	}

	public static void setCircuit(CircuitPreset circuit) {
		Preferences p = prefs();
		p.putString(KEY_CIRCUIT, circuit.name());
		p.flush();
	}

	/** Stored scenery choice, or null when the player picked Auto (scenery follows the circuit). */
	public static net.mypapit.rempit.scenery.Scenery getSceneryChoice() {
		return net.mypapit.rempit.scenery.Scenery.fromStoredName(prefs().getString(KEY_SCENERY, SCENERY_AUTO));
	}

	/** Pass null for Auto. */
	public static void setSceneryChoice(net.mypapit.rempit.scenery.Scenery scenery) {
		Preferences p = prefs();
		p.putString(KEY_SCENERY, scenery == null ? SCENERY_AUTO : scenery.name());
		p.flush();
	}

	/** Scenery to draw for the current circuit and choice. */
	public static net.mypapit.rempit.scenery.Scenery getActiveScenery() {
		return net.mypapit.rempit.scenery.Scenery.resolve(prefs().getString(KEY_SCENERY, SCENERY_AUTO), getCircuit());
	}
}
