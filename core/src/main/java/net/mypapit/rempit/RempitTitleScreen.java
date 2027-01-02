/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.nio.IntBuffer;
import java.util.List;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.GL30;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.Texture.TextureWrap;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.GLFrameBuffer.FrameBufferBuilder;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.BufferUtils;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import com.crashinvaders.vfx.VfxManager;
import com.crashinvaders.vfx.effects.GaussianBlurEffect;
import com.crashinvaders.vfx.effects.GaussianBlurEffect.BlurType;

import net.mypapit.rempit.ConfigHelper.RideTime;
import net.mypapit.rempit.RempitUiTheme.SpringState;
import net.mypapit.rempit.track.TrackData;
import net.mypapit.rempit.track.TrackGenerator;
import net.mypapit.rempit.track.TrackSegment;

public class RempitTitleScreen implements Screen {
	private static final IntBuffer DRAW_BUFFERS_2 = BufferUtils.newIntBuffer(2);
	private static final IntBuffer DRAW_BUFFERS_1 = BufferUtils.newIntBuffer(1);

	static {
		DRAW_BUFFERS_2.put(GL30.GL_COLOR_ATTACHMENT0);
		DRAW_BUFFERS_2.put(GL30.GL_COLOR_ATTACHMENT1);
		DRAW_BUFFERS_2.flip();
		DRAW_BUFFERS_1.put(GL30.GL_COLOR_ATTACHMENT0);
		DRAW_BUFFERS_1.flip();
	}

	private final MotomanGame game;
	private final Stage stage;
	private final RempitUiTheme theme;
	private final RiderClothesDialog clothesDialog;
	private final RempitSettingsDialog settingsDialog;
	private final RempitSeedDialog seedDialog;
	private final RempitTitleMenu titleMenu;
	private final RempitMultiplayerDialog multiplayerDialog;
	private final RempitLeaderboardDialog leaderboardDialog;
	private final SpringState entranceSpring = new SpringState();
	private final boolean visualVerify;
	private boolean openLeaderboardOnShow;
	private final int leaderboardHighlightRank;

	private final MotomanCamera orbitCamera;
	private final SkyBox titleSkyBox;
	private final Tile titleTile;
	private final BackgroundObjs titleBackgroundObjs;
	private Track titleTrack;
	private final Vector3 orbitPivot = new Vector3();
	private final Vector3 headlightPosView = new Vector3();
	private final Vector3 headlightDirView = new Vector3();
	private final Texture titleScrimTex;

	private FrameBuffer titleFbo;
	private Texture titleColorTex;
	private final VfxManager titleVfxManager;
	private final GaussianBlurEffect titleBlurEffect;
	private int screenW = 1;
	private int screenH = 1;
	private int titleFbW = -1;
	private int titleFbH = -1;
	private float orbitAngle = 0.65f;

	private int visualStep = 0;
	private float visualT = 0f;
	private float captureHold = 0f;

	public RempitTitleScreen(final MotomanGame game) {
		this(game, false, false, -1);
	}

	public RempitTitleScreen(final MotomanGame game, boolean visualVerify) {
		this(game, visualVerify, false, -1);
	}

