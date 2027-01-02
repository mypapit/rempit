/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.math.Vector3;
import net.mypapit.rempit.scenery.Scenery;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Scaling;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import net.mypapit.rempit.ConfigHelper.RideTime;
import net.mypapit.rempit.RempitUiTheme.SpringState;
import net.mypapit.rempit.net.RaceCourse;
import net.mypapit.rempit.net.RaceSession;
import net.mypapit.rempit.net.RaceState;
import net.mypapit.rempit.physics.BulletRaceWorld;
import net.mypapit.rempit.track.TrackData;
import net.mypapit.rempit.track.TrackDirection;
import net.mypapit.rempit.track.TrackGuideGenerator;
import net.mypapit.rempit.track.TrackSegment;
import net.mypapit.rempit.vfx.RempitPostProcessor;

public class MotomanGameScreen implements Screen {
	private static Texture texStrengthBarBg;
	private static Texture texStrengthBarFg;
	private static Texture texStrengthBarCur;
	private static Texture texStraight;
	private static Texture texLeftLow;
	private static Texture texLeftMed;
	private static Texture texLeftHigh;
	private static Texture texLeftSharp;
	private static Texture texRightLow;
	private static Texture texRightMed;
	private static Texture texRightHigh;
	private static Texture texRightSharp;
	private static Texture texTrackLoc;
	private static Texture texStuntWheelie;
	private static Texture texStuntWheelieDown;
	private static Texture texStuntSuperman;
	private static Texture texStuntSupermanDown;
	private static ShaderProgram standardShader;

	static ShaderProgram getStandardShader() {
		return standardShader;
	}

	public static void initResource() {
		ShaderProgram.pedantic = false;

		texStrengthBarBg = new Texture(Gdx.files.internal("data/StrengthBarBg.png"), false);
		texStrengthBarFg = new Texture(Gdx.files.internal("data/StrengthBarFg.png"), false);
		texStrengthBarCur = new Texture(Gdx.files.internal("data/StrengthBarCur.png"), false);
		texStraight = new Texture(Gdx.files.internal("data/dir_straight2.png"), false);
		texStraight.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		texLeftLow = new Texture(Gdx.files.internal("data/dir_left_low2.png"), false);
		texLeftLow.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		texLeftMed = new Texture(Gdx.files.internal("data/dir_left_med2.png"), false);
		texLeftMed.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		texLeftHigh = new Texture(Gdx.files.internal("data/dir_left_high2.png"), false);
		texLeftHigh.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		texLeftSharp = new Texture(Gdx.files.internal("data/dir_left_sharp2.png"), false);
		texLeftSharp.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		texRightLow = new Texture(Gdx.files.internal("data/dir_right_low2.png"), false);
		texRightLow.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		texRightMed = new Texture(Gdx.files.internal("data/dir_right_med2.png"), false);
		texRightMed.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		texRightHigh = new Texture(Gdx.files.internal("data/dir_right_high2.png"), false);
		texRightHigh.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		texRightSharp = new Texture(Gdx.files.internal("data/dir_right_sharp2.png"), false);
		texRightSharp.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		texTrackLoc = new Texture(Gdx.files.internal("data/whiteDot.png"), false);
		texStuntWheelie = new Texture(Gdx.files.internal("data/stunt_wheelie.png"), false);
		texStuntWheelie.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		texStuntWheelieDown = new Texture(Gdx.files.internal("data/stunt_wheelie_down.png"), false);
		texStuntWheelieDown.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		texStuntSuperman = new Texture(Gdx.files.internal("data/stunt_superman.png"), false);
		texStuntSuperman.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		texStuntSupermanDown = new Texture(Gdx.files.internal("data/stunt_superman_down.png"), false);
		texStuntSupermanDown.setFilter(TextureFilter.Linear, TextureFilter.Linear);

		standardShader = compileShader("data/shader.standard.vertex.txt", "data/shader.standard.fragment.txt", "standard");
	}

	private static ShaderProgram compileShader(String vertPath, String fragPath, String label) {
		ShaderProgram sp = new ShaderProgram(Gdx.files.internal(vertPath), Gdx.files.internal(fragPath));
		if (!sp.isCompiled()) {
			throw new IllegalStateException(label + " shader failed to compile: " + sp.getLog());
		}
		return sp;
	}

	public static void disposeResource() {
		if (texStrengthBarBg != null) { texStrengthBarBg.dispose(); texStrengthBarBg = null; }
		if (texStrengthBarFg != null) { texStrengthBarFg.dispose(); texStrengthBarFg = null; }
		if (texStrengthBarCur != null) { texStrengthBarCur.dispose(); texStrengthBarCur = null; }
		if (texStraight != null) { texStraight.dispose(); texStraight = null; }
		if (texLeftLow != null) { texLeftLow.dispose(); texLeftLow = null; }
		if (texLeftMed != null) { texLeftMed.dispose(); texLeftMed = null; }
		if (texLeftHigh != null) { texLeftHigh.dispose(); texLeftHigh = null; }
		if (texLeftSharp != null) { texLeftSharp.dispose(); texLeftSharp = null; }
		if (texRightLow != null) { texRightLow.dispose(); texRightLow = null; }
		if (texRightMed != null) { texRightMed.dispose(); texRightMed = null; }
		if (texRightHigh != null) { texRightHigh.dispose(); texRightHigh = null; }
		if (texRightSharp != null) { texRightSharp.dispose(); texRightSharp = null; }
		if (texTrackLoc != null) { texTrackLoc.dispose(); texTrackLoc = null; }
		if (texStuntWheelie != null) { texStuntWheelie.dispose(); texStuntWheelie = null; }
		if (texStuntWheelieDown != null) { texStuntWheelieDown.dispose(); texStuntWheelieDown = null; }
		if (texStuntSuperman != null) { texStuntSuperman.dispose(); texStuntSuperman = null; }
		if (texStuntSupermanDown != null) { texStuntSupermanDown.dispose(); texStuntSupermanDown = null; }
		if (standardShader != null) { standardShader.dispose(); standardShader = null; }
	}

	private final MotomanGame game;
	private final MotorcycleUIHelper uiHelper;
	private final Stage ui;
	private final RempitUiTheme uiTheme;
	private final ConfigHelper.MotorcycleControlMode rideControls;
	private IMotorcycleControlButtonUI controlButtonUI;
	private IMotorcycleInputMeters motorcycleInputMeters;
	private final TextureRegionDrawable directionStraight;
	private final TextureRegionDrawable directionLeftLow;
	private final TextureRegionDrawable directionLeftMed;
	private final TextureRegionDrawable directionLeftHigh;
	private final TextureRegionDrawable directionLeftSharp;
	private final TextureRegionDrawable directionRightLow;
	private final TextureRegionDrawable directionRightMed;
	private final TextureRegionDrawable directionRightHigh;
	private final TextureRegionDrawable directionRightSharp;
	private final Image trackMapImg;
	private final Image trackLocImg;
	private final Label trackPercentageLabel;
	private final Label timeDisplayLabel;
	private final Slider riderStrengthSlider;
	private final Image directionImg;
	private final TextButton pauseHudButton;
	private final Table pauseOverlay;
	private final Table pauseCard;
	private final Label pauseTitleLabel;
	private final TextButton resumeButton;
	private final TextButton pauseSettingsButton;
	private final TextButton restartButton;
	private final TextButton saveScoreButton;
	private final TextButton titleButton;
	private final RempitSettingsDialog settingsDialog;
	private final RempitScoreSubmitDialog scoreSubmitDialog;
	private boolean scoreSubmitPending = false;
	private final SpringState pauseSpring = new SpringState();
	private final RempitPostProcessor postProcessor;
	private final MotomanCamera camera;
	private final SkyBox skyBox;
	private final Track track;
	private final BulletRaceWorld bulletWorld;
	private final Motorcycle motorcycle;
	private final Rider rider;
	private final Tile tile;
	private final BackgroundObjs backgroundObjs;
	private final MotomanBGMusic bgMusic;
	private final BaselineHarness baselineHarness;
	private final BulletVerifyHarness bulletVerifyHarness;
	private final StuntVerifyHarness stuntVerifyHarness;
	private final VisualVerifyHarness visualVerifyHarness;
	private final AudioVerifyHarness audioVerifyHarness;
	private final ImageButton stuntButton;
	private final ImageButton.ImageButtonStyle stuntWheelieStyle;
	private final ImageButton.ImageButtonStyle stuntSupermanStyle;
	private boolean lastStuntSupermanMode = false;
	private final Label speedLabel;
	private final Label speedUnitLabel;
	private int lastShownSpeed = -1;
	private boolean lastShownImperial = false;
	private final Label scoreLabel, strengthLabel, stuntStatus, hintLabel, modeLabel;
	private final Image mapPanel, dashPanel, resultPanel;
	private final RideHints hints;
	private int lastMarks = -1, lastPercentage = -1, lastClock = -1;
	private final String scoreSuffix;
	private String personalBestText;
	private final Label stuntEventLabel;
	private final RempitHudGauges.TachBar tachBar;
	private final RempitHudGauges.ComboMeter comboMeter;
	private final ConfigHelper.GameMode raceMode;
	private final OutlawRace outlaw;
	private final PatrolKit patrolKit;
	private final RivalSFX rivalSfx;
	private final Label[] rivalTags = new Label[3];
	private final Image[] rivalDots = new Image[3];
	private static final Color[] RIVAL_COLORS = {Color.CYAN, new Color(1f,.42f,.12f,1f), Color.VIOLET};
	private float patrolClock = 0f;
	private static final String[] POSITIONS = {"", "1ST", "2ND", "3RD", "4TH"};
	private final net.mypapit.rempit.track.CircuitPreset raceCircuit;
	private int personalBestMs;
	/** Time Attack ghost: best saved run for this track, circuit and bike (null if none). */
	private net.mypapit.rempit.ghost.GhostTrack savedGhost;
	private final net.mypapit.rempit.ghost.GhostRecorder ghostRecorder = new net.mypapit.rempit.ghost.GhostRecorder();
	private final Matrix4 ghostMat = new Matrix4();
	private final Matrix4 ghostBodyTmp = new Matrix4();
	/** Seconds since the bike first pulled away; keeps running through crashes. */
	private float raceClock = 0f;
	private int raceSteps = 0;
	private boolean raceClockRunning = false;
	private static final float GHOST_ALPHA = 0.38f;
	/** Time Attack: seconds added to the clock for every crash. */
	private static final float TIME_ATTACK_CRASH_PENALTY = 3f;
	/** Two-player race; null otherwise. */
	private final RaceSession duel;
	private RaceCourse course;
	private RivalBike rivalBike;
	private NetRaceHud netHud;
	private Label rivalTag;
	private Image rivalDot;
	/** Race time in seconds, following the shared clock without its millisecond steps. */
	private float netTime;
	private float gapAge;
	private boolean ahead, peerFinishShown, peerGoneShown;
	/** The menu of a two-player race does not stop the race. */
	private boolean netMenu;
	private int framesShown;
	/** Riders start this far left and right of the middle. */
	private static final float START_LANE = 5f;
	private boolean captureFrozen = false;
	private boolean wasResumed = false;
	private boolean gameUpdating = true;

