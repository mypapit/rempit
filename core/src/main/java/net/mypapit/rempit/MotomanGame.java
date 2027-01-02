/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.physics.bullet.Bullet;
import net.mypapit.rempit.audio.PlatformAudioHook;
import net.mypapit.rempit.audio.RempitAudioEngine;
import net.mypapit.rempit.net.RaceLink;
import net.mypapit.rempit.net.RaceLobby;
import net.mypapit.rempit.net.RaceSession;
import net.mypapit.rempit.net.RaceSetup;
import net.mypapit.rempit.track.CircuitPreset;
import net.mypapit.rempit.track.TrackGenerator;

public class MotomanGame extends Game {
	private static boolean bulletInitialized = false;

	private final RempitAudioEngine audioEngine;
	private RaceLobby lobby;
	/** The two-player race on the loading or race screen, or null. */
	private RaceSession netRace;
	private final boolean startInBaselineMode;
	private final boolean startInBulletVerifyMode;
	private int lastRaceSeed = ConfigHelper.DEFAULT_TRACK_SEED;
	private ConfigHelper.BikeClass lastRaceBike = ConfigHelper.BikeClass.SUPERBIKE_1000;
	private CircuitPreset lastRaceCircuit = CircuitPreset.CLASSIC;
	private net.mypapit.rempit.scenery.Scenery lastRaceScenery = net.mypapit.rempit.scenery.Scenery.STREET;
	private ConfigHelper.GameMode lastRaceMode = ConfigHelper.GameMode.STUNTS;
	private ConfigHelper.OutlawLevel lastOutlawLevel = ConfigHelper.OutlawLevel.NORMAL;

	public MotomanGame() {
		this(null, false, false, false, false, false, null, null);
	}

	public MotomanGame(boolean startInBaselineMode) {
		this(null, startInBaselineMode, false, false, false, false, null, null);
	}

	public MotomanGame(boolean startInBaselineMode, boolean startInBulletVerifyMode) {
		this(null, startInBaselineMode, startInBulletVerifyMode, false, false, false, null, null);
	}

	private final boolean startInStuntVerifyMode;
	private final boolean startInVisualVerifyMode;
	private final boolean startInAudioVerifyMode;
	private final String rideTimeOverride;
	private final String vfxPresetOverride;
	private final String bikeClassOverride;

	public MotomanGame(boolean startInBaselineMode, boolean startInBulletVerifyMode, boolean startInStuntVerifyMode) {
		this(null, startInBaselineMode, startInBulletVerifyMode, startInStuntVerifyMode, false, false, null, null, null);
	}

	public MotomanGame(PlatformAudioHook audioHook, boolean startInBaselineMode, boolean startInBulletVerifyMode,
			boolean startInStuntVerifyMode, boolean startInVisualVerifyMode, boolean startInAudioVerifyMode,
			String rideTimeOverride, String vfxPresetOverride) {
		this(audioHook, startInBaselineMode, startInBulletVerifyMode, startInStuntVerifyMode,
				startInVisualVerifyMode, startInAudioVerifyMode, rideTimeOverride, vfxPresetOverride, null);
	}

	public MotomanGame(PlatformAudioHook audioHook, boolean startInBaselineMode, boolean startInBulletVerifyMode,
			boolean startInStuntVerifyMode, boolean startInVisualVerifyMode, boolean startInAudioVerifyMode,
			String rideTimeOverride, String vfxPresetOverride, String bikeClassOverride) {
		this.audioEngine = new RempitAudioEngine(audioHook);
		this.startInBaselineMode = startInBaselineMode;
		this.startInBulletVerifyMode = startInBulletVerifyMode;
		this.startInStuntVerifyMode = startInStuntVerifyMode;
		this.startInVisualVerifyMode = startInVisualVerifyMode;
		this.startInAudioVerifyMode = startInAudioVerifyMode;
		this.rideTimeOverride = rideTimeOverride;
		this.vfxPresetOverride = vfxPresetOverride;
		this.bikeClassOverride = bikeClassOverride;
	}

