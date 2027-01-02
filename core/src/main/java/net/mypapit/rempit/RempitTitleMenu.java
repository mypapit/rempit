/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.util.Locale;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Scaling;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;

import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.ConfigHelper.GameMode;
import net.mypapit.rempit.ConfigHelper.OutlawLevel;
import net.mypapit.rempit.ConfigHelper.RideTime;
import net.mypapit.rempit.scenery.Scenery;
import net.mypapit.rempit.track.CircuitPreset;

/**
 * Arcade title menu: logo and big RIDE button on the left, race setup panel on the right
 * with ride time, Mode, Circuit, Scenery and Track selectors. Bike captures sit above RIDE. Pure Stage2D, no 3D, so it can be
 * previewed and tested on its own. The 3D orbit backdrop is drawn by {@link RempitTitleScreen}.
 */
public class RempitTitleMenu {
	public interface Listener {
		void onPlay();

		void onMultiplayer();

		void onHighscores();

		void onSettings();

		void onTrackCode();

		void onClothes();

		/** Selection changed; trackChanged is true when the backdrop track should be rebuilt. */
		void onSelectionChanged(boolean trackChanged);

		void onClick();
	}

	private final RempitUiTheme theme;
	private final Listener listener;

	public final Table root;
	private final Table leftColumn;
	private final Table setupPanel;
	private final Label logoLabel;
	private final TextButton playButton;
	private final TextButton multiplayerButton;
	private final TextButton highscoresButton;
	private final TextButton settingsButton;
	private final TextButton rideTimeButton;
	private final TextButton clothesButton;
	/** Takes the place of the panel heading while Outlaw is selected. */
	private final TextButton levelButton;
	private Table headingSlot;

	private final Label setupHeading;
	private final Selector modeSelector;
	private final Selector circuitSelector;
	private final Selector scenerySelector;
	private final Selector bikeSelector;
	private final TextureRegionDrawable[] captures = new TextureRegionDrawable[BikeClass.values().length];
	private final Texture bikeAtlas;
	private final Image bikeImage = new Image();
	private final Label handlingLabel;
	private final StatBar speedBar;
	private final StatBar accelBar;
	private final StatBar marksBar;
	private final Label speedLabel;
	private final Label accelLabel;
	private final Label marksLabel;
	private final Label trackCaption;
	private final Label trackNameLabel;
	private final Label trackCodeLabel;
	private final TextButton trackButton;

	private float pulseT = 0f;
	private float rideFontScale = 0.5f;
	private float unit = 1f;
	private float garageWidth;
	private float innerWidth;

