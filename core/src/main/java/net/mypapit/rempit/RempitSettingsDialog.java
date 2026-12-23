/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;

import net.mypapit.rempit.ConfigHelper.EffectsQuality;
import net.mypapit.rempit.ConfigHelper.MotorcycleControlMode;
import net.mypapit.rempit.ConfigHelper.RideTime;
import net.mypapit.rempit.RempitUiTheme.SpringState;

/** Material 3 Settings dialog shared by the Title Screen and in-race Pause overlay. */
public class RempitSettingsDialog {
	private final RempitUiTheme theme;
	private final Runnable onChanged;
	private final Runnable onClosed;
	private Runnable onClickSound;

	private final Table scrimRoot;
	private final Table card;
	private final Label headingLabel;

	private final Label rideTimeLabel;
	private final TextButton rideTimeButton;
	private final Label qualityLabel;
	private final TextButton qualityButton;
	private final Label bloomLabel;
	private final TextButton bloomButton;
	private final Label blurLabel;
	private final TextButton blurButton;
	private final Label reducedMotionLabel;
	private final TextButton reducedMotionButton;
	private final Label ghostLabel;
	private final Label announcerLabel;
	private final TextButton announcerButton;
	private final Label unitsLabel;
	private final TextButton unitsButton;
	private final TextButton ghostButton;
	private final Label controlsLabel;
	private final TextButton controlsButton;
	private final RideControlSettings controlPage;
	private boolean showControls;
	private float cardWidth, optionWidth;
	private final TextButton doneButton;

	private final SpringState openSpring = new SpringState();
	private boolean open = false;

	public RempitSettingsDialog(RempitUiTheme theme, final Runnable onChanged, final Runnable onClosed) {
		this.theme = theme;
		this.onChanged = onChanged;
		this.onClosed = onClosed;

		scrimRoot = new Table();
		scrimRoot.setFillParent(true);
		scrimRoot.setBackground(theme.scrimDrawable);
		scrimRoot.setTouchable(Touchable.enabled);
		scrimRoot.addListener(new InputListener() {
			@Override
			public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
				return true;
			}
		});
		scrimRoot.setVisible(false);

		card = new Table();
		card.setBackground(theme.panelDrawable);
		card.setTransform(true);

		headingLabel = new Label("SETTINGS", theme.menuHotStyle);
		headingLabel.setAlignment(Align.center);

