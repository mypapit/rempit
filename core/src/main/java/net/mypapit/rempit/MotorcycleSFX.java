/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Vector3;

import games.rednblack.miniaudio.MASound;
import net.mypapit.rempit.audio.RempitAudioEngine;

public class MotorcycleSFX {
	public interface BackfireReporter {
		public void reportBackfire(float size);
	}

	/** Must match HIGH_RATIO and OVERRUN_RATIO in tools/audio/synth_engines.py. */
	static final float HIGH_RATIO = 2f;
	static final float OVERRUN_RATIO = 1.5f;
	/**
	 * Distance at which the engine plays at full level. The chase camera sits about 13 units back,
	 * so the 3 units used for small sounds would cut the engine to a quarter of its volume.
	 */
	private static final float ENGINE_MIN_DISTANCE = 7f;
	private static final float SHIFT_CUT_SECONDS = 0.07f;

	private static float gearBoxBase;
	private static float[] gearBoxRangesCombined;

	public static void initResource() {
		gearBoxBase = 3 / 4f;
		float[] gearBoxRanges = new float[] { 1, 1.4f, 1.8f, 2.2f, 2.6f, 3 };
		float gearBoxRangesT = 0;
		for (int i = 0; i < gearBoxRanges.length; ++i) gearBoxRangesT += gearBoxRanges[i];
		for (int i = 0; i < gearBoxRanges.length; ++i) gearBoxRanges[i] /= gearBoxRangesT;
		gearBoxRangesCombined = new float[gearBoxRanges.length];
		for (int i = 0; i < gearBoxRanges.length; ++i) gearBoxRangesCombined[i] = gearBoxRanges[i];
		for (int i = 1; i < gearBoxRanges.length; ++i) gearBoxRangesCombined[i] *= (1 - gearBoxBase);
		gearBoxRangesT = 0;
		for (int i = 0; i < gearBoxRanges.length; ++i) gearBoxRangesT += gearBoxRangesCombined[i];
		for (int i = 0; i < gearBoxRanges.length; ++i) gearBoxRangesCombined[i] /= gearBoxRangesT;
		gearBoxRangesCombined[gearBoxRangesCombined.length - 1] += 0.000001f;
	}

	public static void disposeResource() {
	}

	private final Motorcycle motorcycle;
	private final BackfireReporter backfireReporter;
	private final Vector3 tmpChassisPos = new Vector3();
	private final Vector3 tmpExhaustPos = new Vector3();
	private final Vector3 tmpWheelPos = new Vector3();
	private final Vector3 tmpRiderPos = new Vector3();

	private RempitAudioEngine audioEngine;
	private MASound soundIdle;
	private MASound soundExhaust;
	/** On-throttle loop for high revs, recorded at HIGH_RATIO times the reference rpm. */
	private MASound soundHigh;
	/** Closed-throttle loop with pops, recorded at OVERRUN_RATIO times the reference rpm. */
	private MASound soundOverrun;
	private MASound soundCrankShaft;
	private MASound soundBackfire;
	private MASound soundKneeDragging;
	private MASound soundKneeDragging2;
	private MASound soundCrash;
	private MASound soundDryClutch;
	private MASound soundBrakeDisc;
	private MASound soundScreech;
	private MASound soundStuntCue;
	private final Announcer announcer = new Announcer();
	private long lastCrashTauntMs = -1;
	private boolean twoStrokeProfile = false;
	private boolean twinProfile = false;
	/** Smoothed throttle load: 1 = on the gas, 0 = overrun. */
	private float engineLoad = 0f;
	/** Time left in the ignition cut of an upshift. */
	private float shiftCutTime = 0f;
	/** Turbo spool whine loop and blow-off one-shot (tools/audio/synth_turbo.py). */
	private MASound soundTurboWhine;
	private MASound soundTurboBlowOff;
	/** 0 = no turbo (Kapcai), otherwise overall turbo loudness for this bike. */
	private float turboGain = 0f;
	/** Current boost 0..1: builds with throttle and revs, falls when the throttle closes. */
	private float turboBoost = 0f;
	private boolean turboLastThrottle = false;

	public MotorcycleSFX(Motorcycle motorcycle, BackfireReporter backfireReporter) {
		this.motorcycle = motorcycle;
		this.backfireReporter = backfireReporter;
	}

	public boolean isTwoStrokeProfile() {
		return twoStrokeProfile;
	}

