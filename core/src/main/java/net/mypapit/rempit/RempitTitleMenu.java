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
import net.mypapit.rempit.ConfigHelper.RideTime;
import net.mypapit.rempit.scenery.Scenery;
import net.mypapit.rempit.track.CircuitPreset;

/**
 * Arcade title menu: logo and big RIDE button on the left, race setup panel on the right
 * with Mode, Circuit, Scenery and Track selectors. Bike captures sit above RIDE. Pure Stage2D, no 3D, so it can be
 * previewed and tested on its own. The 3D orbit backdrop is drawn by {@link RempitTitleScreen}.
 */
public class RempitTitleMenu {
	public interface Listener {
		void onPlay();

		void onHighscores();

		void onSettings();

		void onTrackCode();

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
	private final Label taglineLabel;
	private final TextButton playButton;
	private final TextButton highscoresButton;
	private final TextButton settingsButton;
	private final TextButton rideTimeButton;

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

	public RempitTitleMenu(final RempitUiTheme theme, final Listener listener) {
		this.theme = theme;
		this.listener = listener;

		logoLabel = new Label("REMPIT!", theme.logoStyle);
		logoLabel.setAlignment(Align.center);
		taglineLabel = new Label("SUPERBIKE STUNTS  ·  STREET RACING", theme.accentStyle);
		taglineLabel.setAlignment(Align.center);

		playButton = new TextButton("RIDE!", theme.primaryBigButtonStyle);
		RempitUiTheme.attachMenuButtonSpring(playButton);
		playButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				listener.onPlay();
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

		setupHeading = new Label("RACE SETUP", theme.hotStyle);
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
		handlingLabel = new Label("", theme.accentStyle);
		handlingLabel.setAlignment(Align.center);
		speedBar = new StatBar(theme.whiteRegion);
		accelBar = new StatBar(theme.whiteRegion);
		marksBar = new StatBar(theme.whiteRegion);
		speedLabel = new Label("TOP SPEED", theme.mutedStyle);
		accelLabel = new Label("ACCEL", theme.mutedStyle);
		marksLabel = new Label("STUNT MARKS", theme.mutedStyle);

		trackCaption = new Label("TRACK", theme.mutedStyle);
		trackNameLabel = new Label("", theme.titleStyle);
		trackNameLabel.setAlignment(Align.left);
		trackCodeLabel = new Label("", theme.accentStyle);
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
		speedLabel.setText("TOP " + speed + " " + SpeedUnits.unit(imperial));
		int acceleration = SpeedUnits.display(bike.accelRate * StuntTuning.KMH_PER_OUTPUT, imperial);
		accelLabel.setText("+" + acceleration + " " + SpeedUnits.unit(imperial) + "/S");
		marksLabel.setText(String.format(Locale.ROOT, "MARKS %.2fx", bike.scoreMultiplier));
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
			trackCodeLabel.setText("Lock a code to replay or share a track");
		}

		rideTimeButton.setText(ConfigHelper.getRideTime() == RideTime.DAY ? "DAY RIDE" : "NIGHT RIDE");
	}