	public MotomanGameScreen(final MotomanGame game, TrackData trackData, boolean baselineRun) {
		this(game, trackData, baselineRun, false);
	}

	public MotomanGameScreen(final MotomanGame game, TrackData trackData, boolean baselineRun, boolean bulletVerifyRun) {
		this(game, trackData, baselineRun, bulletVerifyRun, false);
	}

	public MotomanGameScreen(final MotomanGame game, TrackData trackData, boolean baselineRun, boolean bulletVerifyRun, boolean stuntVerifyRun) {
		this(game, trackData, baselineRun, bulletVerifyRun, stuntVerifyRun, false);
	}

	public MotomanGameScreen(final MotomanGame game, TrackData trackData, boolean baselineRun, boolean bulletVerifyRun, boolean stuntVerifyRun, boolean visualVerifyRun) {
		this(game, trackData, baselineRun, bulletVerifyRun, stuntVerifyRun, visualVerifyRun, false);
	}

	public MotomanGameScreen(final MotomanGame game, TrackData trackData, boolean baselineRun, boolean bulletVerifyRun, boolean stuntVerifyRun, boolean visualVerifyRun, boolean audioVerifyRun) {
		this(game, trackData, null, baselineRun, bulletVerifyRun, stuntVerifyRun, visualVerifyRun, audioVerifyRun);
	}

	public MotomanGameScreen(MotomanGame game, RaceSession duel) {
		this(game, duel.track(), duel, false, false, false, false, false);
	}