	/** Call before the game starts. Without a link, Multiplayer says that it is not available. */
	public void setRaceLink(RaceLink link, String appVersion) {
		lobby = new RaceLobby(link, appVersion, RaceLink::now);
	}

	/** Kept here, not on the title screen, so the connection outlives a screen change. Null without a link. */
	public RaceLobby getLobby() {
		return lobby;
	}

	/** Opens the loading screen for a race that the lobby has just started or joined. */
	private void startNetRace(RaceSession session) {
		netRace = session;
		RaceSetup setup = session.setup();
		lastRaceBike = session.bike();
		lastRaceSeed = setup.seed;
		lastRaceCircuit = setup.circuit;
		lastRaceScenery = setup.scenery;
		lastRaceMode = ConfigHelper.GameMode.OUTLAW;
		ConfigHelper.setRaceRideTime(setup.time);
		Screen prev = getScreen();
		setScreen(null);
		if (prev != null) prev.dispose();
		setScreen(new MotomanLoadingScreen(this, session));
	}

	/** Leaves a two-player race. Still connected riders return to the lobby, others see what went wrong. */
	public void returnToLobby() {
		lobby.endRace();
		returnToTitle();
		((RempitTitleScreen) getScreen()).openMultiplayer();
	}

	/** Quits a two-player race and drops the connection. */
	public void leaveNetRace() {
		lobby.leave();
		returnToTitle();
	}

	public RempitAudioEngine getAudioEngine() {
		return audioEngine;
	}

	private void initStaticResource() {
		if (!bulletInitialized) {
			Bullet.init();
			bulletInitialized = true;
		}
		MeshOptimized.initResource();
		Rider.initResource();
		Motorcycle.initResource();
		MainMotorcycle.initResource();
		MotorcycleFX.initResource();
		MotorcycleSFX.initResource();
		Track.initResource();
		TrackProps.initResource();
		BackgroundObjs.initResource();
		Tile.initResource();
		SkyBox.initResource();
		SceneryManager.initResource();
		MotorcycleControlButtonUIFactory.initResource();
		FloatingStick.initResource();
		MotomanGameScreen.initResource();
		MotomanLoadingScreen.initResource();
		MeshOptimized.globalStaticMesh.optimize();
	}

	private void disposeStaticResource() {
		MotomanLoadingScreen.disposeResource();
		MotomanGameScreen.disposeResource();
		MotorcycleControlButtonUIFactory.disposeResource();
		FloatingStick.disposeResource();
		SceneryManager.disposeResource();
		SkyBox.disposeResource();
		Tile.disposeResource();
		BackgroundObjs.disposeResource();
		TrackProps.disposeResource();
		Track.disposeResource();
		MotorcycleSFX.disposeResource();
		MotorcycleFX.disposeResource();
		MainMotorcycle.disposeResource();
		Motorcycle.disposeResource();
		Rider.disposeResource();
		ObjLoaderEx.disposeSharedResources();
		StaticModelTextureFilterConfigManager.disposeAll();
		MeshOptimized.disposeResource();
	}

	@Override
	public void create() {
		applyLaunchOverrides();
		audioEngine.init();
		initStaticResource();
		if (startInVisualVerifyMode) {
			setScreen(new RempitTitleScreen(this, true));
		} else if (startInAudioVerifyMode) {
			startNewRace(false, false, false, false, true);
		} else if (startInStuntVerifyMode) {
			startNewRace(false, false, true, false, false);
		} else if (startInBulletVerifyMode) {
			startNewRace(false, true, false, false, false);
		} else if (startInBaselineMode) {
			startNewRace(true, false, false, false, false);
		} else {
			setScreen(new RempitTitleScreen(this));
		}
	}