	public RempitTitleScreen(final MotomanGame game, boolean visualVerify, boolean openLeaderboardOnShow, int leaderboardHighlightRank) {
		this.game = game;
		this.visualVerify = visualVerify;
		this.openLeaderboardOnShow = openLeaderboardOnShow;
		this.leaderboardHighlightRank = leaderboardHighlightRank;
		this.theme = new RempitUiTheme();
		this.stage = new Stage(new ScreenViewport());

		SceneryManager.apply(ConfigHelper.getActiveScenery());
		this.titleSkyBox = new SkyBox();
		this.titleTile = new Tile();
		this.titleBackgroundObjs = new BackgroundObjs();
		rebuildTitleTrack(getPreviewSeed());

		this.orbitCamera = new MotomanCamera(58f, 1.77f, 1f, null, null);
		this.orbitCamera.near = 1f;
		this.orbitCamera.far = 3000f;

		this.titleVfxManager = new VfxManager(Format.RGBA8888);
		this.titleBlurEffect = new GaussianBlurEffect(BlurType.Gaussian5x5b);
		this.titleBlurEffect.setAmount(1.75f);
		this.titleBlurEffect.setPasses(4);
		this.titleVfxManager.addEffect(titleBlurEffect);

		this.titleScrimTex = RempitUiTheme.createSolidTexture(new Color(0.02f, 0.04f, 0.09f, 0.28f));

		titleMenu = new RempitTitleMenu(theme, new RempitTitleMenu.Listener() {
			@Override
			public void onPlay() {
				game.getAudioEngine().playUiClick();
				game.startNewRace(false);
			}

			@Override
			public void onMultiplayer() {
				multiplayerDialog.show();
			}

			@Override
			public void onHighscores() {
				leaderboardDialog.show(-1);
			}

			@Override
			public void onSettings() {
				settingsDialog.show();
			}

			@Override
			public void onTrackCode() {
				seedDialog.show();
			}

			@Override
			public void onClothes() {
				clothesDialog.show();
			}

			@Override
			public void onSelectionChanged(boolean trackChanged) {
				settingsDialog.refreshLabels();
				SceneryManager.apply(ConfigHelper.getActiveScenery());
				if (trackChanged) rebuildTitleTrack(getPreviewSeed());
			}

			@Override
			public void onClick() {
				game.getAudioEngine().playUiClick();
			}
		});
		titleMenu.root.setBackground(new TextureRegionDrawable(new TextureRegion(titleScrimTex)));
		stage.addActor(titleMenu.root);

		settingsDialog = new RempitSettingsDialog(
				theme,
				new Runnable() {
					@Override
					public void run() {
						titleMenu.refresh();
					}
				},
				null);
		settingsDialog.setOnClickSound(new Runnable() {
			@Override
			public void run() {
				game.getAudioEngine().playUiClick();
			}
		});
		settingsDialog.addToStage(stage);

		clothesDialog = new RiderClothesDialog(theme);
		clothesDialog.setOnClickSound(new Runnable() {
			@Override
			public void run() {
				game.getAudioEngine().playUiClick();
			}
		});
		clothesDialog.addToStage(stage);

		seedDialog = new RempitSeedDialog(theme, new Runnable() {
			@Override
			public void run() {
				titleMenu.refresh();
				rebuildTitleTrack(getPreviewSeed());
				multiplayerDialog.trackCodeChanged();
			}
		});
		seedDialog.setOnClickSound(new Runnable() {
			@Override
			public void run() {
				game.getAudioEngine().playUiClick();
			}
		});
		seedDialog.addToStage(stage);

		multiplayerDialog = new RempitMultiplayerDialog(theme, game.getLobby(), new Runnable() {
			@Override
			public void run() {
				seedDialog.show();
			}
		});
		multiplayerDialog.setOnClickSound(new Runnable() {
			@Override
			public void run() {
				game.getAudioEngine().playUiClick();
			}
		});
		multiplayerDialog.addToStage(stage);

		leaderboardDialog = new RempitLeaderboardDialog(theme);
		leaderboardDialog.setOnClickSound(new Runnable() {
			@Override
			public void run() {
				game.getAudioEngine().playUiClick();
			}
		});
		leaderboardDialog.setRaceListener(new RempitLeaderboardDialog.RaceListener() {
			@Override
			public void onRaceTrack(RempitLeaderboardStore.Entry e) {
				ConfigHelper.setGameMode(e.mode);
				if (e.level != null) ConfigHelper.setOutlawLevel(e.level);
				ConfigHelper.setCircuit(e.circuit);
				ConfigHelper.setBikeClass(e.bike);
				ConfigHelper.setTrackSeed(e.seed);
				ConfigHelper.setUseCustomSeed(true);
				game.startNewRace(false);
			}
		});
		leaderboardDialog.addToStage(stage);
	}

	private static int getPreviewSeed() {
		return ConfigHelper.isUseCustomSeed() ? ConfigHelper.getTrackSeed() : ConfigHelper.DEFAULT_TRACK_SEED;
	}



	private void rebuildTitleTrack(int previewSeed) {
		if (titleTrack != null) {
			titleTrack.dispose();
		}
		TrackGenerator tg = ConfigHelper.getCircuit().createPreviewGenerator(previewSeed);
		TrackData td = tg.generate();
		titleTrack = new Track(td, 2);

		List<TrackSegment> segs = td.trackSegments;
		TrackSegment focusSeg = segs.get(Math.min(8, Math.max(0, segs.size() - 1)));
		float scale = Track.getTrackScaleFactor();
		orbitPivot.set(
				(focusSeg.x1 + focusSeg.x2) * 0.5f * scale,
				4.5f,
				(focusSeg.y1 + focusSeg.y2) * 0.5f * scale);
	}


	void openMultiplayer() {
		multiplayerDialog.show();
	}

	public void openSettingsFromHarness() {
		settingsDialog.show();
	}

	public void closeSettingsFromHarness() {
		settingsDialog.hide();
	}