	private MotomanGameScreen(final MotomanGame game, TrackData trackData, RaceSession duel, boolean baselineRun, boolean bulletVerifyRun, boolean stuntVerifyRun, boolean visualVerifyRun, boolean audioVerifyRun) {
		this.duel = duel;
		this.game = game;
		this.raceMode = game.getLastRaceMode();
		this.raceCircuit = game.getLastRaceCircuit();
		SceneryManager.apply(game.getLastRaceScenery());
		boolean anyHarness = baselineRun || bulletVerifyRun || stuntVerifyRun || visualVerifyRun || audioVerifyRun;
		loadRecords(!anyHarness);
		this.uiHelper = new MotorcycleUIHelper();
		rideControls = ConfigHelper.getMotorcycleControlMode();
		uiHelper.setCalibration(ConfigHelper.usesTilt(rideControls) ? ConfigHelper.tilt() : TiltCalibration.DEFAULT);
		this.uiTheme = new RempitUiTheme();
		this.postProcessor = new RempitPostProcessor();

		this.ui = new Stage(new ScreenViewport());
		createMotorcycleControlUIAndMeter();
		controlButtonUI.addToUI(ui);
		mapPanel = panel();
		dashPanel = panel();
		resultPanel = panel();
		float factor = game.getLastRaceBike().scoreMultiplier;
		scoreSuffix = factor < 1 ? "  ·  " + factor + "x" : "";
		hints = anyHarness || duel != null ? null : new RideHints(rideControls);
		strengthLabel = new Label("RIDER", uiTheme.accentStyle);
		strengthLabel.setAlignment(Align.left);
		ui.addActor(strengthLabel);
		trackPercentageLabel = new Label("", uiTheme.hudStyle);
		trackPercentageLabel.setAlignment(Align.center);
		ui.addActor(trackPercentageLabel);
		timeDisplayLabel = new Label("", uiTheme.hudStyle);
		timeDisplayLabel.setAlignment(Align.center);
		ui.addActor(timeDisplayLabel);
		Slider.SliderStyle riderStrengthSliderStyle = new Slider.SliderStyle();
		riderStrengthSliderStyle.background = new TextureRegionDrawable(new TextureRegion(texStrengthBarBg));
		riderStrengthSliderStyle.knobBefore = new TextureRegionDrawable(new TextureRegion(texStrengthBarFg));
		riderStrengthSliderStyle.knob = new TextureRegionDrawable(new TextureRegion(texStrengthBarCur));
		riderStrengthSlider = new SliderEx(0, 1, 0.000001f, false, riderStrengthSliderStyle);
		riderStrengthSlider.setTouchable(Touchable.disabled);
		ui.addActor(riderStrengthSlider);
		directionImg = new Image();
		directionStraight = new TextureRegionDrawable(new TextureRegion(texStraight));
		directionLeftLow = new TextureRegionDrawable(new TextureRegion(texLeftLow));
		directionLeftMed = new TextureRegionDrawable(new TextureRegion(texLeftMed));
		directionLeftHigh = new TextureRegionDrawable(new TextureRegion(texLeftHigh));
		directionLeftSharp = new TextureRegionDrawable(new TextureRegion(texLeftSharp));
		directionRightLow = new TextureRegionDrawable(new TextureRegion(texRightLow));
		directionRightMed = new TextureRegionDrawable(new TextureRegion(texRightMed));
		directionRightHigh = new TextureRegionDrawable(new TextureRegion(texRightHigh));
		directionRightSharp = new TextureRegionDrawable(new TextureRegion(texRightSharp));
		ui.addActor(directionImg);

		pauseHudButton = new TextButton("II", uiTheme.hudButtonStyle);
		pauseHudButton.pad(0);
		pauseHudButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				game.getAudioEngine().playUiClick();
				if (menuOpen()) gameResume();
				else gamePause();
			}
		});
		ui.addActor(pauseHudButton);

		// Stunt button: Wheelie icon below the speed threshold, Superman icon at or above it.
		stuntWheelieStyle = new ImageButton.ImageButtonStyle();
		stuntWheelieStyle.imageUp = new TextureRegionDrawable(new TextureRegion(texStuntWheelie));
		stuntWheelieStyle.imageDown = new TextureRegionDrawable(new TextureRegion(texStuntWheelieDown));
		stuntSupermanStyle = new ImageButton.ImageButtonStyle();
		stuntSupermanStyle.imageUp = new TextureRegionDrawable(new TextureRegion(texStuntSuperman));
		stuntSupermanStyle.imageDown = new TextureRegionDrawable(new TextureRegion(texStuntSupermanDown));

		stuntButton = new ImageButton(stuntWheelieStyle);
		stuntButton.getImage().setScaling(Scaling.fit);
		stuntButton.getImageCell().expand().fill();
		stuntButton.addListener(new InputListener() {
			@Override
			public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
				if (!gameUpdating) return false;
				uiHelper.setStuntPressed(true);
				ConfigHelper.vibrate(18);
				return true;
			}

			@Override
			public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
				uiHelper.setStuntPressed(false);
			}
		});
		ui.addActor(stuntButton);
		stuntStatus = new Label("STUNT", uiTheme.bodyStyle);
		stuntStatus.setAlignment(Align.center);
		stuntStatus.setTouchable(Touchable.disabled);
		ui.addActor(stuntStatus);
		// Big speedometer readout: number in the hero font, unit underneath.
		speedLabel = new Label("0", uiTheme.heroStyle);
		speedLabel.setAlignment(Align.center);
		speedLabel.setTouchable(Touchable.disabled);
		ui.addActor(speedLabel);
		speedUnitLabel = new Label(SpeedUnits.unit(false), uiTheme.hudStyle);
		speedUnitLabel.setAlignment(Align.center);
		speedUnitLabel.setTouchable(Touchable.disabled);
		ui.addActor(speedUnitLabel);
		scoreLabel = new Label("", uiTheme.accentStyle);
		scoreLabel.setAlignment(Align.center);
		scoreLabel.setTouchable(Touchable.disabled);
		ui.addActor(scoreLabel);
		stuntEventLabel = new Label("", uiTheme.titleStyle);
		stuntEventLabel.setAlignment(Align.center);
		stuntEventLabel.setTouchable(Touchable.disabled);
		ui.addActor(stuntEventLabel);
		tachBar = new RempitHudGauges.TachBar(uiTheme.whiteRegion, uiTheme.font);
		ui.addActor(tachBar);
		comboMeter = new RempitHudGauges.ComboMeter(uiTheme.whiteRegion, uiTheme.heroFont);
		ui.addActor(comboMeter);
		modeLabel = new Label("STUNT SHOW", uiTheme.hotStyle);
		modeLabel.setTouchable(Touchable.disabled);
		modeLabel.setAlignment(Align.center);
		ui.addActor(modeLabel);
		comboMeter.setVisible(raceMode == ConfigHelper.GameMode.STUNTS);
		Label.LabelStyle toast = new Label.LabelStyle(uiTheme.bodyStyle);
		toast.background = new TextureRegionDrawable(uiTheme.whiteRegion).tint(new Color(.035f,.024f,.09f,.88f));
		hintLabel = new Label("", toast);
		hintLabel.setAlignment(Align.center);
		hintLabel.setVisible(false);
		hintLabel.addListener(new ClickListener() {
			@Override public void clicked(InputEvent e, float x, float y) {
				if (hints != null) hints.dismiss();
				hintLabel.setVisible(false);
			}
		});
		ui.addActor(hintLabel);
		stuntEventLabel.setStyle(new Label.LabelStyle(uiTheme.titleStyle));
		stuntEventLabel.getStyle().background = toast.background;
		stuntStatus.setStyle(toast);

		pauseOverlay = new Table();
		pauseOverlay.setFillParent(true);
		pauseOverlay.setBackground(uiTheme.scrimDrawable);
		pauseOverlay.setVisible(false);

		pauseCard = new Table();
		pauseCard.setBackground(uiTheme.panelDrawable);
		pauseCard.setTransform(true);

		pauseTitleLabel = new Label("Rempit! Paused", uiTheme.menuBodyStyle);
		pauseTitleLabel.setAlignment(Align.center);
		resumeButton = new TextButton("Resume", uiTheme.primaryButtonStyle);
		RempitUiTheme.attachMenuButtonSpring(resumeButton);
		resumeButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				game.getAudioEngine().playUiClick();
				gameResume();
			}
		});
		pauseSettingsButton = new TextButton("Settings", uiTheme.buttonStyle);
		RempitUiTheme.attachMenuButtonSpring(pauseSettingsButton);
		pauseSettingsButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				game.getAudioEngine().playUiClick();
				pauseCard.setVisible(false);
				settingsDialog.show();
			}
		});
		restartButton = new TextButton("Restart", uiTheme.buttonStyle);
		RempitUiTheme.attachMenuButtonSpring(restartButton);
		restartButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				game.getAudioEngine().playUiClick();
				restartTrack();
			}
		});
		saveScoreButton = new TextButton("Save Marks & Quit", uiTheme.buttonStyle);
		RempitUiTheme.attachMenuButtonSpring(saveScoreButton);
		saveScoreButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				game.getAudioEngine().playUiClick();
				pauseCard.setVisible(false);
				motorcycle.bankCombo();
				scoreSubmitDialog.show("Save Highscore", buildRunEntry(false), false);
			}
		});
		titleButton = new TextButton("Title Screen", uiTheme.chipButtonStyle);
		RempitUiTheme.attachMenuButtonSpring(titleButton);
		titleButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				game.getAudioEngine().playUiClick();
				if (duel != null) game.leaveNetRace();
				else game.returnToTitle();
			}
		});
		pauseOverlay.add(pauseCard);

		settingsDialog = new RempitSettingsDialog(
				uiTheme,
				new Runnable() {
					@Override
					public void run() {
						postProcessor.syncSettings();
						resetMotionBlurData();
					}
				},
				new Runnable() {
					@Override
					public void run() {
						if (menuOpen()) pauseCard.setVisible(true);
					}
				});
		settingsDialog.setOnClickSound(new Runnable() {
			@Override
			public void run() {
				game.getAudioEngine().playUiClick();
			}
		});

		TrackGuideGenerator trackGuideGenerator = new TrackGuideGenerator();
		trackGuideGenerator.earlyNoticeDistance = 8;
		trackGuideGenerator.generate(trackData.trackSegments);

		skyBox = new SkyBox();
		track = new Track(trackData, ConfigHelper.getTrackDecorationQuota());
		outlaw = raceMode == ConfigHelper.GameMode.OUTLAW && duel == null
				? new OutlawRace(trackData.trackSegments, Track.getTrackScaleFactor(), game.getLastRaceBike(), game.getLastOutlawLevel()) : null;
		patrolKit = outlaw == null ? null : new PatrolKit();
		rivalSfx = outlaw == null ? null : new RivalSFX(game.getAudioEngine());
		bulletWorld = new BulletRaceWorld(track);
		rider = new Rider(track);
		rider.setBulletWorld(bulletWorld);
		rider.outfit = duel != null ? duel.outfit() : ConfigHelper.getRiderOutfit();
		motorcycle = new MainMotorcycle(track, motorcycleInputMeters, game.getLastRaceBike());
		motorcycle.setBulletWorld(bulletWorld);
		motorcycle.rider = rider;
		rider.motorcycle = motorcycle;
		motorcycle.showMarks = outlaw == null && duel == null;
		motorcycle.sfx.initAudio(game.getAudioEngine());
		tile = new Tile();
		backgroundObjs = new BackgroundObjs();
		backgroundObjs.initAudio(game.getAudioEngine());

		camera = new MotomanCamera(67, 1, 1, motorcycle, uiHelper);
		camera.far = 1500;
		motorcycle.fx.init(camera);

		motorcycle.state.pos.set(track.getStartSpawnPosition());
		if (duel != null) {
			float lane = duel.isHost() ? -START_LANE : START_LANE;
			motorcycle.state.pos.translate(lane, 0, 0);
			course = new RaceCourse(trackData.trackSegments, Track.getTrackScaleFactor());
			rivalBike = new RivalBike(duel, track, course, track.getStartSpawnPosition().translate(-lane, 0, 0));
			rivalBike.initAudio(game.getAudioEngine());
		}
		motorcycle.rider.setStrength(1);

		trackMapImg = new Image(new TextureRegionDrawable(new TextureRegion(track.getTrackMap())));
		trackLocImg = new Image(new TextureRegionDrawable(new TextureRegion(texTrackLoc)));
		ui.addActor(trackMapImg);
		if (outlaw != null) {
			for (int i = 0; i < rivalDots.length; i++) {
				Image dot = rivalDots[i] = new Image(new TextureRegionDrawable(new TextureRegion(texTrackLoc)));
				dot.setColor(RIVAL_COLORS[i]);
				dot.setTouchable(Touchable.disabled);
				ui.addActor(dot);
			}
		}
		if (duel != null) {
			rivalDot = new Image(new TextureRegionDrawable(new TextureRegion(texTrackLoc)));
			rivalDot.setColor(Color.CYAN);
			rivalDot.setTouchable(Touchable.disabled);
			ui.addActor(rivalDot);
		}
		ui.addActor(trackLocImg);
		for (Actor actor : new Actor[]{trackLocImg, trackMapImg, trackPercentageLabel, timeDisplayLabel,
				directionImg, strengthLabel}) actor.setTouchable(Touchable.disabled);
		if (outlaw != null) {
			String[] names = {"POLIS", "JEBAT", "KILAT"};
			for (int i = 0; i < rivalTags.length; i++) {
				Label tag = rivalTags[i] = new Label(names[i], toast);
				tag.setAlignment(Align.center);
				tag.setColor(RIVAL_COLORS[i]);
				tag.setTouchable(Touchable.disabled);
				ui.addActor(tag);
			}
			modeLabel.setText(ConfigHelper.modeLabel(raceMode, game.getLastOutlawLevel()).toUpperCase(java.util.Locale.US));
		}
		if (duel != null) {
			rivalTag = new Label(duel.peerName(), toast);
			rivalTag.setAlignment(Align.center);
			rivalTag.setColor(Color.CYAN);
			rivalTag.setTouchable(Touchable.disabled);
			rivalTag.setVisible(false);
			ui.addActor(rivalTag);
			netHud = new NetRaceHud(uiTheme, duel, game);
			netHud.addCountdown(ui);
			netHud.addResult(ui);
			titleButton.setText("Leave Race");
			pauseOverlay.setTouchable(Touchable.enabled);
		}
		ui.addActor(pauseOverlay);
		settingsDialog.addToStage(ui);

		scoreSubmitDialog = new RempitScoreSubmitDialog(uiTheme, new RempitScoreSubmitDialog.Callback() {
			@Override
			public void onSaved(int rank) {
				scoreSubmitPending = false;
				game.returnToTitleAndShowLeaderboard(rank);
			}

			@Override
			public void onRaceAgain() {
				// The run just finished may have set the time and ghost to beat.
				loadRecords(true);
				restartTrack();
			}

			@Override
			public void onSkipped() {
				if (scoreSubmitPending) {
					scoreSubmitPending = false;
					game.returnToTitle();
				} else if (!gameUpdating) {
					pauseCard.setVisible(true);
				}
			}
		});
		scoreSubmitDialog.setOnClickSound(new Runnable() {
			@Override
			public void run() {
				game.getAudioEngine().playUiClick();
			}
		});
		scoreSubmitDialog.addToStage(ui);

		bgMusic = new MotomanBGMusic(game.getAudioEngine());
		bgMusic.play();

		baselineHarness = baselineRun ? new BaselineHarness(this, motorcycle, uiHelper) : null;
		bulletVerifyHarness = bulletVerifyRun ? new BulletVerifyHarness() : null;
		stuntVerifyHarness = stuntVerifyRun ? new StuntVerifyHarness(this, motorcycle, uiHelper) : null;
		visualVerifyHarness = visualVerifyRun ? new VisualVerifyHarness(this, motorcycle, postProcessor, uiHelper) : null;
		audioVerifyHarness = audioVerifyRun ? new AudioVerifyHarness() : null;

		resetMotionBlurData();
	}

	@Override
	public void dispose() {
		ui.dispose();
		uiTheme.dispose();
		postProcessor.dispose();
		skyBox.dispose();
		if (patrolKit != null) patrolKit.dispose();
		if (rivalSfx != null) rivalSfx.dispose();
		if (rivalBike != null) rivalBike.dispose();
		bulletWorld.dispose();
		track.dispose();
		motorcycle.dispose();
		rider.dispose();
		tile.dispose();
		backgroundObjs.dispose();
		bgMusic.dispose();
	}

	/** Reads the time and ghost to beat on this track. */
	private void loadRecords(boolean withGhost) {
		personalBestMs = 0;
		savedGhost = null;
		if (raceMode == ConfigHelper.GameMode.TIME) {
			personalBestMs = RempitLeaderboardStore.getPersonalBestMs(raceCircuit, game.getLastRaceBike(), game.getLastRaceSeed());
			if (withGhost)
				savedGhost = net.mypapit.rempit.ghost.GhostStore.load(raceCircuit, game.getLastRaceBike(), game.getLastRaceSeed());
			// Older versions kept the ghost of a skipped run but not its time.
			int ghostMs = savedGhost != null ? savedGhost.getFinishMs() : 0;
			if (ghostMs > 0 && (personalBestMs <= 0 || ghostMs < personalBestMs)) personalBestMs = ghostMs;
		}
		personalBestText = personalBestMs > 0 ? "PB  " + RempitLeaderboardStore.formatTime(personalBestMs) : "TIME ATTACK";
	}

	private void createMotorcycleControlUIAndMeter() {
		controlButtonUI = MotorcycleControlButtonUIFactory.create(rideControls, uiHelper, uiTheme);
		boolean tilt = ConfigHelper.usesTilt(rideControls);
		switch (rideControls) {
		case CSButtonLeanButton:
		case CSButtonLeanDeviceRot:
		case CSJoystickLeanDeviceRot:
			motorcycleInputMeters = new MotorcycleInputMeters(uiHelper, tilt);
			break;
		default:
			motorcycleInputMeters = new MotorcycleInputMetersEasy(uiHelper,
					ConfigHelper.getCombinedLeanAndCounterSteeringBlendingFactor(), tilt);
		}
	}

	private final Vector3 tmpVec = new Vector3();
	private final Vector3 headlightPosWorld = new Vector3();
	private final Vector3 headlightDirWorld = new Vector3();
	private final Vector3 headlightPosView = new Vector3();
	private final Vector3 headlightDirView = new Vector3();
	private final Matrix4 tmpHeadlightMat = new Matrix4();
	private int motorcycleTrackFinishedPercentage = 0;
	private float deltaBudget = 0;

	@Override
	public void render(float oDelta) {
		oDelta = Math.min(Gdx.graphics.getRawDeltaTime(), 0.1f);
		if (wasResumed) {
			wasResumed = false;
			return;
		}

		if (Gdx.input.isKeyJustPressed(Input.Keys.BACK)) {
			if (scoreSubmitDialog.isOpen()) {
				scoreSubmitDialog.hide();
				if (scoreSubmitPending) {
					scoreSubmitPending = false;
					game.returnToTitle();
				} else if (!gameUpdating) {
					pauseCard.setVisible(true);
				}
			} else if (settingsDialog.isOpen()) {
				settingsDialog.hide();
			} else if (menuOpen()) {
				gameResume();
			} else if (netHud == null || !netHud.isResultOpen()) {
				gamePause();
			}
		}

		if (bulletVerifyHarness != null) {
			bulletVerifyHarness.runOnceIfNeeded(track, bulletWorld, motorcycle, rider, uiHelper);
		}

		if (baselineHarness != null) {
			baselineHarness.update(oDelta);
		}
		if (stuntVerifyHarness != null) {
			stuntVerifyHarness.update(oDelta);
		}
		if (visualVerifyHarness != null) {
			visualVerifyHarness.update(oDelta);
		}
		if (audioVerifyHarness != null) {
			audioVerifyHarness.runOnceIfNeeded(motorcycle, backgroundObjs, game.getAudioEngine(), camera, bgMusic);
		}

		if (menuOpen()) {
			float ps = pauseSpring.step(1f, oDelta);
			pauseCard.setOrigin(Align.center);
			pauseCard.setScale(ps);
			settingsDialog.update(oDelta);
			scoreSubmitDialog.update(oDelta);
		}

		if (duel != null) {
			updateNetClock(oDelta);
			// Both bikes are where the last frame drew them.
			if (framesShown > 0) rivalBike.push(motorcycle, ownRaceState(), oDelta);
		}

		if (gameUpdating && !captureFrozen) {
			uiHelper.sampleTilt(oDelta);
			patrolClock += oDelta;
			deltaBudget += oDelta;
			final float deltaTarget = 1 / 60f;
			while (true) {
				float delta;
				boolean isPersistUpdateStep;
				if (deltaBudget >= deltaTarget) {
					deltaBudget -= deltaTarget;
					delta = deltaTarget;
					isPersistUpdateStep = true;
					backgroundObjs.setPersist(true);
					motorcycle.setPersist(true);
					rider.setPersist(true);
					camera.setPersist(true);
				} else {
					delta = deltaBudget;
					isPersistUpdateStep = false;
					backgroundObjs.setPersist(false);
					motorcycle.setPersist(false);
					rider.setPersist(false);
					camera.setPersist(false);
				}

				TrackSegment motorcycleTrackSegBeforeUpdate = motorcycle.getLastTrackSegment();

				backgroundObjs.update(delta);
				controlButtonUI.update();
				motorcycle.stuntButtonHeld = uiHelper.isStuntPressed();
				motorcycle.update(delta);
				rider.update(delta);
				track.updateCurrentTrackSegment(motorcycle);
				track.updateCurrentTrackSegment(rider);

				if (isPersistUpdateStep) {
					runGameRules(delta);

					TrackDirection trackDirectionNotice = null;
					if (!motorcycle.state.isCrashed &&
						!motorcycle.state.isStandBy &&
						motorcycle.getLastTrackSegment() != motorcycleTrackSegBeforeUpdate)
						trackDirectionNotice = track.getTrackeeDirectionNotice(motorcycle);
					updateTrackDirectionNoticeUI(trackDirectionNotice, delta);
					if (motorcycle.state.isCrashed)
						clearTrackDirectionNoticeUI();

					ui.act(delta);
				}

				camera.setVanishingPointLookingFactor(
						getTrackDirectionNoticeUIDirection(),
						ConfigHelper.getLookIntoCornerLevel());
				camera.followMotorcycle(delta);
				camera.update(false);
				track.updateCurrentTrackSegment(camera);
				track.updateVanishingPoint(camera);

				if (!isPersistUpdateStep)
					break;
			}

			if (ConfigHelper.usesTilt(rideControls))
				camera.alignCameraWithDevice();
			camera.update(true);
		} else {
			ui.act(oDelta);
		}
		game.getAudioEngine().updateListener(camera);
		backgroundObjs.updateAudio(camera, gameUpdating);
		float speed = motorcycle.state.isStandBy ? 0f : motorcycle.state.engineOutput;
		tmpVec.set(0, 0, speed).rot(motorcycle.state.pos);
		if (outlaw != null) {
			// The player's bike is drawn between fixed steps, so place the rivals at the same instant.
			outlaw.present(deltaBudget);
			rivalSfx.update(outlaw, camera.position, tmpVec.x, tmpVec.z, oDelta, gameUpdating && !captureFrozen);
		}
		if (duel != null) {
			updateNetRace(oDelta);
			tmpVec.set(0, 0, speed).rot(motorcycle.state.pos);
			rivalBike.updateSound(camera.position, tmpVec.x, tmpVec.z, oDelta);
		}
		track.props.advance(gameUpdating && !captureFrozen ? oDelta : 0);

		postProcessor.beginScene();
		Gdx.gl20.glDisable(GL20.GL_BLEND);
		Gdx.gl20.glEnable(GL20.GL_CULL_FACE);
		Gdx.gl20.glDisable(GL20.GL_DEPTH_TEST);

		boolean isNight = ConfigHelper.getRideTime() == RideTime.NIGHT;
		float nightFactor = isNight ? 1f : 0f;
		motorcycle.applyBodyTransform(tmpHeadlightMat);
		headlightPosWorld.set(0f, 1.35f, 2.35f).mul(tmpHeadlightMat);
		headlightDirWorld.set(0f, -0.10f, 1f).rot(tmpHeadlightMat).nor();
		headlightPosView.set(headlightPosWorld).mul(camera.view);
		headlightDirView.set(headlightDirWorld).rot(camera.view).nor();

		standardShader.begin();
		standardShader.setUniformi("uBikeLivery", 0);
		standardShader.setUniformf("uGhost", 0f);
		standardShader.setUniformf("uNightFactor", nightFactor);
		SceneryManager.setFogUniforms(standardShader, isNight);
		standardShader.setUniformf("uHeadlightPosView", headlightPosView);
		standardShader.setUniformf("uHeadlightDirView", headlightDirView);
		standardShader.setUniformi("isNoLightEffect", 1);
		skyBox.render(standardShader, camera, ConfigHelper.turnOnBloomEffect());
		Gdx.gl20.glEnable(GL20.GL_BLEND);
		Gdx.gl20.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
		Gdx.gl20.glEnable(GL20.GL_DEPTH_TEST);
		Gdx.gl20.glClear(GL20.GL_DEPTH_BUFFER_BIT);
		backgroundObjs.render(standardShader, camera);
		Gdx.gl20.glClear(GL20.GL_DEPTH_BUFFER_BIT);
		standardShader.setUniformi("uEmissiveMode", 0);
		tile.render(standardShader, camera);
		track.render(standardShader, camera);
		standardShader.setUniformi("isNoLightEffect", 0);
		standardShader.setUniformi("uEmissiveMode", 3);
		rider.render(standardShader, camera);
		motorcycle.render(standardShader, camera);
		if (outlaw != null) renderRivals();
		if (duel != null) renderNetRival();
		renderGhost();
		standardShader.setUniformi("uEmissiveMode", 0);
		standardShader.setUniformi("isNoLightEffect", 1);
		Gdx.gl20.glDisable(GL20.GL_BLEND);
		standardShader.end();

		postProcessor.beginForwardTransparentPass();
		motorcycle.fx.render();
		postProcessor.endSceneAndRenderToScreen(oDelta, motorcycle.getSpeedKmh());
		if (!isNight && SceneryManager.current() == Scenery.PESISIR) {
			postProcessor.renderSunFlare(skyBox.sunDirectionView(camera), camera.projection);
		}

		directionImg.setRotation(uiHelper.getDeviceRotation());
		track.getTrackeeTrackMapLoc(motorcycle, tmpVec);
		placeMapDot(trackLocImg);
		if (outlaw != null) {
			for (int i = 0; i < rivalDots.length; i++) {
				track.getTrackMapLoc(outlaw.grid[i].x, outlaw.grid[i].z, tmpVec);
				placeMapDot(rivalDots[i]);
			}
		}
		if (duel != null) {
			rivalDot.setVisible(rivalBike.isVisible());
			track.getTrackMapLoc(rivalBike.x(), rivalBike.z(), tmpVec);
			placeMapDot(rivalDot);
		}
		if (!motorcycle.state.isCrashed) motorcycleTrackFinishedPercentage = (int) Math.round(track.getTrackeeTrackPercentage(motorcycle) * 100);
		if (lastPercentage != motorcycleTrackFinishedPercentage) {
			lastPercentage = motorcycleTrackFinishedPercentage;
			trackPercentageLabel.setText(lastPercentage + "%");
		}
		updateClockHud();
		riderStrengthSlider.setValue(motorcycle.rider.getStrength());
		updateStuntHud(oDelta);
		ui.draw();
		// By now everything needed for the race has been drawn once and will not stall it.
		if (duel != null && ++framesShown == 3) duel.loaded();
	}

	private boolean menuOpen() {
		return !gameUpdating || netMenu;
	}

	private void updateNetClock(float delta) {
		float clock = duel.raceMs() / 1000f;
		netTime += delta;
		if (Math.abs(clock - netTime) > .1f) netTime = clock;
		else netTime += (clock - netTime) * .1f;
	}

	/** Place and speed of the player's bike. */
	private RaceState ownRaceState() {
		int segment = (Integer) motorcycle.getLastTrackSegment().attributes.get("idx");
		Motorcycle.UpdateState b = motorcycle.state;
		RaceState own = RivalBike.stateAt(b.pos, duel.raceMs(), course, segment);
		own.speed = b.isStandBy || b.isCrashed ? 0 : b.engineOutput;
		return own;
	}

	/** Exchanges positions and refreshes everything about the other rider. */
	private void updateNetRace(float delta) {
		Motorcycle.UpdateState b = motorcycle.state;
		RaceState own = ownRaceState();
		own.lean = b.leanAngle;
		own.pitch = b.stuntPitch;
		own.stunt = b.stuntType;
		own.phase = b.stuntPhase;
		own.flags = (motorcycle.getEngineAndBrakeMeter() > 0 ? RaceState.THROTTLE : 0)
				| (b.isCrashed ? RaceState.CRASHED : 0) | (duel.finishMs() >= 0 ? RaceState.FINISHED : 0);
		duel.report(own);
		rivalBike.update(netTime, delta);
		netHud.update(netTime);

		if (duel.peerFinishMs() >= 0 && !peerFinishShown && duel.finishMs() < 0) {
			netEvent(duel.peerName() + " finished  " + RempitLeaderboardStore.formatTime(duel.peerFinishMs()));
			peerFinishShown = true;
		}
		if (duel.isPeerGone() && !peerGoneShown && duel.result() != RaceSession.Result.LOST) {
			if (duel.finishMs() < 0) netEvent(duel.hasPeerLeft() ? duel.peerName() + " left the race" : "Lost connection to " + duel.peerName());
			peerGoneShown = true;
		}
		gapAge += delta;
		if (gapAge < .25f) return;
		gapAge = 0;
		if (!duel.isStarted() || duel.isPeerGone()) {
			scoreLabel.setText(!duel.isPeerGone() ? "READY"
					: duel.peerFinishMs() < 0 ? duel.hasPeerLeft() ? "1ST" : "SOLO"
					: duel.result() == RaceSession.Result.WON ? "1ST" : "2ND");
			modeLabel.setText("VS " + duel.peerName());
		} else {
			float gap = own.distance - rivalBike.distance();
			boolean open = duel.finishMs() < 0 && duel.peerFinishMs() < 0;
			if (open) ahead = gap >= 0;
			else ahead = duel.finishMs() >= 0 && (duel.peerFinishMs() < 0 || duel.finishMs() <= duel.peerFinishMs());
			scoreLabel.setText(ahead ? "1ST  /  2" : "2ND  /  2");
			// The time the one behind needs to reach the other's place. A slow or fallen bike has no useful figure.
			float chaser = Math.max(40, ahead ? rivalBike.speed() : own.speed);
			float seconds = Math.min(99.9f, Math.abs(gap) / chaser);
			modeLabel.setText(open ? tenths(seconds) + " s " + (ahead ? "AHEAD" : "BEHIND") : "VS " + duel.peerName());
		}
		fitScore();
	}

	private static String tenths(float seconds) {
		int t = Math.round(seconds * 10);
		return t / 10 + "." + t % 10;
	}

	private void netEvent(String text) {
		motorcycle.stuntEventText = text;
		motorcycle.stuntEventTime = 2.5f;
	}

	private void renderNetRival() {
		rivalTag.setVisible(false);
		if (!rivalBike.isVisible()) return;
		float x = rivalBike.x(), z = rivalBike.z(), distance = camera.position.dst(x, 2, z);
		if (distance > 420 || !camera.frustum.sphereInFrustum(x, 2, z, 5)) return;
		rivalBike.render(standardShader, camera);
		if (distance > 300 || distance < 8 || menuOpen()) return;
		camera.project(tmpVec.set(x, 6, z));
		if (tmpVec.z < 0 || tmpVec.z > 1 || tmpVec.y > ui.getHeight() * .79f) return;
		float h = ui.getHeight() * .056f;
		// setFontScale is absolute, so measure the font at its unscaled size.
		rivalTag.setFontScale(h * .72f * uiTheme.font.getScaleY() / uiTheme.font.getLineHeight());
		float w = rivalTag.getPrefWidth() + h * .6f;
		rivalTag.setBounds(tmpVec.x - w / 2, tmpVec.y, w, h);
		rivalTag.setVisible(true);
	}

	/** Centres a dot on the minimap position in tmpVec. */
	private void placeMapDot(Image dot) {
		float size = Gdx.graphics.getHeight() * 0.02f;
		dot.setBounds(
				trackMapImg.getX() + tmpVec.x * trackMapImg.getWidth() / track.getTrackMap().getWidth() - size * 0.5f,
				trackMapImg.getY() + trackMapImg.getHeight() - tmpVec.z * trackMapImg.getHeight() / track.getTrackMap().getHeight() - size * 0.5f,
				size, size);
	}

	private final StringBuilder clockText = new StringBuilder();

	private void updateClockHud() {
		int cs = Math.round(gameTimeUsed * 1000f) / 10;
		if (lastClock == cs) return;
		lastClock = cs;
		int seconds = cs / 100 % 60;
		clockText.setLength(0);
		clockText.append(cs / 6000).append(':');
		if (seconds < 10) clockText.append('0');
		clockText.append(seconds).append('.');
		if (cs % 100 < 10) clockText.append('0');
		clockText.append(cs % 100);
		timeDisplayLabel.setText(clockText);
	}

	/** Builds the leaderboard entry for this run. Name is filled in by the submit dialog. */
	private RempitLeaderboardStore.Entry buildRunEntry(boolean finished) {
		int marks = motorcycle.getStuntScore();
		if (finished && raceMode == ConfigHelper.GameMode.STUNTS) {
			marks += RempitLeaderboardStore.getFinishBonus(motorcycle.getBikeClass());
		}
		if (outlaw != null) marks = outlaw.place;
		int timeMs = finished ? Math.round(gameTimeUsed * 1000f) : 0;
		return new RempitLeaderboardStore.Entry(RempitLeaderboardStore.getLastPlayerName(), marks,
				game.getLastRaceSeed(), motorcycle.getBikeClass(), raceMode, raceCircuit, timeMs, game.getLastOutlawLevel());
	}

	private void updateStuntHud(float dt) {
		boolean imperial = ConfigHelper.isImperialUnits();
		int shown = SpeedUnits.display(motorcycle.getSpeedKmh(), imperial);
		if (shown != lastShownSpeed) {
			lastShownSpeed = shown;
			speedLabel.setText(Integer.toString(shown));
		}
		if (imperial != lastShownImperial || speedUnitLabel.getText().length() == 0) {
			lastShownImperial = imperial;
			speedUnitLabel.setText(SpeedUnits.unit(imperial));
		}
		int marks = motorcycle.getStuntScore();
		if (outlaw != null) {
			if (lastMarks != outlaw.place) {
				lastMarks = outlaw.place;
				scoreLabel.setText(POSITIONS[outlaw.place] + "  /  4");
				fitScore();
			}
		} else if (duel != null) {
			// updateNetRace shows the position here.
		} else if (raceMode == ConfigHelper.GameMode.TIME) {
			scoreLabel.setText(personalBestText);
		} else if (marks != lastMarks) {
			lastMarks = marks;
			scoreLabel.setText("MARKS  " + marks + scoreSuffix);
			fitScore();
		}
		float strength = motorcycle.rider.getStrength();
		boolean low = strength < StuntTuning.wheelieMinStrength;
		strengthLabel.setText(low ? "LOW" : "RIDER");
		strengthLabel.setColor(low ? RempitUiTheme.NEON_MAGENTA : Color.WHITE);
		float rpmIn = motorcycle.state.isStandBy || motorcycle.state.isCrashed ? 0f : motorcycle.getEngineOutputPercentage();
		tachBar.setState(MotorcycleSFX.gearFor(rpmIn), MotorcycleSFX.revFractionFor(rpmIn));
		comboMeter.setState(motorcycle.combo);
		modeLabel.setVisible(outlaw != null || duel != null || comboMeter.isVisible() && !comboMeter.isShowing());
		boolean active = motorcycle.state.stuntType != Motorcycle.STUNT_NONE;
		boolean superman = active ? motorcycle.state.stuntType == Motorcycle.STUNT_SUPERMAN : motorcycle.isSupermanSpeed();
		if (superman != lastStuntSupermanMode) {
			lastStuntSupermanMode = superman;
			stuntButton.setStyle(superman ? stuntSupermanStyle : stuntWheelieStyle);
		}
		boolean ready = !menuOpen() && !active && !motorcycle.state.isCrashed && !motorcycle.state.isStandBy
				&& motorcycle.rider.state.attached
				&& strength >= (superman ? StuntTuning.supermanMinStrength : StuntTuning.wheelieMinStrength)
				&& Math.abs(motorcycle.state.leanAngle) <= (superman ? StuntTuning.supermanMaxLean : StuntTuning.wheelieMaxLean)
				&& (superman || motorcycle.getEngineAndBrakeMeter() >= StuntTuning.wheelieMinThrottle);
		stuntButton.getColor().a = ready || active || uiHelper.isStuntPressed() ? 1f : .56f;
		stuntStatus.setText(active ? "ACTIVE" : ready ? "READY" : "STUNT");
		stuntStatus.setColor(active ? RempitUiTheme.NEON_YELLOW : ready ? RempitUiTheme.NEON_CYAN : Color.WHITE);
		boolean event = motorcycle.stuntEventTime > 0;
		stuntEventLabel.setVisible(event);
		if (event) {
			stuntEventLabel.setText(motorcycle.stuntEventText);
			stuntEventLabel.getColor().a = Math.min(1f, motorcycle.stuntEventTime / 0.4f);
		}
		if (hints != null && gameUpdating) {
			boolean busy = event || directionImg.getDrawable() != null || motorcycle.combo.getChain() > 0;
			String hint = hints.update(dt, motorcycle, busy, ready);
			hintLabel.setVisible(hint != null);
			if (hint != null) hintLabel.setText(hint);
		}
	}

	public void setCaptureFrozen(boolean frozen) {
		captureFrozen = frozen;
		deltaBudget = 0;
	}

	public boolean isGameUpdating() {
		return gameUpdating;
	}

	private void resetMotionBlurData() {
		postProcessor.resetTemporalHistory();
	}

	private void releaseControls() {
		ui.cancelTouchFocus();
		uiHelper.clearAllInputs();
		motorcycle.stuntButtonHeld = false;
	}

	private void gamePause() {
		if (menuOpen()) return;
		releaseControls();
		if (duel != null) {
			netMenu = true;
		} else {
			gameUpdating = false;
			motorcycle.sfx.gamePause();
			bgMusic.gamePause();
		}
		pauseOverlay.setVisible(true);
		pauseCard.setVisible(true);
		pauseTitleLabel.setText((duel != null ? "THE RACE GOES ON\nVS " + duel.peerName()
				: "PAUSED\n" + ConfigHelper.modeLabel(raceMode, game.getLastOutlawLevel())) + "  /  " + raceCircuit.displayName
				+ "\n" + motorcycle.getBikeClass().displayName + "  /  " + RempitSeedCodes.name(game.getLastRaceSeed()));
		pauseTitleLabel.setAlignment(Align.center);
		settingsDialog.hide();
		if (ConfigHelper.isReducedMotion()) {
			pauseSpring.snap(1f);
			pauseCard.setScale(1f);
		} else {
			pauseSpring.snap(0.86f);
			pauseSpring.velocity = 1.6f;
		}
	}

	private void gameResume() {
		if (!menuOpen()) return;
		netMenu = false;
		releaseControls();
		if (hints != null) hints.reload();
		uiHelper.setCalibration(ConfigHelper.usesTilt(rideControls) ? ConfigHelper.tilt() : TiltCalibration.DEFAULT);
		layoutRide(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
		settingsDialog.hide();
		resetMotionBlurData();
		if (!gameUpdating) {
			gameUpdating = true;
			deltaBudget = 0;
			motorcycle.sfx.gameResume();
			bgMusic.gameResume();
		}
		pauseOverlay.setVisible(false);
	}

	public void pauseFromHarness() {
		gamePause();
	}

	public void resumeFromHarness() {
		gameResume();
	}

	private boolean isGhostActive() {
		return savedGhost != null && raceMode == ConfigHelper.GameMode.TIME && ConfigHelper.isGhostEnabled();
	}

	private void renderRivals() {
		boolean steady = ConfigHelper.isReducedMotion();
		standardShader.setUniformf("uPatrolLights", steady ? .5f : PatrolKit.strobe(patrolClock,0),
				steady ? .5f : PatrolKit.strobe(patrolClock,.5f));
		for (int i = 0; i < outlaw.grid.length; i++) {
			OutlawRace.Rival r = outlaw.grid[i];
			Label tag = rivalTags[i];
			tag.setVisible(false);
			float distance = camera.position.dst(r.x,2,r.z);
			if (distance > 420 || !camera.frustum.sphereInFrustum(r.x,2,r.z,5)) continue;
			motorcycle.renderRival(standardShader, camera, r, i == 0 ? patrolKit : null);
			if (distance > 145 || distance < 8 || !gameUpdating) continue;
			camera.project(tmpVec.set(r.x,6,r.z));
			if (tmpVec.z < 0 || tmpVec.z > 1 || tmpVec.y > ui.getHeight()*.79f) continue;
			float h = ui.getHeight()*.056f;
			// setFontScale is absolute, so measure the font at its unscaled size.
			tag.setFontScale(h*.72f*uiTheme.font.getScaleY()/uiTheme.font.getLineHeight());
			// Offset overlapping tags away from the police marker.
			for (int j = 0; j < i; j++) {
				Label other = rivalTags[j];
				if (!other.isVisible() || Math.abs(other.getY()-tmpVec.y) > h) continue;
				float center = other.getX()+other.getWidth()*.5f;
				if (Math.abs(center-tmpVec.x) < h*3.1f)
					tmpVec.x = center + Math.copySign(h*3.1f, tmpVec.x-center);
			}
			tag.setBounds(tmpVec.x-h*1.45f,tmpVec.y,h*2.9f,h);
			tag.setVisible(true);
		}
		patrolKit.renderGlow(standardShader, camera, outlaw.grid[0]);
	}

	private void renderGhost() {
		if (!isGhostActive() || !raceClockRunning) return;
		float t = raceClock + (gameUpdating ? Math.min(deltaBudget, 1 / 60f) : 0f);
		if (!savedGhost.sample(t, ghostMat)) return;
		Gdx.gl20.glDepthMask(false);
		standardShader.setUniformf("uGhost", GHOST_ALPHA);
		motorcycle.renderGhost(standardShader, camera, ghostMat);
		standardShader.setUniformf("uGhost", 0f);
		Gdx.gl20.glDepthMask(true);
	}

	public void restartTrack() {
		releaseControls();
		motorcycle.setPersist(true);
		rider.setPersist(true);
		camera.setPersist(true);
		motorcycle.reset();
		motorcycle.resetStuntScore();
		motorcycle.state.lastTrackSegment = null;
		motorcycle.state.pos.set(track.getStartSpawnPosition());
		rider.state.lastTrackSegment = null;
		rider.setStrength(1f);
		motorcycle.statePersist.copyTo(motorcycle.stateTmp);
		rider.statePersist.copyTo(rider.stateTmp);
		rider.getTrackeePos(tmpVec);
		bulletWorld.updateBikeTransform(motorcycle.state.pos);
		bulletWorld.updateRiderTransform(tmpVec);
		camera.state.lastTrackSegment = null;
		camera.state.vanishingPointNeedReset = true;
		deltaBudget = 0;
		gameTimeUsed = 0;
		raceClock = 0f;
		raceSteps = 0;
		raceClockRunning = false;
		if (outlaw != null) outlaw.reset();
		ghostRecorder.stop();
		motorcycleCrashed = false;
		motorcycleStandBy = false;
		motorcycleFinished = false;
		gameFinished = false;
		gameWined = false;
		motorcycleCrashedTimeRemaining = 0;
		motorcycleStandByTimeRemaining = 0;
		motorcycleFinishedTimeRemaining = 0;
		clearTrackDirectionNoticeUI();
		scoreSubmitPending = false;
		scoreSubmitDialog.hide();
		resetMotionBlurData();
		gameResume();
	}

	private boolean motorcycleCrashed = false;
	private boolean motorcycleStandBy = false;
	private boolean motorcycleFinished = false;
	private boolean gameFinished = false;
	private boolean gameWined = false;
	private float gameTimeUsed = 0;
	private float motorcycleCrashedTimeRemaining;
	private float motorcycleStandByTimeRemaining;
	private float motorcycleFinishedTimeRemaining;
	private final Matrix4 motorcycleCrashedPos = new Matrix4();

	private void runGameRules(float delta) {
		if (motorcycleCrashedTimeRemaining > 0) motorcycleCrashedTimeRemaining -= delta;
		if (motorcycleStandByTimeRemaining > 0) motorcycleStandByTimeRemaining -= delta;
		if (motorcycleFinishedTimeRemaining > 0) motorcycleFinishedTimeRemaining -= delta;

		if (!motorcycleCrashed && motorcycle.state.isCrashed) {
			motorcycleCrashed = true;
			motorcycleCrashedPos.set(motorcycle.state.pos);
			motorcycleCrashedTimeRemaining = 2;
			if (raceMode == ConfigHelper.GameMode.TIME) {
				gameTimeUsed += TIME_ATTACK_CRASH_PENALTY;
				motorcycle.stuntEventText = "CRASH +" + (int) TIME_ATTACK_CRASH_PENALTY + "s";
				motorcycle.stuntEventTime = 1.6f;
			}
		}
		if (motorcycleCrashed && motorcycleCrashedTimeRemaining <= 0) {
			motorcycleCrashed = false;
			motorcycle.reset();
			motorcycle.state.pos.set(motorcycleCrashedPos);
			motorcycle.state.pos.set(track.getSpawnPosition(motorcycle));
			rider.getTrackeePos(tmpVec);
			bulletWorld.updateBikeTransform(motorcycle.state.pos);
			bulletWorld.updateRiderTransform(tmpVec);
			resetMotionBlurData();
		}
		if (!motorcycleCrashed &&
			!motorcycleStandBy &&
			!motorcycleFinished &&
			track.isInTrackEnd(motorcycle)) {
			if (outlaw != null) outlaw.finish();
			motorcycleFinished = true;
			raceClockRunning = false;
			if (duel != null) {
				// The line was crossed at the end of this fixed step, not at the end of the frame.
				duel.finish(duel.raceMs() - Math.round(deltaBudget * 1000));
				gameTimeUsed = duel.finishMs() / 1000f;
				netEvent("FINISH!");
			}
			if (ghostRecorder.isRecording()) {
				net.mypapit.rempit.ghost.GhostTrack run = ghostRecorder.finish(Math.round(gameTimeUsed * 1000f));
				if (net.mypapit.rempit.ghost.GhostRecorder.isBetter(run, savedGhost)) {
					net.mypapit.rempit.ghost.GhostStore.save(raceCircuit, motorcycle.getBikeClass(), game.getLastRaceSeed(), run);
				}
			}
			motorcycle.bankCombo();
			if (outlaw != null) {
				motorcycle.stuntEventText = outlaw.place == 1 ? "YOU WIN!" : "FINISHED " + POSITIONS[outlaw.place];
				motorcycle.stuntEventTime = 2;
			}
			motorcycleFinishedTimeRemaining = 2;
			motorcycle.standBy();
		}
		if (duel != null && motorcycleFinished) {
			if (motorcycleFinishedTimeRemaining <= 0 && !netMenu) netHud.showResult();
			return;
		}
		if (motorcycleFinished && motorcycleFinishedTimeRemaining <= 0) {
			motorcycleFinished = false;
			gameFinished = true;
			gameWined = outlaw == null || outlaw.place == 1;
			boolean isHarness = baselineHarness != null || bulletVerifyHarness != null
					|| stuntVerifyHarness != null || visualVerifyHarness != null || audioVerifyHarness != null;
			if (!isHarness && !scoreSubmitPending) {
				scoreSubmitPending = true;
				gameUpdating = false;
				releaseControls();
				motorcycle.sfx.gamePause();
				bgMusic.gamePause();
				RempitLeaderboardStore.Entry run = buildRunEntry(true);
				RempitLeaderboardStore.recordPersonalBest(run);
				String heading = "Race Complete!";
				if (outlaw != null) heading = gameWined ? "Outlaw Victory!" : "Outlaw  /  " + POSITIONS[outlaw.place];
				if (raceMode == ConfigHelper.GameMode.TIME && (personalBestMs <= 0 || run.timeMs < personalBestMs)) {
					heading = personalBestMs <= 0 ? "Track Record Set!" : "New Personal Best!";
				}
				scoreSubmitDialog.show(heading, run, true);
			}
		}
		if (!motorcycleStandBy &&
			!motorcycleFinished &&
			motorcycle.state.isStandBy) {
			motorcycleStandBy = true;
			motorcycleStandByTimeRemaining = duel != null && !raceClockRunning ? 0 : 2;
		}
		if (!motorcycleFinished &&
			motorcycleStandBy &&
			motorcycleStandByTimeRemaining <= 0 &&
			(duel == null || duel.isStarted())) {
			motorcycleStandBy = false;
			motorcycle.go();
			if (!raceClockRunning && !gameFinished) {
				raceClock = 0f;
				raceSteps = 0;
				raceClockRunning = true;
				boolean isHarness = baselineHarness != null || bulletVerifyHarness != null
						|| stuntVerifyHarness != null || visualVerifyHarness != null || audioVerifyHarness != null;
				if (raceMode == ConfigHelper.GameMode.TIME && !isHarness) {
					ghostRecorder.start();
				}
			}
		}
		if (!motorcycleFinished &&
			!motorcycleStandBy &&
			!motorcycleCrashed) {
			if (outlaw == null && duel == null) gameTimeUsed += delta;
		}
		if (raceClockRunning) {
			raceSteps++;
			raceClock = raceSteps * delta; // fixed 1/60 s persist steps, no float drift
			if (outlaw != null) {
				gameTimeUsed = raceClock;
				stepRivals(delta);
			} else if (duel != null) {
				gameTimeUsed = Math.max(0, duel.raceMs() / 1000f);
			} else {
				ghostRecorder.update(raceClock, motorcycle.applyBodyTransform(ghostBodyTmp));
			}
		} else if (outlaw != null && motorcycleFinished) {
			stepRivals(delta);
		}
	}

	private void stepRivals(float delta) {
		int index = (Integer) motorcycle.getLastTrackSegment().attributes.get("idx");
		motorcycle.state.pos.getTranslation(tmpVec);
		outlaw.step(delta,index,tmpVec.x,tmpVec.z);
	}

	private Image panel() {
		Image image = new Image(uiTheme.panelDrawable);
		image.setTouchable(Touchable.disabled);
		image.getColor().a = .86f;
		ui.addActor(image);
		return image;
	}

	private static void place(Actor actor, Rectangle r) {
		actor.setBounds(r.x, r.y, r.width, r.height);
	}

	private void fitScore() {
		float desired = scoreLabel.getHeight() / 40f;
		scoreLabel.setFontScale(desired);
		float needed = scoreLabel.getPrefWidth();
		if (needed > scoreLabel.getWidth() && scoreLabel.getWidth() > 0)
			scoreLabel.setFontScale(desired * scoreLabel.getWidth() / needed);
	}

	private void layoutRide(int width, int height) {
		float x = Gdx.graphics.getSafeInsetLeft(), y = Gdx.graphics.getSafeInsetBottom();
		float w = width - x - Gdx.graphics.getSafeInsetRight(), h = height - y - Gdx.graphics.getSafeInsetTop();
		RideLayout l = new RideLayout(x, y, w, h, Gdx.graphics.getDensity(), ConfigHelper.mirrored(), ConfigHelper.controlSize());
		controlButtonUI.resize(l);
		tachBar.reducedMotion = comboMeter.reducedMotion = ConfigHelper.isReducedMotion();
		float u = Math.min(h, w*.75f);
		float scale = u / 720;
		place(pauseHudButton, l.pause);
		pauseHudButton.getLabel().setFontScale(1.35f*scale);
		place(stuntButton, l.stunt);
		stuntStatus.setBounds(l.stunt.x, l.stunt.y - .042f*u, l.stunt.width, .041f*u);
		stuntStatus.setFontScale(.81f*scale);
		place(directionImg, l.turn);
		directionImg.setOrigin(Align.center);
		place(stuntEventLabel, l.notice);
		stuntEventLabel.setFontScale(1.1f*scale);
		place(hintLabel, l.notice);
		hintLabel.setFontScale(.83f*scale);
		place(mapPanel, l.map);
		trackMapImg.setBounds(l.map.x+.023f*u, l.map.y+.077f*u, .196f*u, .196f*u);
		trackPercentageLabel.setBounds(l.map.x,l.map.y+.018f*u,l.map.width,.05f*u);
		trackPercentageLabel.setFontScale(.97f*scale);

		Rectangle d = l.dash;
		place(dashPanel, d);
		speedLabel.setBounds(d.x+.012f*u,d.y+.108f*u,.218f*u,.11f*u);
		speedLabel.setFontScale(.96f*scale);
		speedUnitLabel.setBounds(d.x+.218f*u,d.y+.115f*u,.113f*u,.07f*u);
		speedUnitLabel.setFontScale(.82f*scale);
		tachBar.setBounds(d.x+.028f*u,d.y+.079f*u,d.width-.056f*u,.036f*u);
		strengthLabel.setBounds(d.x+.025f*u,d.y+.016f*u,.10f*u,.052f*u);
		strengthLabel.setFontScale(.77f*scale);
		riderStrengthSlider.setBounds(d.x+.127f*u,d.y+.034f*u,.195f*u,.014f*u);

		Rectangle r = l.results;
		place(resultPanel,r);
		boolean time = raceMode == ConfigHelper.GameMode.TIME;
		timeDisplayLabel.setFontScale((time ? 1.68f : .87f)*scale);
		scoreLabel.setFontScale((time ? .96f : 1.04f)*scale);
		if (time) {
			timeDisplayLabel.setBounds(r.x,r.y+.072f*u,r.width,.072f*u);
			scoreLabel.setBounds(r.x,r.y+.018f*u,r.width,.052f*u);
		} else {
			scoreLabel.setBounds(r.x+.013f*u,r.y+.084f*u,r.width*.63f,.056f*u);
			fitScore();
			timeDisplayLabel.setBounds(r.x+r.width*.64f,r.y+.084f*u,r.width*.34f,.056f*u);
			modeLabel.setBounds(r.x,r.y+.017f*u,r.width,.064f*u);
			modeLabel.setFontScale(.88f * scale);
			comboMeter.setBounds(r.x,r.y+.021f*u,r.width,.061f*u);
		}
	}

	@Override
	public void resize(int width, int height) {
		float aspectRatio = (float) width / (float) height;
		camera.viewportWidth = aspectRatio;
		camera.viewportHeight = 1;

		float safeLeft = Gdx.graphics.getSafeInsetLeft();
		float safeRight = Gdx.graphics.getSafeInsetRight();
		float safeTop = Gdx.graphics.getSafeInsetTop();
		float safeBottom = Gdx.graphics.getSafeInsetBottom();

		ui.getViewport().update(width, height, true);
		releaseControls();
		float fontScale = RempitUiTheme.uiScaleForHeight(height);
		uiTheme.font.getData().setScale(fontScale);
		uiTheme.mediumFont.getData().setScale(fontScale * 0.85f);
		layoutRide(width, height);
		float u = uiTheme.resizeMenus(width - safeLeft - safeRight, height - safeTop - safeBottom);
		float menuBtnW = 270f * u;
		float menuBtnH = RempitUiTheme.TOUCH * u;
		float pad = 5f * u;
		uiTheme.size(pauseTitleLabel, 15f);
		pauseOverlay.pad(safeTop, safeLeft, safeBottom, safeRight);
		pauseCard.clearChildren();
		pauseCard.pad(9f * u, 12f * u, 9f * u, 12f * u);
		pauseCard.add(pauseTitleLabel).padBottom(pad).row();
		pauseCard.add(resumeButton).width(menuBtnW).height(menuBtnH).padBottom(pad).row();
		pauseCard.add(pauseSettingsButton).width(menuBtnW).height(menuBtnH).padBottom(pad).row();
		if (duel == null) pauseCard.add(restartButton).width(menuBtnW).height(menuBtnH).padBottom(pad).row();
		if (raceMode == ConfigHelper.GameMode.STUNTS) {
			pauseCard.add(saveScoreButton).width(menuBtnW).height(menuBtnH).padBottom(pad).row();
		}
		pauseCard.add(titleButton).width(menuBtnW).height(menuBtnH).row();
		uiTheme.fit(resumeButton, 18f, menuBtnW);
		uiTheme.fit(pauseSettingsButton, 17f, menuBtnW);
		uiTheme.fit(restartButton, 17f, menuBtnW);
		uiTheme.fit(saveScoreButton, 17f, menuBtnW);
		uiTheme.fit(titleButton, 17f, menuBtnW);
		pauseCard.pack();

		settingsDialog.resize(width, height, safeLeft, safeTop, safeRight, safeBottom);
		scoreSubmitDialog.resize(width, height, safeLeft, safeTop, safeRight, safeBottom);
		if (netHud != null) {
			netHud.resize(width, height, safeLeft, safeTop, safeRight, safeBottom, u);
			if (netHud.isResultOpen()) netHud.showResult();
		}
		postProcessor.resize(width, height);
	}

	@Override
	public void pause() {
		gamePause();
		if (duel == null) return;
		motorcycle.sfx.gamePause();
		rivalBike.mute();
	}

	@Override
	public void resume() {
		wasResumed = true;
		if (duel != null) motorcycle.sfx.gameResume();
		resetMotionBlurData();
		track.resume();
		((TextureRegionDrawable) trackMapImg.getDrawable())
				.getRegion().setTexture(track.getTrackMap());
		skyBox.resume();
	}

	private float lastTrackDirectionUpdateRemaining = 0;
	private TrackDirection lastShowingTrackDirectionUI = null;

	private void clearTrackDirectionNoticeUI() {
		lastTrackDirectionUpdateRemaining = 0;
		lastShowingTrackDirectionUI = null;
		directionImg.setDrawable(null);
	}

	private void updateTrackDirectionNoticeUI(TrackDirection td, float delta) {
		final float lastTrackDirectionUpdateSpan = 5;
		if (lastTrackDirectionUpdateRemaining > 0)
			lastTrackDirectionUpdateRemaining -= delta;
		if (td != null) lastTrackDirectionUpdateRemaining = lastTrackDirectionUpdateSpan;
		if (lastTrackDirectionUpdateRemaining <= 0)
			directionImg.setDrawable(null);
		else if (directionImg.getDrawable() != null) {
			float alpha = lastTrackDirectionUpdateRemaining / lastTrackDirectionUpdateSpan;
			alpha *= alpha * alpha;
			directionImg.setColor(1, 1, 1, alpha);
		}

		if (td == lastShowingTrackDirectionUI) return;
		if (td == null) return;
		switch (td) {
		case Straight: directionImg.setDrawable(directionStraight); break;
		case LeftLow: directionImg.setDrawable(directionLeftLow); break;
		case LeftMed: directionImg.setDrawable(directionLeftMed); break;
		case LeftHigh: directionImg.setDrawable(directionLeftHigh); break;
		case LeftSharp: directionImg.setDrawable(directionLeftSharp); break;
		case RightLow: directionImg.setDrawable(directionRightLow); break;
		case RightMed: directionImg.setDrawable(directionRightMed); break;
		case RightHigh: directionImg.setDrawable(directionRightHigh); break;
		case RightSharp: directionImg.setDrawable(directionRightSharp); break;
		default: directionImg.setDrawable(null); break;
		}
		if (directionImg.getDrawable() != null)
			directionImg.setColor(1, 1, 1, 1);
		lastShowingTrackDirectionUI = td;
	}

	private TrackDirection getTrackDirectionNoticeUIDirection() {
		Drawable d = directionImg.getDrawable();
		if (d == null) return null;
		if (d == directionStraight) return TrackDirection.Straight;
		if (d == directionLeftLow) return TrackDirection.LeftLow;
		if (d == directionRightLow) return TrackDirection.RightLow;
		if (d == directionLeftMed) return TrackDirection.LeftMed;
		if (d == directionRightMed) return TrackDirection.RightMed;
		if (d == directionLeftHigh) return TrackDirection.LeftHigh;
		if (d == directionRightHigh) return TrackDirection.RightHigh;
		if (d == directionLeftSharp) return TrackDirection.LeftSharp;
		if (d == directionRightSharp) return TrackDirection.RightSharp;
		throw new IllegalStateException("unknown direction");
	}

	@Override
	public void show() {
		Gdx.input.setInputProcessor(ui);
		Gdx.input.setCatchKey(Input.Keys.BACK, true);
	}

	@Override
	public void hide() {
	}

	public boolean isGameFinished() {
		return gameFinished;
	}

	public boolean isScoreSubmitPending() {
		return scoreSubmitPending;
	}

	public boolean isGameWined() {
		return gameWined;
	}

	public float getGameTimeUsed() {
		return gameTimeUsed;
	}
}