	public boolean isTwinProfile() {
		return twinProfile;
	}

	public void initAudio(RempitAudioEngine audioEngine) {
		if (audioEngine == null || !audioEngine.isInitialized()) return;
		this.audioEngine = audioEngine;
		twoStrokeProfile = motorcycle.getBikeClass() == ConfigHelper.BikeClass.KAPCAI_125;
		twinProfile = motorcycle.getBikeClass() == ConfigHelper.BikeClass.SPORT_250;

		String bike = "data/" + engineSoundPrefix(motorcycle.getBikeClass());
		soundIdle = createLoop(audioEngine, bike + "IdleSound.wav", ENGINE_MIN_DISTANCE, 85f, 1.0f);
		soundDryClutch = createLoop(audioEngine, "data/dryClutchSound.wav", 3f, 85f, 1.0f);
		soundExhaust = createLoop(audioEngine, bike + "ExhaustSound.wav", ENGINE_MIN_DISTANCE, 95f, 1.0f);
		soundHigh = createLoop(audioEngine, bike + "HighSound.wav", ENGINE_MIN_DISTANCE, 95f, 1.0f);
		soundOverrun = createLoop(audioEngine, bike + "OverrunSound.wav", ENGINE_MIN_DISTANCE, 95f, 1.0f);
		soundCrankShaft = createLoop(audioEngine, bike + "CrankSound.wav", ENGINE_MIN_DISTANCE, 85f, 1.0f);
		soundBrakeDisc = createLoop(audioEngine, "data/brakeDiscSound.wav", 3f, 85f, 1.0f);

		soundBackfire = audioEngine.createWorldSound(bike + "BackfireSound.wav", false, 6f, 110f, 1.0f);
		soundKneeDragging = audioEngine.createWorldSound("data/kneeDraggingSound.wav", false, 3f, 75f, 1.0f);
		soundKneeDragging2 = audioEngine.createWorldSound("data/kneeDraggingSound2.wav", true, 3f, 75f, 1.0f);
		soundCrash = audioEngine.createWorldSound("data/crashSound.wav", false, 5f, 120f, 0.9f);
		soundScreech = audioEngine.createWorldSound("data/tyreScreechSound.wav", false, 4f, 100f, 1.0f);
		soundStuntCue = audioEngine.createWorldSound("data/stuntCueSound.wav", false, 4f, 95f, 1.0f);

		announcer.init(audioEngine);

		turboGain = turboGainFor(motorcycle.getBikeClass());
		if (turboGain > 0f) {
			soundTurboWhine = createLoop(audioEngine, "data/turboWhineSound.wav", 5f, 80f, 1.0f);
			soundTurboBlowOff = audioEngine.createWorldSound("data/turboBlowOffSound.wav", false, 5f, 90f, 1.0f);
		}

		updateSourcePositions();
		playLoopSilent(soundIdle);
		playLoopSilent(soundDryClutch);
		playLoopSilent(soundExhaust);
		playLoopSilent(soundHigh);
		playLoopSilent(soundOverrun);
		playLoopSilent(soundCrankShaft);
		playLoopSilent(soundBrakeDisc);
		playLoopSilent(soundTurboWhine);
	}

	/** Asset name prefix of the bike's engine loops, made by tools/audio/synth_engines.py. */
	public static String engineSoundPrefix(ConfigHelper.BikeClass bike) {
		switch (bike) {
		case KAPCAI_125:
			return "kapcai";
		case SPORT_250:
			return "sport250";
		case SUPERBIKE_1000:
		default:
			return "superbike";
		}
	}

	/** Share of the high-rev loop, 0..1, for an engine pitch before the bike's pitch scale. */
	public static float highBlend(float pitch) {
		float x = Math.max(0f, Math.min(1f, (pitch - 1.1f) / 0.8f));
		return x * x * (3f - 2f * x);
	}

	/** Throttle load after one frame: opens in about 50 ms, closes in about 120 ms. */
	public static float nextEngineLoad(float load, boolean throttle, float delta) {
		float step = (throttle ? 20f : 8f) * delta;
		return throttle ? Math.min(1f, load + step) : Math.max(0f, load - step);
	}