	@Override
	public void show() {
		Gdx.input.setInputProcessor(stage);
		Gdx.input.setCatchKey(Input.Keys.BACK, true);
		if (ConfigHelper.isReducedMotion()) {
			entranceSpring.snap(1f);
			titleMenu.getSetupPanel().setScale(1f);
		} else {
			entranceSpring.snap(0.90f);
			entranceSpring.velocity = 1.4f;
		}
		if (openLeaderboardOnShow) {
			openLeaderboardOnShow = false;
			leaderboardDialog.show(leaderboardHighlightRank);
		}
	}

	@Override
	public void render(float delta) {
		if (Gdx.input.isKeyJustPressed(Input.Keys.BACK)) {
			if (leaderboardDialog.isOpen()) {
				leaderboardDialog.hide();
			} else if (clothesDialog.isOpen()) {
				clothesDialog.hide();
			} else if (seedDialog.isOpen()) {
				seedDialog.hide();
			} else if (multiplayerDialog.isOpen()) {
				multiplayerDialog.back();
			} else if (settingsDialog.isOpen()) {
				settingsDialog.hide();
			} else {
				Gdx.app.exit();
			}
			return;
		}

		renderBlurredOrbitBackground(delta);

		float scale = entranceSpring.step(1f, delta);
		titleMenu.getSetupPanel().setOrigin(Align.center);
		titleMenu.getSetupPanel().setScale(scale);
		clothesDialog.update(delta);
		settingsDialog.update(delta);
		seedDialog.update(delta);
		multiplayerDialog.update();
		leaderboardDialog.update(delta);

		clothesDialog.renderPreview(MotomanGameScreen.getStandardShader(), delta);
		stage.act(delta);
		stage.draw();

		if (visualVerify) {
			updateVisualCapture(delta);
		}
	}

	private void renderBlurredOrbitBackground(float delta) {
		ShaderProgram shader = MotomanGameScreen.getStandardShader();
		if (shader == null || titleFbo == null) {
			boolean isNight = ConfigHelper.getRideTime() == RideTime.NIGHT;
			Gdx.gl.glClearColor(isNight ? 0.03f : 0.07f, isNight ? 0.04f : 0.10f, isNight ? 0.09f : 0.16f, 1f);
			Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
			return;
		}

		if (!ConfigHelper.isReducedMotion()) {
			orbitAngle += delta * 0.22f;
		} else {
			orbitAngle = 0.65f;
		}

		float radius = 44f;
		float camX = orbitPivot.x + (float) Math.cos(orbitAngle) * radius;
		float camZ = orbitPivot.z + (float) Math.sin(orbitAngle) * radius;
		float camY = orbitPivot.y + 9.5f + (float) Math.sin(orbitAngle * 1.4f) * 2.0f;

		orbitCamera.position.set(camX, camY, camZ);
		orbitCamera.up.set(0f, 1f, 0f);
		orbitCamera.lookAt(orbitPivot.x, orbitPivot.y + 3.0f, orbitPivot.z);
		orbitCamera.update(true);

		boolean isNight = ConfigHelper.getRideTime() == RideTime.NIGHT;
		float nightFactor = isNight ? 1f : 0f;
		headlightPosView.set(0f, 0f, 0f);
		headlightDirView.set(0f, -0.18f, -1f).nor();

		titleFbo.begin();
		if (Gdx.gl30 != null) {
			Gdx.gl30.glDrawBuffers(2, DRAW_BUFFERS_2);
		}
		Gdx.gl20.glClearColor(0f, 0f, 0f, 1f);
		Gdx.gl20.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
		Gdx.gl20.glDisable(GL20.GL_BLEND);
		Gdx.gl20.glEnable(GL20.GL_CULL_FACE);
		Gdx.gl20.glDisable(GL20.GL_DEPTH_TEST);

		shader.begin();
		shader.setUniformi("uBikeLivery", 0);
		shader.setUniformf("uNightFactor", nightFactor);
		SceneryManager.setFogUniforms(shader, isNight);
		shader.setUniformf("uHeadlightPosView", headlightPosView);
		shader.setUniformf("uHeadlightDirView", headlightDirView);
		shader.setUniformi("isNoLightEffect", 1);

		titleSkyBox.render(shader, orbitCamera, ConfigHelper.turnOnBloomEffect());
		Gdx.gl20.glEnable(GL20.GL_BLEND);
		Gdx.gl20.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
		Gdx.gl20.glEnable(GL20.GL_DEPTH_TEST);
		Gdx.gl20.glClear(GL20.GL_DEPTH_BUFFER_BIT);
		titleBackgroundObjs.render(shader, orbitCamera);
		Gdx.gl20.glClear(GL20.GL_DEPTH_BUFFER_BIT);
		shader.setUniformi("uEmissiveMode", 0);
		titleTile.render(shader, orbitCamera);
		titleTrack.props.advance(delta);
		titleTrack.renderOrbitScene(shader, orbitCamera);
		shader.setUniformi("uEmissiveMode", 0);
		Gdx.gl20.glDisable(GL20.GL_BLEND);
		shader.end();

		if (Gdx.gl30 != null) {
			Gdx.gl30.glDrawBuffers(1, DRAW_BUFFERS_1);
		}
		titleFbo.end();

		Gdx.gl20.glDisable(GL20.GL_CULL_FACE);
		Gdx.gl20.glDisable(GL20.GL_DEPTH_TEST);
		Gdx.gl20.glDisable(GL20.GL_BLEND);

		titleVfxManager.useAsInput(titleColorTex);
		titleVfxManager.applyEffects();
		titleVfxManager.renderToScreen(0, 0, screenW, screenH);
	}