		rideTimeLabel = new Label("Ride Time", theme.menuBodyStyle);
		rideTimeButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				if (ConfigHelper.isRideTimeFixed()) return;
				RideTime next = ConfigHelper.getRideTime() == RideTime.DAY ? RideTime.NIGHT : RideTime.DAY;
				ConfigHelper.setRideTime(next);
				refreshLabels();
				notifyChanged();
			}
		});

		qualityLabel = new Label("Effects Quality", theme.menuBodyStyle);
		qualityButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				EffectsQuality[] vals = EffectsQuality.values();
				EffectsQuality cur = ConfigHelper.getEffectsQuality();
				ConfigHelper.setEffectsQuality(vals[(cur.ordinal() + 1) % vals.length]);
				refreshLabels();
				notifyChanged();
			}
		});

		bloomLabel = new Label("Selective Bloom", theme.menuBodyStyle);
		bloomButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				ConfigHelper.setTurnOnBloomEffect(!ConfigHelper.turnOnBloomEffect());
				refreshLabels();
				notifyChanged();
			}
		});

		blurLabel = new Label("Speed Motion Blur", theme.menuBodyStyle);
		blurButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				ConfigHelper.setTurnOnMotionBlurEffect(!ConfigHelper.turnOnMotionBlurEffect());
				refreshLabels();
				notifyChanged();
			}
		});

		reducedMotionLabel = new Label("Reduced Motion", theme.menuBodyStyle);
		reducedMotionButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				ConfigHelper.setReducedMotion(!ConfigHelper.isReducedMotion());
				refreshLabels();
				notifyChanged();
			}
		});

		ghostLabel = new Label("Ghost Bike (Time)", theme.menuBodyStyle);
		ghostButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				ConfigHelper.setGhostEnabled(!ConfigHelper.isGhostEnabled());
				refreshLabels();
				notifyChanged();
			}
		});

		announcerLabel = new Label("Announcer Voice", theme.menuBodyStyle);
		announcerButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				ConfigHelper.setAnnouncerEnabled(!ConfigHelper.isAnnouncerEnabled());
				refreshLabels();
				notifyChanged();
			}
		});

		unitsLabel = new Label("Speed Units", theme.menuBodyStyle);
		unitsButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				ConfigHelper.setImperialUnits(!ConfigHelper.isImperialUnits());
				refreshLabels();
				notifyChanged();
			}
		});

		controlsLabel = new Label("Controls", theme.menuAccentStyle);
		controlPage = new RideControlSettings(theme, card, () -> {
			showControls = false;
			refreshLabels();
			buildMain();
		}, onClosed != null);
		controlsButton = createOptionButton(() -> {
			showControls = true;
			controlPage.open(cardWidth);
		});

		doneButton = new TextButton("DONE", theme.primaryButtonStyle);
		RempitUiTheme.attachMenuButtonSpring(doneButton);
		doneButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				if (onClickSound != null) onClickSound.run();
				hide();
			}
		});

		scrimRoot.add(card);
		refreshLabels();
	}

	public void setOnClickSound(Runnable onClickSound) {
		this.onClickSound = onClickSound;
	}

	private TextButton createOptionButton(final Runnable action) {
		TextButton btn = new TextButton("", theme.chipButtonStyle);
		RempitUiTheme.attachMenuButtonSpring(btn);
		btn.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				if (onClickSound != null) onClickSound.run();
				action.run();
			}
		});
		return btn;
	}

	private void notifyChanged() {
		if (onChanged != null) onChanged.run();
	}

	public void addToStage(Stage stage) {
		stage.addActor(scrimRoot);
	}

	public void refreshLabels() {
		rideTimeButton.setText(ConfigHelper.getRideTime() == RideTime.DAY ? "Daytime" : "Nighttime");
		qualityButton.setText(qualityLabel(ConfigHelper.getEffectsQuality()));
		bloomButton.setText(ConfigHelper.turnOnBloomEffect() ? "On" : "Off");
		if (ConfigHelper.isReducedMotion()) {
			blurButton.setText("Off (reduced)");
		} else {
			blurButton.setText(ConfigHelper.turnOnMotionBlurEffect() ? "On" : "Off");
		}
		reducedMotionButton.setText(ConfigHelper.isReducedMotion() ? "On" : "Off");
		ghostButton.setText(ConfigHelper.isGhostEnabled() ? "On" : "Off");
		announcerButton.setText(ConfigHelper.isAnnouncerEnabled() ? "On" : "Off");
		unitsButton.setText(ConfigHelper.isImperialUnits() ? "Imperial (mph)" : "Metric (km/h)");
		controlsButton.setText(controlLabel(ConfigHelper.getMotorcycleControlMode()));
		if (optionWidth > 0f) fitButtons();
	}

	private static String qualityLabel(EffectsQuality q) {
		switch (q) {
		case LOW:
			return "Low (smoothest)";
		case HIGH:
			return "High (full glow)";
		case MEDIUM:
		default:
			return "Medium";
		}
	}

	/** Player-facing names for the steering schemes. "Pro" schemes add separate counter-steer input. */
	static String controlLabel(MotorcycleControlMode m) {
		switch (m) {
		case CombinedButton:
			return "Touch Buttons";
		case CombinedDeviceRot:
			return "Tilt Phone";
		case CombinedJoystick:
			return "Thumb Joystick";
		case CSButtonLeanButton:
			return "Pro: Buttons";
		case CSButtonLeanDeviceRot:
			return "Pro: Buttons + Tilt";
		case CSJoystickLeanDeviceRot:
			return "Pro: Joystick + Tilt";
		case FloatingStick:
			return "Floating Stick";
		default:
			return m.name();
		}
	}

	public void show() {
		refreshLabels();
		showControls = false;
		buildMain();
		open = true;
		scrimRoot.setVisible(true);
		scrimRoot.toFront();
		if (ConfigHelper.isReducedMotion()) {
			openSpring.snap(1f);
			card.setScale(1f);
			scrimRoot.getColor().a = 1f;
		} else {
			openSpring.snap(0.86f);
			openSpring.velocity = 1.6f;
		}
	}

	public void hide() {
		if (!open) return;
		open = false;
		scrimRoot.setVisible(false);
		if (onClosed != null) onClosed.run();
	}

	public boolean isOpen() {
		return open;
	}

	public void update(float delta) {
		if (!open) return;
		if (showControls) controlPage.update(delta);
		float s = openSpring.step(1f, delta);
		card.setOrigin(Align.center);
		card.setScale(s);
		float a = Math.max(0f, Math.min(1f, (s - 0.84f) / 0.16f));
		Color c = scrimRoot.getColor();
		c.a = ConfigHelper.isReducedMotion() ? 1f : a;
	}

	public void resize(int width, int height, float safeLeft, float safeTop, float safeRight, float safeBottom) {
		float u = theme.resizeMenus(width - safeLeft - safeRight, height - safeTop - safeBottom);
		cardWidth = 600f * u;
		scrimRoot.pad(safeTop, safeLeft, safeBottom, safeRight);
		if (showControls) controlPage.open(cardWidth);
		else buildMain();
	}

	/** Two columns, so every row keeps a full-size touch target on a phone. */
	private void buildMain() {
		float u = cardWidth / 600f;
		float gap = 14f * u;
		float cellW = (cardWidth - gap) * 0.5f;
		float labelW = cellW * 0.48f;
		float rowH = 46f * u;
		float pad = 6f * u;
		optionWidth = cellW - labelW;

		theme.size(headingLabel, 20f);
		card.clearChildren();
		card.pad(10f * u, 12f * u + RempitUiTheme.PANEL_GLOW, 10f * u, 12f * u + RempitUiTheme.PANEL_GLOW);
		card.add(headingLabel).colspan(4).padBottom(pad).row();
		Label[] labels = { rideTimeLabel, qualityLabel, bloomLabel, blurLabel, reducedMotionLabel,
				ghostLabel, unitsLabel, announcerLabel, controlsLabel };
		TextButton[] buttons = { rideTimeButton, qualityButton, bloomButton, blurButton, reducedMotionButton,
				ghostButton, unitsButton, announcerButton, controlsButton };
		for (int i = 0; i < labels.length; i++) {
			boolean left = i % 2 == 0;
			boolean last = i == labels.length - 1;
			labels[i].setAlignment(Align.left);
			theme.fit(labels[i], 15f, labelW - pad);
			card.add(labels[i]).width(labelW).padBottom(last ? 0f : pad);
			card.add(buttons[i]).width(optionWidth).height(rowH).padBottom(last ? 0f : pad).padRight(left ? gap : 0f);
			if (!left) card.row();
		}
		card.add(doneButton).colspan(2).width(cellW).height(rowH).row();
		fitButtons();
		card.pack();
	}

	private void fitButtons() {
		for (TextButton button : new TextButton[] { rideTimeButton, qualityButton, bloomButton, blurButton,
				reducedMotionButton, ghostButton, unitsButton, announcerButton, controlsButton }) {
			theme.fit(button, 15f, optionWidth);
		}
		theme.fit(doneButton, 18f, optionWidth);
	}
}