	/**
	 * Mixes the low, high and overrun loops with equal-power crossfades, so the engine keeps
	 * its loudness through the revs and drops back to a burble when the throttle closes.
	 */
	private void playEngine(float pitch, float pitchScale) {
		float high = highBlend(pitch / pitchScale) * (float) (Math.PI / 2);
		float on = (float) Math.sqrt(engineLoad) * (shiftCutTime > 0f ? 0.25f : 1f);
		float off = (float) Math.sqrt(1f - engineLoad);
		setLoop(soundExhaust, on * (float) Math.cos(high), pitch);
		setLoop(soundHigh, on * (float) Math.sin(high), pitch / HIGH_RATIO);
		setLoop(soundOverrun, off * 0.8f, pitch / OVERRUN_RATIO);
		setLoop(soundCrankShaft, 0.25f + 0.35f * engineLoad, pitch);
		lastExhaustPitch = pitch;
	}

	private void muteEngine() {
		if (soundExhaust != null) soundExhaust.setVolume(0f);
		if (soundHigh != null) soundHigh.setVolume(0f);
		if (soundOverrun != null) soundOverrun.setVolume(0f);
		if (soundCrankShaft != null) soundCrankShaft.setVolume(0f);
	}

	private static void setLoop(MASound s, float volume, float pitch) {
		if (s == null) return;
		s.setVolume(volume);
		s.setPitch(pitch);
	}

	/** Turbo loudness per bike. The two-stroke Kapcai has none. */
	public static float turboGainFor(ConfigHelper.BikeClass bike) {
		switch (bike) {
		case SUPERBIKE_1000:
			return 1.0f;
		case SPORT_250:
			return 0.7f;
		case KAPCAI_125:
		default:
			return 0f;
		}
	}

	/** Boost after one frame: spools up with throttle and revs (about 0.8 s lag), bleeds off fast when closed. */
	public static float nextTurboBoost(float boost, boolean throttle, float engineOutput, float delta) {
		float target = throttle ? Math.max(0f, Math.min(1f, 0.25f + engineOutput * 0.9f)) : 0f;
		float rate = target > boost ? 1.25f : 3.5f;
		float step = rate * delta;
		if (Math.abs(target - boost) <= step) return target;
		return boost + Math.signum(target - boost) * step;
	}

	/** True when a throttle lift should fire the blow-off valve. */
	public static boolean shouldBlowOff(boolean wasThrottle, boolean throttle, float boost) {
		return wasThrottle && !throttle && boost >= 0.4f;
	}

	private void updateTurbo(float delta, float engineOutput, int engineGearOrder) {
		if (soundTurboWhine == null) return;
		boolean throttle = !motorcycle.state.isStandBy && motorcycle.getEngineAndBrakeMeter() > 0;
		float boostBefore = turboBoost;
		turboBoost = nextTurboBoost(turboBoost, throttle, engineOutput, delta);
		boolean upshift = engineGearOrder > lastEngineGearOrder && boostBefore >= 0.55f;
		if (shouldBlowOff(turboLastThrottle, throttle, boostBefore)) {
			playOneShot(soundTurboBlowOff, Math.min(1f, turboGain * (0.45f + boostBefore * 0.55f)));
			turboBoost *= 0.3f;
		} else if (upshift) {
			playOneShot(soundTurboBlowOff, Math.min(1f, turboGain * 0.35f));
			turboBoost *= 0.7f;
		}
		turboLastThrottle = throttle;
		float b = turboBoost;
		soundTurboWhine.setVolume(turboGain * 0.55f * b * b);
		soundTurboWhine.setPitch(Math.min(2.4f, 0.55f + b * 1.25f));
	}

	public float getTurboBoost() {
		return turboBoost;
	}

	private static MASound createLoop(RempitAudioEngine engine, String path, float minDist, float maxDist, float rolloff) {
		MASound s = engine.createWorldSound(path, true, minDist, maxDist, rolloff);
		if (s != null) {
			s.setVolume(0f);
		}
		return s;
	}

	private static void playLoopSilent(MASound s) {
		if (s != null) {
			s.setVolume(0f);
			s.play();
		}
	}

