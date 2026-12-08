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
	private final Label stickLabel;
	private final Table stickStepper;
	private final TextButton stickMinusButton;
	private final TextButton stickPlusButton;
	private final Label stickValueLabel;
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

		headingLabel = new Label("SETTINGS", theme.hotStyle);
		headingLabel.setAlignment(Align.center);

		rideTimeLabel = new Label("Ride Time", theme.bodyStyle);
		rideTimeButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				RideTime next = ConfigHelper.getRideTime() == RideTime.DAY ? RideTime.NIGHT : RideTime.DAY;
				ConfigHelper.setRideTime(next);
				refreshLabels();
				notifyChanged();
			}
		});

		qualityLabel = new Label("Effects Quality", theme.bodyStyle);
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

		bloomLabel = new Label("Selective Bloom", theme.bodyStyle);
		bloomButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				ConfigHelper.setTurnOnBloomEffect(!ConfigHelper.turnOnBloomEffect());
				refreshLabels();
				notifyChanged();
			}
		});

		blurLabel = new Label("Speed Motion Blur", theme.bodyStyle);
		blurButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				ConfigHelper.setTurnOnMotionBlurEffect(!ConfigHelper.turnOnMotionBlurEffect());
				refreshLabels();
				notifyChanged();
			}
		});

		reducedMotionLabel = new Label("Reduced Motion", theme.bodyStyle);
		reducedMotionButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				ConfigHelper.setReducedMotion(!ConfigHelper.isReducedMotion());
				refreshLabels();
				notifyChanged();
			}
		});

		ghostLabel = new Label("Ghost Bike (Time)", theme.bodyStyle);
		ghostButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				ConfigHelper.setGhostEnabled(!ConfigHelper.isGhostEnabled());
				refreshLabels();
				notifyChanged();
			}
		});

		announcerLabel = new Label("Announcer Voice", theme.bodyStyle);
		announcerButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				ConfigHelper.setAnnouncerEnabled(!ConfigHelper.isAnnouncerEnabled());
				refreshLabels();
				notifyChanged();
			}
		});

		unitsLabel = new Label("Speed Units", theme.bodyStyle);
		unitsButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				ConfigHelper.setImperialUnits(!ConfigHelper.isImperialUnits());
				refreshLabels();
				notifyChanged();
			}
		});

		controlsLabel = new Label("Steering Input", theme.bodyStyle);
		controlsButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				MotorcycleControlMode[] modes = MotorcycleControlMode.values();
				MotorcycleControlMode cur = ConfigHelper.getMotorcycleControlMode();
				ConfigHelper.setMotorcycleControlMode(modes[(cur.ordinal() + 1) % modes.length]);
				refreshLabels();
				notifyChanged();
			}
		});

		stickLabel = new Label("Stick Sensitivity", theme.bodyStyle);
		stickMinusButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				ConfigHelper.setStickSensitivity(ConfigHelper.getStickSensitivity() - 1);
				refreshLabels();
				notifyChanged();
			}
		});
		stickPlusButton = createOptionButton(new Runnable() {
			@Override
			public void run() {
				ConfigHelper.setStickSensitivity(ConfigHelper.getStickSensitivity() + 1);
				refreshLabels();
				notifyChanged();
			}
		});
		stickMinusButton.setText("-");
		stickPlusButton.setText("+");
		stickValueLabel = new Label("", theme.bodyStyle);
		stickValueLabel.setAlignment(Align.center);
		stickStepper = new Table();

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
			blurButton.setText("Off (Reduced Motion)");
		} else {
			blurButton.setText(ConfigHelper.turnOnMotionBlurEffect() ? "On" : "Off");
		}
		reducedMotionButton.setText(ConfigHelper.isReducedMotion() ? "On" : "Off");
		ghostButton.setText(ConfigHelper.isGhostEnabled() ? "On" : "Off");
		announcerButton.setText(ConfigHelper.isAnnouncerEnabled() ? "On" : "Off");
		unitsButton.setText(ConfigHelper.isImperialUnits() ? "Imperial (mph)" : "Metric (km/h)");
		controlsButton.setText(controlLabel(ConfigHelper.getMotorcycleControlMode()));
		int level = ConfigHelper.getStickSensitivity();
		stickValueLabel.setText(level + " / " + ConfigHelper.STICK_SENSITIVITY_MAX);
		boolean stickMode = ConfigHelper.getMotorcycleControlMode() == MotorcycleControlMode.FloatingStick;
		float a = stickMode ? 1f : 0.45f;
		stickLabel.getColor().a = a;
		stickValueLabel.getColor().a = a;
		stickMinusButton.getColor().a = level > ConfigHelper.STICK_SENSITIVITY_MIN ? a : a * 0.5f;
		stickPlusButton.getColor().a = level < ConfigHelper.STICK_SENSITIVITY_MAX ? a : a * 0.5f;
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
		float s = openSpring.step(1f, delta);
		card.setOrigin(Align.center);
		card.setScale(s);
		float a = Math.max(0f, Math.min(1f, (s - 0.84f) / 0.16f));
		Color c = scrimRoot.getColor();
		c.a = ConfigHelper.isReducedMotion() ? 1f : a;
	}

	public void resize(int width, int height, float safeLeft, float safeTop, float safeRight, float safeBottom) {
		float cardW = Math.min(width - safeLeft - safeRight - height * 0.08f, Math.max(460f, height * 1.15f));
		float labelW = cardW * 0.44f;
		float optW = cardW * 0.48f;
		float rowH = Math.max(32f, height * 0.060f);
		float pad = Math.max(6f, height * 0.012f);

		headingLabel.setFontScale(1.25f);
		scrimRoot.pad(safeTop + pad, safeLeft + pad, safeBottom + pad, safeRight + pad);

		card.clearChildren();
		card.pad(pad * 1.5f);
		card.add(headingLabel).colspan(2).padBottom(pad * 1.2f).row();
		addRow(rideTimeLabel, rideTimeButton, labelW, optW, rowH, pad);
		addRow(qualityLabel, qualityButton, labelW, optW, rowH, pad);
		addRow(bloomLabel, bloomButton, labelW, optW, rowH, pad);
		addRow(blurLabel, blurButton, labelW, optW, rowH, pad);
		addRow(reducedMotionLabel, reducedMotionButton, labelW, optW, rowH, pad);
		addRow(ghostLabel, ghostButton, labelW, optW, rowH, pad);
		addRow(unitsLabel, unitsButton, labelW, optW, rowH, pad);
		addRow(announcerLabel, announcerButton, labelW, optW, rowH, pad);
		addRow(controlsLabel, controlsButton, labelW, optW, rowH, pad);
		stickStepper.clearChildren();
		stickStepper.add(stickMinusButton).width(rowH * 1.3f).height(rowH);
		stickStepper.add(stickValueLabel).expandX().fillX();
		stickStepper.add(stickPlusButton).width(rowH * 1.3f).height(rowH);
		stickLabel.setAlignment(Align.left);
		card.add(stickLabel).width(labelW).padRight(pad).padBottom(pad * 1.2f).left();
		card.add(stickStepper).width(optW).height(rowH).padBottom(pad * 1.2f).right().row();
		card.add(doneButton).colspan(2).width(Math.min(cardW * 0.55f, 320f)).height(rowH * 1.15f).padTop(pad * 0.4f).row();
		card.pack();
	}

	private void addRow(Label label, TextButton btn, float labelW, float optW, float rowH, float padBottom) {
		label.setAlignment(Align.left);
		card.add(label).width(labelW).padRight(padBottom).padBottom(padBottom).left();
		card.add(btn).width(optW).height(rowH).padBottom(padBottom).right().row();
	}
}