	public RempitTitleMenu(final RempitUiTheme theme, final Listener listener) {
		this.theme = theme;
		this.listener = listener;

		logoLabel = new Label("REMPIT!", theme.logoStyle);
		logoLabel.setAlignment(Align.center);

		playButton = new TextButton("RIDE!", theme.primaryBigButtonStyle);
		RempitUiTheme.attachMenuButtonSpring(playButton);
		playButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				listener.onPlay();
			}
		});

		multiplayerButton = new TextButton("MULTIPLAYER", theme.buttonStyle);
		RempitUiTheme.attachMenuButtonSpring(multiplayerButton);
		multiplayerButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				listener.onClick();
				listener.onMultiplayer();
			}
		});

		highscoresButton = new TextButton("HIGHSCORES", theme.buttonStyle);
		RempitUiTheme.attachMenuButtonSpring(highscoresButton);
		highscoresButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				listener.onClick();
				listener.onHighscores();
			}
		});

		settingsButton = new TextButton("SETTINGS", theme.buttonStyle);
		RempitUiTheme.attachMenuButtonSpring(settingsButton);
		settingsButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				listener.onClick();
				listener.onSettings();
			}
		});

		rideTimeButton = new TextButton("", theme.chipButtonStyle);
		RempitUiTheme.attachMenuButtonSpring(rideTimeButton);
		rideTimeButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				listener.onClick();
				ConfigHelper.setRideTime(ConfigHelper.getRideTime() == RideTime.DAY ? RideTime.NIGHT : RideTime.DAY);
				refresh();
				listener.onSelectionChanged(false);
			}
		});

		clothesButton = new TextButton("CLOTHES", theme.chipButtonStyle);
		RempitUiTheme.attachMenuButtonSpring(clothesButton);
		clothesButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				listener.onClick();
				listener.onClothes();
			}
		});

		levelButton = new TextButton("", theme.chipButtonStyle);
		RempitUiTheme.attachMenuButtonSpring(levelButton);
		levelButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				listener.onClick();
				OutlawLevel[] all = OutlawLevel.values();
				ConfigHelper.setOutlawLevel(all[(ConfigHelper.getOutlawLevel().ordinal() + 1) % all.length]);
				refresh();
				listener.onSelectionChanged(false);
			}
		});

		setupHeading = new Label("RACE SETUP", theme.menuHotStyle);
		setupHeading.setAlignment(Align.left);

		modeSelector = new Selector(theme, "MODE", new Runnable() {
			@Override
			public void run() {
				cycleMode(-1);
			}
		}, new Runnable() {
			@Override
			public void run() {
				cycleMode(1);
			}
		});
		circuitSelector = new Selector(theme, "CIRCUIT", new Runnable() {
			@Override
			public void run() {
				cycleCircuit(-1);
			}
		}, new Runnable() {
			@Override
			public void run() {
				cycleCircuit(1);
			}
		});
		scenerySelector = new Selector(theme, "SCENERY", new Runnable() {
			@Override
			public void run() {
				cycleScenery(-1);
			}
		}, new Runnable() {
			@Override
			public void run() {
				cycleScenery(1);
			}
		});
		bikeSelector = new Selector(theme, "BIKE", new Runnable() {
			@Override
			public void run() {
				cycleBike(-1);
			}
		}, new Runnable() {
			@Override
			public void run() {
				cycleBike(1);
			}
		});

		bikeImage.setScaling(Scaling.fit);
		bikeAtlas = new Texture(Gdx.files.internal("data/selector/bikes.png"), true);
		bikeAtlas.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
		int rowHeight = bikeAtlas.getHeight() / captures.length;
		for (BikeClass bike : BikeClass.values()) {
			int y = bike.ordinal() * rowHeight + 4;
			captures[bike.ordinal()] = new TextureRegionDrawable(
					new TextureRegion(bikeAtlas, 0, y, bikeAtlas.getWidth(), rowHeight - 8));
		}
		handlingLabel = new Label("", theme.menuAccentStyle);
		handlingLabel.setAlignment(Align.center);
		speedBar = new StatBar(theme.whiteRegion);
		accelBar = new StatBar(theme.whiteRegion);
		marksBar = new StatBar(theme.whiteRegion);
		speedLabel = new Label("TOP SPEED", theme.menuMutedStyle);
		accelLabel = new Label("ACCEL", theme.menuMutedStyle);
		marksLabel = new Label("STUNT MARKS", theme.menuMutedStyle);

		trackCaption = new Label("TRACK", theme.menuMutedStyle);
		trackNameLabel = new Label("", theme.menuTitleStyle);
		trackNameLabel.setAlignment(Align.left);
		trackCodeLabel = new Label("", theme.menuAccentStyle);
		trackCodeLabel.setAlignment(Align.left);
		trackButton = new TextButton("CHANGE", theme.chipButtonStyle);
		RempitUiTheme.attachMenuButtonSpring(trackButton);
		trackButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				listener.onClick();
				listener.onTrackCode();
			}
		});

		leftColumn = new Table();
		setupPanel = new Table();
		setupPanel.setBackground(theme.panelDrawable);
		setupPanel.setTransform(true);

		root = new Table();
		root.setFillParent(true);

		// Gentle idle pulse on the RIDE button so the eye lands on it first.
		root.addAction(new com.badlogic.gdx.scenes.scene2d.Action() {
			@Override
			public boolean act(float delta) {
				pulseT += delta;
				if (!ConfigHelper.isReducedMotion() && !playButton.isPressed()) {
					float s = 1f + 0.035f * (float) Math.sin(pulseT * 3.2f);
					playButton.getLabel().setFontScale(rideFontScale * s);
				}
				return false;
			}
		});

		refresh();
	}

	public void dispose() {
		bikeAtlas.dispose();
	}

	private void cycleMode(int dir) {
		listener.onClick();
		GameMode[] all = GameMode.values();
		ConfigHelper.setGameMode(all[Math.floorMod(ConfigHelper.getGameMode().ordinal() + dir, all.length)]);
		refresh();
		listener.onSelectionChanged(false);
	}

	private void cycleCircuit(int dir) {
		listener.onClick();
		CircuitPreset[] all = CircuitPreset.values();
		ConfigHelper.setCircuit(all[Math.floorMod(ConfigHelper.getCircuit().ordinal() + dir, all.length)]);
		refresh();
		listener.onSelectionChanged(true);
	}

	/** Cycles Auto, then every scenery in enum order. */
	private void cycleScenery(int dir) {
		listener.onClick();
		Scenery[] all = Scenery.values();
		Scenery cur = ConfigHelper.getSceneryChoice();
		int idx = cur == null ? 0 : cur.ordinal() + 1;
		int next = Math.floorMod(idx + dir, all.length + 1);
		ConfigHelper.setSceneryChoice(next == 0 ? null : all[next - 1]);
		refresh();
		listener.onSelectionChanged(false);
	}

	public static Color colorFor(Scenery s) {
		switch (s) {
		case PESISIR:
			return RempitUiTheme.NEON_ORANGE;
		case FLYOVER_KL:
			return RempitUiTheme.NEON_MAGENTA;
		case STREET:
		default:
			return RempitUiTheme.NEON_CYAN;
		}
	}

	private void cycleBike(int dir) {
		listener.onClick();
		BikeClass[] all = BikeClass.values();
		ConfigHelper.setBikeClass(all[Math.floorMod(ConfigHelper.getBikeClass().ordinal() + dir, all.length)]);
		refresh();
		listener.onSelectionChanged(false);
	}

	public static Color colorFor(GameMode mode) {
		return mode == GameMode.TIME ? RempitUiTheme.NEON_CYAN : RempitUiTheme.NEON_MAGENTA;
	}

	public static Color colorFor(CircuitPreset c) {
		switch (c) {
		case CITY:
		case HIGHWAY:
			return RempitUiTheme.NEON_CYAN;
		case TOUGE:
			return RempitUiTheme.NEON_LIME;
		case STUNT_STRIP:
			return RempitUiTheme.NEON_MAGENTA;
		case GRAND_PRIX:
			return RempitUiTheme.NEON_ORANGE;
		case CLASSIC:
		default:
			return RempitUiTheme.NEON_YELLOW;
		}
	}

	public static Color colorFor(BikeClass b) {
		switch (b) {
		case KAPCAI_125:
			return RempitUiTheme.NEON_YELLOW;
		case SPORT_250:
			return RempitUiTheme.NEON_CYAN;
		case SUPERBIKE_1000:
		default:
			return RempitUiTheme.NEON_MAGENTA;
		}
	}

	private static String bikeTagline(BikeClass b) {
		switch (b) {
		case KAPCAI_125:
			return "Quick turns · Fast recovery";
		case SPORT_250:
			return "Balanced handling · Smooth combos";
		case SUPERBIKE_1000:
		default:
			return "Stable at speed · Brake early";
		}
	}

	/** Re-reads every selection from {@link ConfigHelper}. */
	public void refresh() {
		GameMode mode = ConfigHelper.getGameMode();
		CircuitPreset circuit = ConfigHelper.getCircuit();
		BikeClass bike = ConfigHelper.getBikeClass();

		modeSelector.setValue(mode.displayName.toUpperCase(Locale.US), mode.tagline, colorFor(mode));
		circuitSelector.setValue(circuit.displayName.toUpperCase(Locale.US), circuit.tagline, colorFor(circuit));
		Scenery chosen = ConfigHelper.getSceneryChoice();
		Scenery active = ConfigHelper.getActiveScenery();
		scenerySelector.setValue(
				(chosen == null ? "AUTO: " : "") + active.displayName.toUpperCase(Locale.US),
				active.tagline,
				colorFor(active));
		bikeSelector.setValue(bike.displayName.toUpperCase(Locale.US), bikeTagline(bike), colorFor(bike));

		bikeImage.setDrawable(captures[bike.ordinal()]);
		// Low-speed response relative to the Sport, and time to lower a fully lifted wheel.
		handlingLabel.setText(String.format(Locale.ROOT, "TURN-IN %d%%   ·   RECOVERY %.2fs",
				Math.round(100 * bike.handling.steeringResponse(0f)),
				StuntTuning.wheelieMaxPitch / bike.handling.wheelieRecoveryRate));
		boolean imperial = ConfigHelper.isImperialUnits();
		int speed = SpeedUnits.display(bike.maxEngineOutput * StuntTuning.KMH_PER_OUTPUT, imperial);
		speedLabel.setText(speed + " " + SpeedUnits.unit(imperial));
		int acceleration = SpeedUnits.display(bike.accelRate * StuntTuning.KMH_PER_OUTPUT, imperial);
		accelLabel.setText("+" + acceleration + " " + SpeedUnits.unit(imperial) + "/S");
		marksLabel.setText(String.format(Locale.ROOT, "%.2fx MARKS", bike.scoreMultiplier));
		Color bc = colorFor(bike);
		speedBar.set(bike.maxEngineOutput / 200f, bc);
		accelBar.set(bike.accelRate / 50f, bc);
		float maxMult = 0f;
		for (BikeClass b : BikeClass.values()) maxMult = Math.max(maxMult, b.scoreMultiplier);
		marksBar.set(bike.scoreMultiplier / maxMult, bc);

		if (ConfigHelper.isUseCustomSeed()) {
			int seed = ConfigHelper.getTrackSeed();
			trackNameLabel.setText(RempitSeedCodes.name(seed).toUpperCase(Locale.US));
			trackCodeLabel.setText("CODE " + RempitSeedCodes.format(seed) + "  ·  LOCKED");
		} else {
			trackNameLabel.setText("NEW TRACK EVERY RACE");
			trackCodeLabel.setText("Lock a code to replay it");
		}

		rideTimeButton.setText(ConfigHelper.getRideTime() == RideTime.DAY ? "DAY RIDE" : "NIGHT RIDE");
		levelButton.setText("RIVALS: " + ConfigHelper.getOutlawLevel().displayName.toUpperCase(Locale.US));
		if (innerWidth > 0f) {
			fillHeadingSlot();
			fitText();
		}
	}

	private void fillHeadingSlot() {
		headingSlot.clearChildren();
		headingSlot.left();
		if (ConfigHelper.getGameMode() == GameMode.OUTLAW)
			headingSlot.add(levelButton).width(innerWidth * 0.34f).height(RempitUiTheme.TOUCH * unit);
		else headingSlot.add(setupHeading).left();
	}

	/** Sizes below are menu units; see {@link RempitUiTheme#menuUnit}. */
	public void resize(int width, int height, float safeLeft, float safeTop, float safeRight, float safeBottom) {
		float usableW = width - safeLeft - safeRight;
		unit = theme.resizeMenus(usableW, height - safeTop - safeBottom);
		float u = unit;
		float pad = 6f * u;
		// Very wide phones keep the two columns together instead of stretching the rows.
		usableW = Math.min(usableW - pad * 2f, 780f * u);
		float leftW = usableW * 0.395f;
		float panelW = usableW * 0.59f;
		float touch = RempitUiTheme.TOUCH * u;

		logoLabel.setFontScale(Math.min(leftW / 600f, 48f * u / (theme.logoFont.getLineHeight() / theme.logoFont.getScaleY())));

		garageWidth = leftW - 16f * u;
		float arrow = 40f * u;
		Table garage = new Table();
		garage.setBackground(theme.panelDrawable);
		garage.pad(6f * u, 8f * u, 8f * u, 8f * u);
		garage.add(bikeSelector.value).colspan(3).width(garageWidth).row();
		garage.add(bikeSelector.prev).size(arrow, 56f * u);
		garage.add(bikeImage).size(garageWidth - arrow * 2f, 66f * u);
		garage.add(bikeSelector.next).size(arrow, 56f * u).row();
		garage.add(bikeSelector.tagline).colspan(3).width(garageWidth).row();
		garage.add(handlingLabel).colspan(3).width(garageWidth).padBottom(3f * u).row();
		Table stats = new Table();
		for (Label label : new Label[] { speedLabel, accelLabel, marksLabel }) {
			label.setAlignment(Align.center);
			stats.add(label).width(garageWidth / 3f);
		}
		stats.row();
		for (StatBar bar : new StatBar[] { speedBar, accelBar, marksBar }) {
			stats.add(bar).size(garageWidth * 0.29f, 5f * u).padTop(2f * u);
		}
		garage.add(stats).colspan(3).width(garageWidth);

		float rideH = 54f * u;
		rideFontScale = rideH * 0.62f / (theme.heroFont.getLineHeight() / theme.heroFont.getScaleY());
		playButton.getLabel().setFontScale(rideFontScale);
		Table small = new Table();
		float halfW = (leftW - pad) * 0.5f;
		small.add(highscoresButton).width(halfW).height(touch).padRight(pad);
		small.add(settingsButton).width(halfW).height(touch);

		leftColumn.clearChildren();
		leftColumn.add(logoLabel).width(leftW).height(46f * u).padBottom(4f * u).row();
		leftColumn.add(garage).width(leftW).padBottom(pad).row();
		Table ride = new Table();
		ride.add(playButton).width(halfW).height(rideH).padRight(pad);
		ride.add(multiplayerButton).width(halfW).height(rideH);
		leftColumn.add(ride).padBottom(pad).row();
		leftColumn.add(small);

		float side = 8f * u + RempitUiTheme.PANEL_GLOW;
		innerWidth = panelW - 2f * side;
		Table heading = new Table();
		headingSlot = new Table();
		fillHeadingSlot();
		heading.add(headingSlot).expandX().left();
		heading.add(clothesButton).width(innerWidth * 0.30f).height(touch).padRight(pad);
		heading.add(rideTimeButton).width(innerWidth * 0.32f).height(touch);

		Table trackText = new Table();
		trackText.left();
		trackText.add(trackCaption).left().row();
		trackText.add(trackNameLabel).width(innerWidth * 0.68f).left().row();
		trackText.add(trackCodeLabel).width(innerWidth * 0.68f).left();
		Table trackRow = new Table();
		trackRow.add(trackText).expandX().left();
		trackRow.add(trackButton).width(innerWidth * 0.29f).height(touch);

		setupPanel.clearChildren();
		setupPanel.pad(9f * u, side, 9f * u, side);
		setupPanel.add(heading).width(innerWidth).padBottom(pad).row();
		for (Selector selector : new Selector[] { modeSelector, circuitSelector, scenerySelector }) {
			selector.layout(innerWidth, 56f * u, 50f * u);
			setupPanel.add(selector.table).width(innerWidth).padBottom(pad).row();
		}
		setupPanel.add(trackRow).width(innerWidth).row();
		fitText();

		root.clearChildren();
		root.pad(safeTop, safeLeft, safeBottom, safeRight);
		root.add(leftColumn).width(leftW).padRight(usableW * 0.015f);
		root.add(setupPanel).width(panelW);
	}

	/** Text changes with every selection, so long values are fitted again after each refresh. */
	private void fitText() {
		float u = unit;
		float touchW = innerWidth - 2f * 50f * u - 8f * u;
		modeSelector.fit(theme, touchW);
		circuitSelector.fit(theme, touchW);
		scenerySelector.fit(theme, touchW);
		theme.fit(bikeSelector.value, 19f, garageWidth);
		theme.fit(bikeSelector.tagline, 13f, garageWidth);
		theme.fit(bikeSelector.prev, 22f, garageWidth);
		theme.fit(bikeSelector.next, 22f, garageWidth);
		theme.fit(handlingLabel, 12f, garageWidth);
		theme.fit(speedLabel, 12f, garageWidth / 3f);
		theme.fit(accelLabel, 12f, garageWidth / 3f);
		theme.fit(marksLabel, 12f, garageWidth / 3f);
		float halfW = (garageWidth + 10f * u) * 0.5f;
		theme.fit(highscoresButton, 15f, halfW);
		theme.fit(multiplayerButton, 15f, halfW);
		theme.fit(settingsButton, 15f, halfW);
		theme.size(setupHeading, 18f);
		theme.fit(levelButton, 15f, innerWidth * 0.34f);
		theme.fit(clothesButton, 15f, innerWidth * 0.30f);
		theme.fit(rideTimeButton, 15f, innerWidth * 0.32f);
		theme.size(trackCaption, 12f);
		theme.fit(trackNameLabel, 17f, innerWidth * 0.68f);
		theme.fit(trackCodeLabel, 13f, innerWidth * 0.68f);
		theme.fit(trackButton, 15f, innerWidth * 0.29f);
	}

	public Table getSetupPanel() {
		return setupPanel;
	}

	/** One "< VALUE >" row with the caption, value and tagline stacked between the arrows. */
	static final class Selector {
		final Table table = new Table();
		private final Label caption;
		private final Label value;
		private final Label tagline;
		final TextButton prev;
		final TextButton next;

		Selector(RempitUiTheme theme, String captionText, final Runnable onPrev, final Runnable onNext) {
			caption = new Label(captionText, theme.menuMutedStyle);
			caption.setAlignment(Align.center);
			value = new Label("", new Label.LabelStyle(theme.menuFont, Color.WHITE));
			value.setAlignment(Align.center);
			tagline = new Label("", theme.menuMutedStyle);
			tagline.setAlignment(Align.center);
			tagline.setEllipsis(true);
			prev = new TextButton("<", theme.chipButtonStyle);
			next = new TextButton(">", theme.chipButtonStyle);
			RempitUiTheme.attachMenuButtonSpring(prev);
			RempitUiTheme.attachMenuButtonSpring(next);
			prev.addListener(new ClickListener() {
				@Override
				public void clicked(InputEvent event, float x, float y) {
					onPrev.run();
				}
			});
			next.addListener(new ClickListener() {
				@Override
				public void clicked(InputEvent event, float x, float y) {
					onNext.run();
				}
			});
		}

		void setValue(String text, String tag, Color color) {
			value.setText(text);
			value.getStyle().fontColor = color;
			value.setStyle(value.getStyle());
			tagline.setText(tag);
		}

		void layout(float width, float rowH, float arrowW) {
			Table text = new Table();
			text.add(caption).growX().row();
			text.add(value).growX().row();
			text.add(tagline).growX();
			table.clearChildren();
			table.add(prev).size(arrowW, rowH);
			table.add(text).width(width - arrowW * 2f);
			table.add(next).size(arrowW, rowH);
		}

		/** Caption and value only, for filter rows. */
		void layoutCompact(RempitUiTheme theme, float width, float rowH, float arrowW) {
			layout(width, rowH, arrowW);
			float textWidth = width - arrowW * 2f;
			fit(theme, textWidth);
			theme.fit(value, 16f, textWidth * 0.94f);
			tagline.remove();
		}

		void fit(RempitUiTheme theme, float textWidth) {
			theme.size(caption, 12f);
			theme.fit(value, 20f, textWidth);
			theme.fit(tagline, 13f, textWidth);
			theme.fit(prev, 22f, textWidth);
			theme.fit(next, 22f, textWidth);
		}
	}

	/** Ten-segment neon stat bar. */
	static final class StatBar extends Actor {
		private static final int SEGMENTS = 10;
		private final TextureRegion white;
		private final Color color = new Color();
		private final Color tmp = new Color();
		private float value;

		StatBar(TextureRegion white) {
			this.white = white;
			setTouchable(Touchable.disabled);
		}

		void set(float v, Color c) {
			value = Math.max(0f, Math.min(1f, v));
			color.set(c);
		}

		@Override
		public void draw(Batch batch, float parentAlpha) {
			float gap = Math.max(1f, getWidth() * 0.012f);
			float segW = (getWidth() - gap * (SEGMENTS - 1)) / SEGMENTS;
			int lit = Math.max(1, Math.round(value * SEGMENTS));
			for (int i = 0; i < SEGMENTS; i++) {
				tmp.set(color);
				if (i >= lit) {
					tmp.r *= 0.2f;
					tmp.g *= 0.2f;
					tmp.b *= 0.25f;
					tmp.a = 0.6f;
				}
				tmp.a *= parentAlpha;
				batch.setColor(tmp);
				batch.draw(white, getX() + i * (segW + gap), getY(), segW, getHeight());
			}
			batch.setColor(Color.WHITE);
		}
	}
}