	private void updateSourcePositions() {
		motorcycle.state.pos.getTranslation(tmpChassisPos);
		if (soundIdle != null) soundIdle.setPosition(tmpChassisPos.x, tmpChassisPos.y + 0.6f, tmpChassisPos.z);
		if (soundDryClutch != null) soundDryClutch.setPosition(tmpChassisPos.x, tmpChassisPos.y + 0.5f, tmpChassisPos.z);
		if (soundCrankShaft != null) soundCrankShaft.setPosition(tmpChassisPos.x, tmpChassisPos.y + 0.5f, tmpChassisPos.z);
		if (soundCrash != null) soundCrash.setPosition(tmpChassisPos.x, tmpChassisPos.y + 0.8f, tmpChassisPos.z);
		if (soundTurboWhine != null) soundTurboWhine.setPosition(tmpChassisPos.x, tmpChassisPos.y + 0.6f, tmpChassisPos.z);
		if (soundTurboBlowOff != null) soundTurboBlowOff.setPosition(tmpChassisPos.x, tmpChassisPos.y + 0.6f, tmpChassisPos.z);
		if (soundStuntCue != null) soundStuntCue.setPosition(tmpChassisPos.x, tmpChassisPos.y + 1.0f, tmpChassisPos.z);

		tmpExhaustPos.set(motorcycle.backfirePos).mul(motorcycle.state.lean).mul(motorcycle.state.pos);
		if (soundExhaust != null) soundExhaust.setPosition(tmpExhaustPos.x, tmpExhaustPos.y, tmpExhaustPos.z);
		if (soundHigh != null) soundHigh.setPosition(tmpExhaustPos.x, tmpExhaustPos.y, tmpExhaustPos.z);
		if (soundOverrun != null) soundOverrun.setPosition(tmpExhaustPos.x, tmpExhaustPos.y, tmpExhaustPos.z);
		if (soundBackfire != null) soundBackfire.setPosition(tmpExhaustPos.x, tmpExhaustPos.y, tmpExhaustPos.z);

		tmpWheelPos.set(0f, 0.35f, 1.8f).mul(motorcycle.state.pos);
		if (soundBrakeDisc != null) soundBrakeDisc.setPosition(tmpWheelPos.x, tmpWheelPos.y, tmpWheelPos.z);
		if (soundScreech != null) soundScreech.setPosition(tmpWheelPos.x, tmpWheelPos.y, tmpWheelPos.z);

		if (motorcycle.rider != null) {
			motorcycle.rider.getTrackeePos(tmpRiderPos);
			if (soundKneeDragging != null) soundKneeDragging.setPosition(tmpRiderPos.x, tmpRiderPos.y, tmpRiderPos.z);
			if (soundKneeDragging2 != null) soundKneeDragging2.setPosition(tmpRiderPos.x, tmpRiderPos.y, tmpRiderPos.z);
		}
	}

	private static int getEngineGearOrder(float e) {
		int range = 0;
		float rangeStart = 0;
		float rangeEnd = 0;
		for (int i = 0; i < gearBoxRangesCombined.length; ++i) {
			rangeEnd += gearBoxRangesCombined[i];
			if (rangeStart <= e && e <= rangeEnd) {
				range = i;
			}
			rangeStart += gearBoxRangesCombined[i];
		}
		return range;
	}

	private static float getEngineOutputGearboxed(float e) {
		int range = 0;
		float rangeStart = 0;
		float rangeEnd = 0;
		float rangedE = 0;
		for (int i = 0; i < gearBoxRangesCombined.length; ++i) {
			rangeEnd += gearBoxRangesCombined[i];
			if (rangeStart <= e && e <= rangeEnd) {
				range = i;
				rangedE = (e - rangeStart) / gearBoxRangesCombined[i];
			}
			rangeStart += gearBoxRangesCombined[i];
		}

		if (range == 0) {
			return rangedE;
		} else {
			return rangedE * (1 - gearBoxBase) + gearBoxBase;
		}
	}

	/** 1-based gear (1..6) for an engine output fraction 0..1, as heard in the engine sound. */
	public static int gearFor(float engineOutputPercentage) {
		if (gearBoxRangesCombined == null) return 1;
		return getEngineGearOrder(Math.max(0f, Math.min(1f, engineOutputPercentage))) + 1;
	}

	/** 0..1 position of the revs inside the current gear, matching the engine pitch. */
	public static float revFractionFor(float engineOutputPercentage) {
		if (gearBoxRangesCombined == null) return 0f;
		return Math.max(0f, Math.min(1f, getEngineOutputGearboxed(Math.max(0f, Math.min(1f, engineOutputPercentage)))));
	}

	public static int getGearCount() {
		return gearBoxRangesCombined == null ? 6 : gearBoxRangesCombined.length;
	}