	private void applyLaunchOverrides() {
		if ("night".equalsIgnoreCase(rideTimeOverride)) {
			ConfigHelper.setRideTime(ConfigHelper.RideTime.NIGHT);
		} else if ("day".equalsIgnoreCase(rideTimeOverride)) {
			ConfigHelper.setRideTime(ConfigHelper.RideTime.DAY);
		}
		if ("off".equalsIgnoreCase(vfxPresetOverride)) {
			ConfigHelper.setTurnOnBloomEffect(false);
			ConfigHelper.setTurnOnMotionBlurEffect(false);
			ConfigHelper.setTurnOnAntiAliasing(false);
		} else if ("bloom".equalsIgnoreCase(vfxPresetOverride)) {
			ConfigHelper.setTurnOnBloomEffect(true);
			ConfigHelper.setTurnOnMotionBlurEffect(false);
			ConfigHelper.setTurnOnAntiAliasing(true);
		} else if ("blur".equalsIgnoreCase(vfxPresetOverride)) {
			ConfigHelper.setTurnOnBloomEffect(false);
			ConfigHelper.setTurnOnMotionBlurEffect(true);
			ConfigHelper.setTurnOnAntiAliasing(true);
		} else if ("full".equalsIgnoreCase(vfxPresetOverride)) {
			ConfigHelper.setTurnOnBloomEffect(true);
			ConfigHelper.setTurnOnMotionBlurEffect(true);
			ConfigHelper.setTurnOnAntiAliasing(true);
		}
	}

	public void startNewRace(boolean baselineRun) {
		startNewRace(baselineRun, false, false, false);
	}

	public void startNewRace(boolean baselineRun, boolean bulletVerifyRun) {
		startNewRace(baselineRun, bulletVerifyRun, false, false);
	}

	public void startNewRace(boolean baselineRun, boolean bulletVerifyRun, boolean stuntVerifyRun) {
		startNewRace(baselineRun, bulletVerifyRun, stuntVerifyRun, false);
	}

	public void startNewRace(boolean baselineRun, boolean bulletVerifyRun, boolean stuntVerifyRun, boolean visualVerifyRun) {
		startNewRace(baselineRun, bulletVerifyRun, stuntVerifyRun, visualVerifyRun, false);
	}

	public int getLastRaceSeed() {
		return lastRaceSeed;
	}

	public ConfigHelper.BikeClass getLastRaceBike() {
		return lastRaceBike;
	}

	public net.mypapit.rempit.scenery.Scenery getLastRaceScenery() {
		return lastRaceScenery;
	}

	public CircuitPreset getLastRaceCircuit() {
		return lastRaceCircuit;
	}

	public ConfigHelper.OutlawLevel getLastOutlawLevel() {
		return lastOutlawLevel;
	}

	public ConfigHelper.GameMode getLastRaceMode() {
		return lastRaceMode;
	}

	public void startNewRace(boolean baselineRun, boolean bulletVerifyRun, boolean stuntVerifyRun, boolean visualVerifyRun, boolean audioVerifyRun) {
		boolean deterministicHarness = baselineRun || bulletVerifyRun || stuntVerifyRun || visualVerifyRun || audioVerifyRun;
		lastRaceBike = resolveBikeClass(deterministicHarness);
		Screen prev = getScreen();
		setScreen(null);
		if (prev != null) {
			prev.dispose();
		}
		setScreen(new MotomanLoadingScreen(this, createTrackGenerator(deterministicHarness), baselineRun, bulletVerifyRun, stuntVerifyRun, visualVerifyRun, audioVerifyRun));
	}

	public void returnToTitle() {
		returnToTitleAndShowLeaderboard(-1, false);
	}

	public void returnToTitleAndShowLeaderboard(int highlightRank) {
		returnToTitleAndShowLeaderboard(highlightRank, true);
	}