	private void updateVisualCapture(float delta) {
		if (captureHold > 0f) {
			captureHold -= delta;
			return;
		}
		visualT += delta;
		switch (visualStep) {
		case 0:
			if (visualT >= 0.5f) {
				Gdx.app.log("REMPIT_VISUAL_CAPTURE", "m4_title");
				captureHold = 2.0f;
				visualStep = 1;
				visualT = 0f;
			}
			break;
		case 1:
			settingsDialog.show();
			visualStep = 2;
			visualT = 0f;
			break;
		case 2:
			if (visualT >= 0.5f) {
				Gdx.app.log("REMPIT_VISUAL_CAPTURE", "m4_settings");
				captureHold = 2.0f;
				visualStep = 3;
				visualT = 0f;
			}
			break;
		default:
			settingsDialog.hide();
			game.startNewRace(false, false, false, true);
			break;
		}
	}

	@Override
	public void resize(int width, int height) {
		if (width <= 0 || height <= 0) return;
		this.screenW = width;
		this.screenH = height;

		orbitCamera.viewportWidth = (float) width / (float) height;
		orbitCamera.viewportHeight = 1f;
		orbitCamera.update(true);

		int fbW = Math.max(1, width / 2);
		int fbH = Math.max(1, height / 2);
		if (titleFbo == null || fbW != titleFbW || fbH != titleFbH) {
			titleFbW = fbW;
			titleFbH = fbH;
			if (titleFbo != null) {
				titleFbo.dispose();
			}
			FrameBufferBuilder builder = new FrameBufferBuilder(fbW, fbH);
			builder.addColorTextureAttachment(GL30.GL_RGBA8, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE);
			builder.addColorTextureAttachment(GL30.GL_RGBA8, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE);
			builder.addDepthRenderBuffer(GL30.GL_DEPTH_COMPONENT24);
			titleFbo = builder.build();

			titleColorTex = titleFbo.getTextureAttachments().get(0);
			titleColorTex.setFilter(TextureFilter.Linear, TextureFilter.Linear);
			titleColorTex.setWrap(TextureWrap.ClampToEdge, TextureWrap.ClampToEdge);

			titleVfxManager.resize(fbW, fbH);
		}

		stage.getViewport().update(width, height, true);

		float safeLeft = Gdx.graphics.getSafeInsetLeft();
		float safeTop = Gdx.graphics.getSafeInsetTop();
		float safeRight = Gdx.graphics.getSafeInsetRight();
		float safeBottom = Gdx.graphics.getSafeInsetBottom();

		theme.resizeMenus(width - safeLeft - safeRight, height - safeTop - safeBottom);
		titleMenu.resize(width, height, safeLeft, safeTop, safeRight, safeBottom);

		clothesDialog.resize(width, height, safeLeft, safeTop, safeRight, safeBottom);
		settingsDialog.resize(width, height, safeLeft, safeTop, safeRight, safeBottom);
		seedDialog.resize(width, height, safeLeft, safeTop, safeRight, safeBottom);
		multiplayerDialog.resize(width, height, safeLeft, safeTop, safeRight, safeBottom);
		leaderboardDialog.resize(width, height, safeLeft, safeTop, safeRight, safeBottom);
	}

	@Override
	public void pause() {
	}

	@Override
	public void resume() {
		titleTrack.resume();
		titleSkyBox.resume();
	}

	@Override
	public void hide() {
	}

	@Override
	public void dispose() {
		if (titleFbo != null) {
			titleFbo.dispose();
			titleFbo = null;
		}
		titleVfxManager.dispose();
		titleBlurEffect.dispose();
		titleTrack.dispose();
		titleMenu.dispose();
		clothesDialog.dispose();
		titleScrimTex.dispose();
		stage.dispose();
		theme.dispose();
	}
}