	public void gamePause() {
		announcer.stop();
		muteMainSFX();
	}

	public void gameResume() {
		if (soundIdle != null && !soundIdle.isPlaying()) soundIdle.play();
		if (soundExhaust != null && !soundExhaust.isPlaying()) soundExhaust.play();
		if (soundHigh != null && !soundHigh.isPlaying()) soundHigh.play();
		if (soundOverrun != null && !soundOverrun.isPlaying()) soundOverrun.play();
		if (soundCrankShaft != null && !soundCrankShaft.isPlaying()) soundCrankShaft.play();
		if (soundDryClutch != null && !soundDryClutch.isPlaying()) soundDryClutch.play();
		if (soundBrakeDisc != null && !soundBrakeDisc.isPlaying()) soundBrakeDisc.play();
		if (soundTurboWhine != null && !soundTurboWhine.isPlaying()) soundTurboWhine.play();
	}

	private void muteMainSFX() {
		if (soundIdle != null) soundIdle.setVolume(0f);
		muteEngine();
		engineLoad = 0f;
		shiftCutTime = 0f;
		if (soundDryClutch != null) soundDryClutch.setVolume(0f);
		if (soundBrakeDisc != null) soundBrakeDisc.setVolume(0f);
		if (soundTurboWhine != null) soundTurboWhine.setVolume(0f);
		turboBoost = 0f;
		turboLastThrottle = false;
		if (soundKneeDragging != null) soundKneeDragging.stop();
		if (soundKneeDragging2 != null) soundKneeDragging2.stop();
	}

	private float lastEngineOutputNoise = 0;
	private float lastEngineOutput = 0;
	private float lastEngineMeter = 0;
	private int lastEngineGearOrder = 0;
	private float engineAcceBackfireTime = -1;
	private float engineNoOutputTime = 0;
	private float backFireTime = 0;
	private float backFireSize = 0;
	private boolean lastKneeDragging = false;
	private float timeSinceStandBy = 0;
	private float halfClutchPitch = 0;
	private float lastExhaustPitch = 0;
	private boolean lastMotorcycleStandBy = false;

	public float getLastExhaustPitch() {
		return lastExhaustPitch;
	}

	public MASound getExhaustSound() { return soundExhaust; }
	public MASound getBrakeSound() { return soundBrakeDisc; }
	public MASound getScreechSound() { return soundScreech; }
	public MASound getCrashSound() { return soundCrash; }
	public MASound getStuntCueSound() { return soundStuntCue; }

