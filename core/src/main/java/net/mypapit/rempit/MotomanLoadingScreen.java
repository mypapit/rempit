/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import net.mypapit.rempit.net.RaceSession;
import net.mypapit.rempit.track.TrackData;
import net.mypapit.rempit.track.TrackGenerator;

public class MotomanLoadingScreen implements Screen {
	private static BitmapFont bitmapFont;
	private static ExecutorService genTrackSegmentsES;

	public static void initResource() {
		bitmapFont = new BitmapFont();
		genTrackSegmentsES = Executors.newSingleThreadExecutor();
	}

	public static void disposeResource() {
		if (bitmapFont != null) {
			bitmapFont.dispose();
			bitmapFont = null;
		}
		if (genTrackSegmentsES != null) {
			genTrackSegmentsES.shutdownNow();
			genTrackSegmentsES = null;
		}
	}

	private final MotomanGame game;
	private final boolean baselineRun;
	private final boolean bulletVerifyRun;
	private final Stage ui;
	private final Label loadingLabel;
	private final TrackGenerator trackGenerator;
	private final Future<TrackData> trackGenerationResult;
	private MotomanGameScreen gameScreen = null;
	private boolean gameScreenCreating = false, disposed = false;

	public MotomanLoadingScreen(MotomanGame game, TrackGenerator trackGenerator, boolean baselineRun) {
		this(game, trackGenerator, baselineRun, false);
	}

	public MotomanLoadingScreen(MotomanGame game, TrackGenerator trackGenerator, boolean baselineRun, boolean bulletVerifyRun) {
		this(game, trackGenerator, baselineRun, bulletVerifyRun, false, false);
	}

	private final RaceSession session;
	private final boolean stuntVerifyRun;
	private final boolean visualVerifyRun;
	private final boolean audioVerifyRun;

	public MotomanLoadingScreen(MotomanGame game, TrackGenerator trackGenerator, boolean baselineRun, boolean bulletVerifyRun, boolean stuntVerifyRun, boolean visualVerifyRun) {
		this(game, trackGenerator, baselineRun, bulletVerifyRun, stuntVerifyRun, visualVerifyRun, false);
	}

	public MotomanLoadingScreen(MotomanGame game, TrackGenerator trackGenerator, boolean baselineRun, boolean bulletVerifyRun, boolean stuntVerifyRun, boolean visualVerifyRun, boolean audioVerifyRun) {
		this(game, trackGenerator, null, baselineRun, bulletVerifyRun, stuntVerifyRun, visualVerifyRun, audioVerifyRun);
	}

	/** Two-player race. The host generates the track, the guest already has it. */
	public MotomanLoadingScreen(MotomanGame game, RaceSession session) {
		this(game, session.setup().circuit.createDuelGenerator(session.setup().seed), session, false, false, false, false, false);
	}

	private MotomanLoadingScreen(MotomanGame game, TrackGenerator trackGenerator, RaceSession session, boolean baselineRun, boolean bulletVerifyRun, boolean stuntVerifyRun, boolean visualVerifyRun, boolean audioVerifyRun) {
		this.game = game;
		this.session = session;
		this.stuntVerifyRun = stuntVerifyRun;
		this.visualVerifyRun = visualVerifyRun;
		this.audioVerifyRun = audioVerifyRun;
		this.baselineRun = baselineRun;
		this.bulletVerifyRun = bulletVerifyRun;
		this.ui = new Stage(new ScreenViewport());
		this.loadingLabel = new Label("", new Label.LabelStyle(bitmapFont, new Color(1, 0.75f, 0, 1)));
		this.loadingLabel.setAlignment(Align.center);
		this.ui.addActor(loadingLabel);

		this.trackGenerator = trackGenerator;
		this.trackGenerationResult = genTrackSegmentsES.submit(new Callable<TrackData>() {
			@Override
			public TrackData call() {
				if (session != null && session.track() != null) return session.track();
				return MotomanLoadingScreen.this.trackGenerator.generate();
			}
		});
	}

	public boolean isLoadingDone() {
		return gameScreen != null;
	}

	/** Hands over the finished race screen. One that nobody took is disposed with this screen. */
	public MotomanGameScreen takeGameScreen() {
		MotomanGameScreen taken = gameScreen;
		gameScreen = null;
		return taken;
	}

	@Override
	public void render(float delta) {
		if (trackGenerationResult.isDone() && !gameScreenCreating) {
			gameScreenCreating = true;
			final TrackData td;
			try {
				td = trackGenerationResult.get();
			} catch (Exception ex) {
				throw new IllegalStateException(ex);
			}

			if (session != null) session.provideTrack(td);
			Gdx.app.postRunnable(new Runnable() {
				@Override
				public void run() {
					if (disposed) return;
					if (session != null) {
						gameScreen = new MotomanGameScreen(game, session);
						return;
					}
					gameScreen = new MotomanGameScreen(game, td, baselineRun, bulletVerifyRun, stuntVerifyRun, visualVerifyRun, audioVerifyRun);
				}
			});
		}

		Gdx.gl20.glClearColor(0, 0, 0, 1);
		Gdx.gl20.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);

		int loadingProgress = (int) Math.round(trackGenerator.getGenerationProgress() * 100);
		// The guest receives a finished track, so there is no progress to show.
		boolean guest = session != null && !session.isHost();
		loadingLabel.setText(guest ? "Rempit! Loading..." : "Rempit! Loading... " + loadingProgress + "%");
		ui.draw();
	}

	@Override
	public void resize(int width, int height) {
		ui.getViewport().update(width, height, true);
		loadingLabel.setFontScale(Math.max(1.5f, height * 0.003f));
		loadingLabel.setBounds(0, 0, width, height);
	}

	@Override
	public void show() {
	}

	@Override
	public void hide() {
	}

	@Override
	public void pause() {
	}

	@Override
	public void resume() {
	}

	@Override
	public void dispose() {
		disposed = true;
		if (gameScreen != null) gameScreen.dispose();
		ui.dispose();
	}
}