	private void returnToTitleAndShowLeaderboard(int highlightRank, boolean showLeaderboard) {
		Screen prev = getScreen();
		setScreen(null);
		if (prev != null) {
			prev.dispose();
		}
		netRace = null;
		ConfigHelper.setRaceRideTime(null);
		setScreen(new RempitTitleScreen(this, false, showLeaderboard, highlightRank));
	}

	@Override
	public void render() {
		if (lobby != null) {
			lobby.update();
			RaceSession next = lobby.race();
			if (next != null && netRace == null) startNetRace(next);
			// Without an opponent there is no race to start.
			if (netRace != null && netRace.isPeerGone() && !netRace.isStarted()) returnToLobby();
		}
		super.render();

		Screen screen0 = getScreen();
		if (screen0 instanceof MotomanGameScreen) {
			MotomanGameScreen screen = (MotomanGameScreen) screen0;
			if (screen.isGameFinished() && !screen.isScoreSubmitPending()) {
				setScreen(null);
				screen.dispose();
				setScreen(new MotomanLoadingScreen(this, createTrackGenerator(), false, false));
			}
		} else if (screen0 instanceof MotomanLoadingScreen) {
			MotomanLoadingScreen screen = (MotomanLoadingScreen) screen0;
			if (screen.isLoadingDone()) {
				setScreen(null);
				MotomanGameScreen gameScreen = screen.takeGameScreen();
				screen.dispose();
				setScreen(gameScreen);
			}
		}
	}

	private ConfigHelper.BikeClass resolveBikeClass(boolean deterministicHarness) {
		if (bikeClassOverride != null && !bikeClassOverride.trim().isEmpty()) {
			String normalized = bikeClassOverride.trim().toUpperCase(java.util.Locale.US);
			for (ConfigHelper.BikeClass bc : ConfigHelper.BikeClass.values()) {
				if (bc.name().equals(normalized)) {
					return bc;
				}
			}
		}
		return deterministicHarness ? ConfigHelper.BikeClass.SUPERBIKE_1000 : ConfigHelper.getBikeClass();
	}

	private TrackGenerator createTrackGenerator() {
		return createTrackGenerator(false);
	}

	private TrackGenerator createTrackGenerator(boolean deterministicHarness) {
		int seed;
		if (deterministicHarness) {
			seed = ConfigHelper.DEFAULT_TRACK_SEED;
		} else if (ConfigHelper.isUseCustomSeed()) {
			seed = ConfigHelper.getTrackSeed();
		} else {
			seed = ConfigHelper.randomSeed();
		}
		lastRaceSeed = seed;
		com.badlogic.gdx.Gdx.app.log("REMPIT_SEED", "seed=" + seed + " custom=" + (!deterministicHarness && ConfigHelper.isUseCustomSeed()));
		CircuitPreset circuit = deterministicHarness ? CircuitPreset.CLASSIC : ConfigHelper.getCircuit();
		lastRaceCircuit = circuit;
		// Harness runs keep the original look so device checks stay comparable.
		lastRaceScenery = deterministicHarness ? net.mypapit.rempit.scenery.Scenery.STREET : ConfigHelper.getActiveScenery();
		lastRaceMode = deterministicHarness ? ConfigHelper.GameMode.STUNTS : ConfigHelper.getGameMode();
		lastOutlawLevel = ConfigHelper.getOutlawLevel();
		return !deterministicHarness && lastRaceMode != ConfigHelper.GameMode.TIME
				? circuit.createStuntGenerator(seed) : circuit.createGenerator(seed);
	}

	@Override
	public void pause() {
		super.pause();
		audioEngine.onAppPause();
	}

	@Override
	public void resume() {
		super.resume();
		audioEngine.onAppResume();
	}

	@Override
	public void dispose() {
		super.dispose();
		Screen screen = getScreen();
		if (screen != null) {
			setScreen(null);
			screen.dispose();
		}
		disposeStaticResource();
		audioEngine.dispose();
	}
}