	public void update(float delta) {
		updateSourcePositions();

		if (motorcycle.state.isCrashed) {
			muteMainSFX();
			timeSinceStandBy = 0;
			return;
		}
		if (soundIdle == null) return;

		float engineOutput = motorcycle.getEngineOutputPercentage();
		float engineOutputRaw = motorcycle.getRawEngineAndBrakeMeter();
		int engineGearOrder = getEngineGearOrder(engineOutput);

		if (motorcycle.state.isStandBy) {
			timeSinceStandBy = 0;
			engineNoOutputTime = 0;
		} else {
			timeSinceStandBy += delta;
			if (engineOutput == 0)
				engineNoOutputTime = 0;
			else
				engineNoOutputTime += delta;
		}

		final float halfClutchPitchMax = 1;
		final float halfClutchPitchIncreaseFactor = twoStrokeProfile ? 13f : 10f;
		final float halfClutchPitchDecreaseFactor = 2;
		if (engineNoOutputTime <= 0.5f && engineOutputRaw > 0)
			halfClutchPitch += halfClutchPitchIncreaseFactor * delta;
		else
			halfClutchPitch -= halfClutchPitchDecreaseFactor * delta;
		if (halfClutchPitch > 1) halfClutchPitch = 1;
		if (halfClutchPitch < 0) halfClutchPitch = 0;

		boolean throttle = engineOutputRaw > 0;
		engineLoad = nextEngineLoad(engineLoad, throttle, delta);
		if (shiftCutTime > 0f) shiftCutTime -= delta;
		if (engineGearOrder > lastEngineGearOrder && throttle && !motorcycle.state.isStandBy) {
			shiftCutTime = SHIFT_CUT_SECONDS;
			playOneShot(soundBackfire, twoStrokeProfile ? 0.25f : 0.5f);
		}

		float idleClutchVol = twoStrokeProfile ? 0.20f : 1.0f;
		float pitchScale = motorcycle.getBikeClass().enginePitchScale;
		if (motorcycle.state.isStandBy) {
			if (!lastMotorcycleStandBy) {
				if (lastExhaustPitch > 1)
					halfClutchPitch = Math.max(0f, (lastExhaustPitch / Math.max(0.5f, pitchScale) - 1f) / halfClutchPitchMax);
				else
					halfClutchPitch = 0;
			}
			if (halfClutchPitch > 0) {
				float p = Math.min(2.4f, (1 + halfClutchPitch * halfClutchPitchMax) * pitchScale);
				soundIdle.setVolume(0f);
				playEngine(p, pitchScale);
				soundDryClutch.setVolume(0f);
				soundBrakeDisc.setVolume(0f);
			} else {
				soundIdle.setVolume(1f);
				muteEngine();
				lastExhaustPitch = 0.5f;
				soundDryClutch.setVolume(idleClutchVol);
				soundDryClutch.setPitch(twoStrokeProfile ? 1.25f : 1f);
				soundBrakeDisc.setVolume(0f);
			}
		} else {
			boolean idling = engineOutput == 0 && timeSinceStandBy >= 1;
			if (idling) {
				soundIdle.setVolume(1f);
				soundDryClutch.setVolume(idleClutchVol);
				soundDryClutch.setPitch(1.5f);
			} else {
				soundIdle.setVolume(0f);
				soundDryClutch.setVolume(0f);
				soundDryClutch.setPitch(1f);
			}

			if (engineOutput == 0)
				engineNoOutputTime = 0;
			else
				engineNoOutputTime += delta;

			float engineOutputGeared = getEngineOutputGearboxed(engineOutput);
			final float engineOutputNoiseRange = twoStrokeProfile ? 0.36f : 0.30f;
			float engineOutputNoise = (float) Math.random() * engineOutputNoiseRange - engineOutputNoiseRange * 0.5f;
			lastEngineOutputNoise = engineOutputNoise * 0.1f + lastEngineOutputNoise * 0.9f;
			engineOutputGeared += lastEngineOutputNoise;
			float leanFactor = (90 - Math.abs(motorcycle.state.leanAngle) * 0.333f) / 90;
			float engineSoundPitch = Math.max(
					(0.5f + (engineOutputGeared * 1.5f * leanFactor)) * pitchScale,
					(1 + halfClutchPitch * halfClutchPitchMax) * pitchScale);
			if (engineSoundPitch < 0.5f) engineSoundPitch = 0.5f;
			if (engineSoundPitch > 2.4f) engineSoundPitch = 2.4f;
			if (idling) {
				muteEngine();
				lastExhaustPitch = engineSoundPitch;
			} else {
				playEngine(engineSoundPitch, pitchScale);
			}

			if (lastEngineOutput > engineOutput && Math.abs(motorcycle.state.leanAngle) <= 30)
				soundBrakeDisc.setVolume(Math.min(1f, Math.max(0f, engineOutput)));
			else
				soundBrakeDisc.setVolume(0f);
			lastEngineOutput = engineOutput;
		}

		updateTurbo(delta, engineOutput, engineGearOrder);

		if (engineGearOrder < lastEngineGearOrder) {
			backFireTime = 0.5f;
			backFireSize = 0.25f;
			playOneShot(soundBackfire, 1f);
			backfireReporter.reportBackfire(0.5f);
			ConfigHelper.vibrate(50);
		}
		lastEngineGearOrder = engineGearOrder;

		float engineMeter = motorcycle.getEngineAndBrakeMeter();
		if (engineMeter > 0 && lastEngineMeter <= 0) engineAcceBackfireTime = 0;
		if (engineMeter <= 0 && engineAcceBackfireTime >= 0) {
			if (engineAcceBackfireTime > 1) {
				backFireTime = 1;
				backFireSize = 0.5f;
				playOneShot(soundBackfire, 1f);
				backfireReporter.reportBackfire(1);
				ConfigHelper.vibrate(100);
			}
			engineAcceBackfireTime = -1;
		}
		if (engineAcceBackfireTime >= 0) engineAcceBackfireTime += delta;
		lastEngineMeter = engineMeter;

		if (backFireTime > 0) {
			if (Math.random() < 0.025f) {
				playOneShot(soundBackfire, Math.min(1f, backFireSize * 2));
				backfireReporter.reportBackfire(backFireSize);
				ConfigHelper.vibrate(50);
			}
			backFireTime -= delta;
			if (backFireTime < 0) backFireTime = 0;
		}

		boolean kneeDragging = motorcycle.rider.isKneeDragging();
		if (kneeDragging) {
			if (!lastKneeDragging) {
				playOneShot(soundKneeDragging, 0.75f);
				playOneShot(soundKneeDragging2, 0.75f);
			}
		} else {
			if (soundKneeDragging != null) soundKneeDragging.stop();
			if (soundKneeDragging2 != null) soundKneeDragging2.stop();
		}

		lastKneeDragging = kneeDragging;
		lastMotorcycleStandBy = motorcycle.state.isStandBy;
	}