	public void resize(int width, int height, float safeLeft, float safeTop, float safeRight, float safeBottom) {
		float pad = Math.max(7f, height * 0.016f);
		float usableW = width - safeLeft - safeRight - pad * 2f;
		float leftW = usableW * 0.40f;
		float panelW = usableW * 0.56f;
		float usableH = height - safeTop - safeBottom - 2 * pad;
		float btnH = usableH * 0.10f;
		float scale = Math.min(usableH / 680f, leftW / 440f);

		// Logo font is generated at 112 px; fit "REMPIT!" to the column width.
		float logoScale = Math.min(usableH / 900f, leftW / 600f);
		logoLabel.setFontScale(logoScale);
		taglineLabel.setFontScale(0.80f * scale);
		setupHeading.setFontScale(0.95f);

		leftColumn.clearChildren();
		leftColumn.add(logoLabel).width(leftW).padBottom(pad * 0.2f).row();
		leftColumn.add(taglineLabel).width(leftW).padBottom(pad).row();

		Table garage = new Table();
		garage.setBackground(theme.panelDrawable);
		float inside = leftW - pad * 3;
		float arrow = Math.min(inside * 0.16f, usableH * 0.095f);
		garage.pad(pad);
		bikeSelector.value.setFontScale(1.16f * scale);
		bikeSelector.tagline.setFontScale(.72f * scale);
		bikeSelector.tagline.setAlignment(Align.center);
		garage.add(bikeSelector.value).colspan(3).width(inside).row();
		garage.add(bikeSelector.prev).size(arrow, arrow * 1.35f);
		garage.add(bikeImage).size(inside - arrow * 2, usableH * .225f);
		garage.add(bikeSelector.next).size(arrow, arrow * 1.35f).row();
		garage.add(bikeSelector.tagline).colspan(3).width(inside).row();
		handlingLabel.setFontScale(.66f * scale);
		garage.add(handlingLabel).colspan(3).width(inside).padBottom(pad * .5f).row();

		Table stats = new Table();
		Label[] labels = { speedLabel, accelLabel, marksLabel };
		StatBar[] bars = { speedBar, accelBar, marksBar };
		for (Label label : labels) {
			label.setAlignment(Align.center);
			label.setFontScale(.65f * scale);
			stats.add(label).width(inside / 3);
		}
		stats.row();
		for (StatBar bar : bars) stats.add(bar).size(inside * .29f, usableH * .012f).padTop(pad * .4f);
		garage.add(stats).colspan(3).width(inside);
		leftColumn.add(garage).width(leftW).padBottom(pad).row();
		leftColumn.add(playButton).width(leftW * 0.86f).height(btnH * 1.35f).padBottom(pad * 1.4f).row();
		Table small = new Table();
		float halfW = (leftW * 0.86f - pad) * 0.5f;
		small.add(highscoresButton).width(halfW).height(btnH * 0.9f).padRight(pad);
		small.add(settingsButton).width(halfW).height(btnH * 0.9f);
		leftColumn.add(small).padBottom(pad).row();
		leftColumn.add(rideTimeButton).width(leftW * 0.5f).height(btnH * 0.78f).row();
		rideFontScale = btnH * 1.35f * 0.62f / theme.heroFont.getLineHeight();
		playButton.getLabel().setFontScale(rideFontScale);

		float innerW = panelW - pad * 3.2f;
		float rowH = usableH * .092f;
		modeSelector.layout(innerW, rowH, pad);
		circuitSelector.layout(innerW, rowH, pad);
		scenerySelector.layout(innerW, rowH, pad);

		Table trackRow = new Table();
		Table trackText = new Table();
		trackText.left();
		trackCaption.setFontScale(0.72f);
		trackNameLabel.setFontScale(0.92f);
		trackCodeLabel.setFontScale(0.72f);
		trackText.add(trackCaption).left().row();
		trackText.add(trackNameLabel).left().row();
		trackText.add(trackCodeLabel).left();
		trackRow.add(trackText).width(innerW * 0.70f).left();
		trackRow.add(trackButton).width(innerW * 0.28f).height(rowH * 0.9f).right();

		setupPanel.clearChildren();
		setupPanel.pad(pad * 1.0f, pad * 1.6f, pad * 1.0f, pad * 1.6f);
		setupPanel.add(setupHeading).width(innerW).left().padBottom(pad * 0.3f).row();
		setupPanel.add(modeSelector.table).width(innerW).padBottom(pad * 1.35f).row();
		setupPanel.add(circuitSelector.table).width(innerW).padBottom(pad * 1.35f).row();
		setupPanel.add(scenerySelector.table).width(innerW).padBottom(pad * 1.35f).row();
		setupPanel.add(trackRow).width(innerW).row();

		root.clearChildren();
		root.pad(safeTop + pad, safeLeft + pad, safeBottom + pad, safeRight + pad);
		root.add(leftColumn).width(leftW).expandY().center().padRight(usableW * 0.04f);
		root.add(setupPanel).width(panelW).expandY().center();
	}

	public Table getSetupPanel() {
		return setupPanel;
	}

	/** One "< VALUE >" row with a caption above and a tagline below. */
	static final class Selector {
		final Table table = new Table();
		private final Label caption;
		private final Label value;
		private final Label tagline;
		private final TextButton prev;
		private final TextButton next;

		Selector(RempitUiTheme theme, String captionText, final Runnable onPrev, final Runnable onNext) {
			caption = new Label(captionText, theme.mutedStyle);
			value = new Label("", new Label.LabelStyle(theme.font, Color.WHITE));
			value.setAlignment(Align.center);
			tagline = new Label("", theme.mutedStyle);
			tagline.setAlignment(Align.right);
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

		void layout(float width, float rowH, float pad) {
			caption.setFontScale(0.72f);
			tagline.setFontScale(0.74f);
			value.setFontScale(1.0f);
			float arrowW = rowH * 1.15f;
			table.clearChildren();
			// Caption shares the tagline line so four selectors fit on short screens.
			table.add(prev).width(arrowW).height(rowH);
			table.add(value).width(width - arrowW * 2f - pad).height(rowH);
			table.add(next).width(arrowW).height(rowH).row();
			Table info = new Table();
			info.add(caption).width(width * 0.22f).left();
			info.add(tagline).width(width * 0.78f).right();
			table.add(info).colspan(3).width(width);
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