	private static void playOneShot(MASound s, float volume) {
		if (s == null) return;
		s.stop();
		s.setVolume(volume);
		s.play();
	}

	public void playCrashSound() {
		updateSourcePositions();
		playOneShot(soundCrash, 1.0f);
		ConfigHelper.vibrate(100);
		long now = System.currentTimeMillis();
		if (Announcer.crashTauntReady(now, lastCrashTauntMs)) {
			lastCrashTauntMs = now;
			announcer.play(Announcer.Line.CRASH);
		}
	}

	/** Wikang tyre screech: one-shot per stunt event (restarts if already playing). */
	public void playScreechSound() {
		updateSourcePositions();
		playOneShot(soundScreech, 0.9f);
	}

	/** Stunt activation cue for Wheelie and Superman entries. */
	/** Announcer shout for a stunt or combo (random variation, respects the Settings toggle). */
	public void playAnnouncer(Announcer.Line line) {
		announcer.play(line);
	}

	public void playStuntCueSound() {
		updateSourcePositions();
		playOneShot(soundStuntCue, 0.85f);
	}

	public void clear() {
		lastEngineOutput = 0;
		lastEngineMeter = 0;
		lastEngineGearOrder = 0;
		engineAcceBackfireTime = -1;
		engineNoOutputTime = 0;
		backFireTime = 0;
		backFireSize = 0;
		lastKneeDragging = false;
		timeSinceStandBy = 0;
		halfClutchPitch = 0;
		lastExhaustPitch = 0;
		lastMotorcycleStandBy = false;
		turboBoost = 0f;
		turboLastThrottle = false;
		engineLoad = 0f;
		shiftCutTime = 0f;

		if (soundTurboWhine != null) soundTurboWhine.setVolume(0f);
		if (soundTurboBlowOff != null) soundTurboBlowOff.stop();
		if (soundKneeDragging != null) soundKneeDragging.stop();
		if (soundKneeDragging2 != null) soundKneeDragging2.stop();
		if (soundBackfire != null) soundBackfire.stop();
		if (soundCrash != null) soundCrash.stop();
		if (soundScreech != null) soundScreech.stop();
		if (soundStuntCue != null) soundStuntCue.stop();
		announcer.stop();
	}

	public void dispose() {
		clear();
		if (audioEngine == null) return;
		audioEngine.disposeSound(soundIdle); soundIdle = null;
		audioEngine.disposeSound(soundExhaust); soundExhaust = null;
		audioEngine.disposeSound(soundHigh); soundHigh = null;
		audioEngine.disposeSound(soundOverrun); soundOverrun = null;
		audioEngine.disposeSound(soundCrankShaft); soundCrankShaft = null;
		audioEngine.disposeSound(soundDryClutch); soundDryClutch = null;
		audioEngine.disposeSound(soundBrakeDisc); soundBrakeDisc = null;
		audioEngine.disposeSound(soundBackfire); soundBackfire = null;
		audioEngine.disposeSound(soundKneeDragging); soundKneeDragging = null;
		audioEngine.disposeSound(soundKneeDragging2); soundKneeDragging2 = null;
		audioEngine.disposeSound(soundCrash); soundCrash = null;
		audioEngine.disposeSound(soundScreech); soundScreech = null;
		audioEngine.disposeSound(soundStuntCue); soundStuntCue = null;
		announcer.dispose();
		audioEngine.disposeSound(soundTurboWhine); soundTurboWhine = null;
		audioEngine.disposeSound(soundTurboBlowOff); soundTurboBlowOff = null;
		audioEngine = null;
	}
}
