/* Rempit! © 2026 Mohammad Hafiz bin Ismail. GPL-3.0. */
package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Peripheral;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.*;
import net.mypapit.rempit.ConfigHelper.MotorcycleControlMode;

/** The controls and tilt pages share the existing modal settings card. */
final class RideControlSettings {
	private final RempitUiTheme theme;
	private final Table card;
	private final Runnable close;
	private final MotorcycleUIHelper sensor = new MotorcycleUIHelper();
	private final boolean inRace;
	private float width, unit, row, gap;
	/** Column that the next option is added to. */
	private Table column;
	private float columnWidth;
	private boolean calibrating;
	private TiltCalibration draft;
	private TiltCalibration.Capture capture;
	private Label status, reading;
	private TextButton apply;
	private int lastReading;

	RideControlSettings(RempitUiTheme theme, Table card, Runnable close, boolean inRace) {
		this.theme = theme;
		this.card = card;
		this.close = close;
		this.inRace = inRace;
	}

	void open(float width) {
		this.width = width;
		unit = width / 600f;
		row = 46f * unit;
		gap = 6f * unit;
		calibrating = false;
		capture = null;
		controls();
	}

	private TextButton button(String title, Runnable action) {
		TextButton b = new TextButton(title, theme.chipButtonStyle);
		theme.size(b.getLabel(), 15f);
		b.pad(0);
		b.addListener(new ClickListener() {
			@Override public void clicked(InputEvent event, float x, float y) { action.run(); }
		});
		return b;
	}

	private void heading(String title) {
		card.clearChildren();
		card.pad(10f * unit, 12f * unit + RempitUiTheme.PANEL_GLOW, 10f * unit, 12f * unit + RempitUiTheme.PANEL_GLOW);
		Label label = new Label(title, theme.menuHotStyle);
		theme.size(label, 20f);
		card.add(label).padBottom(gap).row();
	}

	private Label label(String text, Label.LabelStyle style) {
		Label label = new Label(text, style);
		theme.size(label, 15f);
		return label;
	}

	private void column(float width) {
		column = new Table();
		columnWidth = width;
	}

	private void option(Label label, Actor actor) {
		float labelW = columnWidth * .48f;
		theme.fit(label, 15f, labelW - gap);
		if (actor instanceof TextButton) theme.fit((TextButton)actor, 15f, columnWidth - labelW);
		column.add(label).width(labelW).height(row).padBottom(gap);
		column.add(actor).width(columnWidth - labelW).height(row).padBottom(gap).row();
	}

	private void option(String label, String title, Runnable action) {
		option(new Label(label, theme.menuBodyStyle), button(title, action));
	}

	private Slider slider(float min, float max, float step, float initial) {
		Slider.SliderStyle style = new Slider.SliderStyle();
		TextureRegionDrawable pixel = new TextureRegionDrawable(theme.whiteRegion);
		style.background = pixel.tint(new com.badlogic.gdx.graphics.Color(.22f,.18f,.36f,1));
		style.knobBefore = pixel.tint(RempitUiTheme.NEON_CYAN);
		style.knob = pixel.tint(RempitUiTheme.NEON_YELLOW);
		style.background.setMinHeight(row * .15f);
		style.knobBefore.setMinHeight(row * .15f);
		style.knob.setMinHeight(row * .68f);
		style.knob.setMinWidth(row * .38f);
		Slider s = new Slider(min, max, step, false, style);
		s.setValue(initial);
		return s;
	}

	private void controls() {
		calibrating = false;
		capture = null;
		heading("CONTROLS");
		float columnGap = 14f * unit;
		column((width - columnGap) * .5f);
		Table steering = column;
		MotorcycleControlMode mode = ConfigHelper.getMotorcycleControlMode();
		option(inRace ? "Input (next ride)" : "Steering input", RempitSettingsDialog.controlLabel(mode), () -> {
			MotorcycleControlMode[] modes = MotorcycleControlMode.values();
			ConfigHelper.setMotorcycleControlMode(modes[(mode.ordinal() + 1) % modes.length]);
			controls();
		});
		// Keep the input selector stationary while cycling through the seven modes.
		int emptyRows = 2;
		if (ConfigHelper.usesTilt(mode)) {
			emptyRows = 1;
			if (Gdx.input.isPeripheralAvailable(Peripheral.Accelerometer))
				option("Tilt steering", "Calibrate Tilt", this::calibration);
			else option("Tilt unavailable", "Use Floating Stick", () -> {
				ConfigHelper.setMotorcycleControlMode(MotorcycleControlMode.FloatingStick);
				controls();
			});
		}
		if (mode == MotorcycleControlMode.FloatingStick) {
			emptyRows = 0;
			option("Stick axes", ConfigHelper.stickPedals() ? "Steer + pedals" : "Steering only", () -> {
				ConfigHelper.setStickPedals(!ConfigHelper.stickPedals());
				controls();
			});
			Table stepper = new Table();
			int value = ConfigHelper.getStickSensitivity();
			stepper.add(button("-", () -> { ConfigHelper.setStickSensitivity(value - 1); controls(); })).size(row);
			stepper.add(label(value + " / 10", theme.menuBodyStyle)).expandX();
			stepper.add(button("+", () -> { ConfigHelper.setStickSensitivity(value + 1); controls(); })).size(row);
			option(new Label("Stick sensitivity", theme.menuBodyStyle), stepper);
		}
		if (emptyRows > 0) {
			String tip = ConfigHelper.usesTilt(mode) ? "Centre the phone in your riding position"
					: mode == MotorcycleControlMode.CSButtonLeanButton ? "Top arrows turn, lower arrows lean"
					: mode == MotorcycleControlMode.CombinedJoystick ? "Move the joystick sideways to steer" : "Hold the left or right arrow to steer";
			Label tipLabel = label(tip, theme.menuMutedStyle);
			tipLabel.setWrap(true);
			column.add(tipLabel).colspan(2).width(columnWidth).height(emptyRows*(row+gap)).row();
		}
		option("Layout", ConfigHelper.mirrored() ? "Mirrored" : "Standard", () -> {
			ConfigHelper.saveLayout(!ConfigHelper.mirrored(), ConfigHelper.controlSize());
			controls();
		});
		column(columnWidth);
		Table layout = column;
		Preview preview = new Preview(mode);
		Slider size = slider(80, 120, 5, ConfigHelper.controlSize());
		Label sizeLabel = new Label("Size  " + ConfigHelper.controlSize() + "%", theme.menuBodyStyle);
		size.addListener(new ChangeListener() {
			@Override public void changed(ChangeEvent event, Actor actor) {
				int percent = (int)size.getValue();
				sizeLabel.setText("Size  " + percent + "%");
				preview.setSizePercent(percent);
				if (!size.isDragging()) ConfigHelper.saveLayout(ConfigHelper.mirrored(), percent);
			}
		});
		option(sizeLabel, size);
		option(new Label("Preview", theme.menuMutedStyle), preview);
		option("Vibration", ConfigHelper.vibration() ? "On" : "Off", () -> {
			ConfigHelper.setVibration(!ConfigHelper.vibration());
			ConfigHelper.vibrate(25);
			controls();
		});
		option("First ride", ConfigHelper.seenHints() == 0 ? "Hints ready" : "Replay hints", () -> {
			ConfigHelper.setSeenHints(0);
			controls();
		});
		Table columns = new Table();
		columns.add(steering).padRight(columnGap);
		columns.add(layout);
		card.add(columns).row();
		Table actions = new Table();
		actions.add(button("Reset layout", () -> { ConfigHelper.saveLayout(false, 100); controls(); })).size(columnWidth, row).padRight(columnGap);
		TextButton done = button("DONE", close);
		done.setStyle(theme.primaryButtonStyle);
		done.pad(0);
		theme.size(done.getLabel(), 18f);
		actions.add(done).size(columnWidth, row);
		card.add(actions);
		card.pack();
	}

	private void calibration() {
		calibrating = true;
		draft = ConfigHelper.tilt();
		buildCalibration();
	}

	private void buildCalibration() {
		heading("CALIBRATE TILT");
		column(width);
		status = label("Hold the phone comfortably and tap Centre", theme.menuBodyStyle);
		reading = label("", theme.menuAccentStyle);
		lastReading = Integer.MIN_VALUE;
		card.add(status).padBottom(gap).row();
		Table centre = new Table();
		centre.add(button("Centre", () -> {
			capture = new TiltCalibration.Capture();
			status.setText("Hold steady...");
			apply.setDisabled(true);
		})).size(width*.4f, row).padRight(width*.06f);
		centre.add(reading).size(width*.54f, row);
		card.add(centre).padBottom(gap).row();
		card.add(new Actor() {
			@Override public void draw(Batch batch, float alpha) {
				float x = getX(), y = getY(), w = getWidth(), h = getHeight();
				float mid = x+w/2, half = w*.47f;
				float deadWidth = half * draft.dead / draft.full;
				batch.setColor(.24f,.19f,.38f,alpha);
				batch.draw(theme.whiteRegion, mid-half,y+h*.36f,half*2,h*.28f);
				batch.setColor(RempitUiTheme.NEON_CYAN);
				batch.draw(theme.whiteRegion, mid-deadWidth,y+h*.36f,Math.max(2,deadWidth*2),h*.28f);
				for (int sign = -1; sign <= 1; sign += 2)
					batch.draw(theme.whiteRegion,mid+sign*half-1,y+h*.17f,2,h*.66f);
				batch.setColor(RempitUiTheme.NEON_YELLOW);
				float position = Math.max(-1, Math.min(1, sensor.getDeviceRotation()/draft.full));
				batch.draw(theme.whiteRegion,mid+half*position-h*.06f,y+h*.1f,h*.12f,h*.8f);
				batch.setColor(1,1,1,1);
			}
		}).size(width,row).padBottom(gap).row();
		angleSlider(true);
		angleSlider(false);
		card.add(column).row();
		Table actions = new Table();
		float buttonW = (width - gap * 2f) / 3f;
		actions.add(button("Reset", () -> {
			capture = null;
			draft = TiltCalibration.DEFAULT;
			buildCalibration();
			status.setText("Default angles restored. Apply to save.");
		})).size(buttonW,row).padRight(gap);
		actions.add(button("Cancel", this::controls)).size(buttonW,row).padRight(gap);
		apply = button("Apply", () -> {
			if (capture == null && !apply.isDisabled()) {
				ConfigHelper.saveTilt(draft);
				controls();
			}
		});
		actions.add(apply).size(buttonW,row);
		card.add(actions);
		sensor.setCalibration(draft);
		card.pack();
	}

	private void angleSlider(boolean dead) {
		String title = dead ? "Dead zone  " : "Full lean  ";
		Slider s = slider(dead ? 0 : 12.5f, dead ? 10 : 45, dead ? .5f : 2.5f, dead ? draft.dead : draft.full);
		Label label = new Label(title + s.getValue() + "°", theme.menuBodyStyle);
		s.addListener(new ChangeListener() {
			@Override public void changed(ChangeEvent event, Actor actor) {
				label.setText(title + s.getValue() + "°");
				draft = new TiltCalibration(draft.centre, dead ? s.getValue() : draft.dead, dead ? draft.full : s.getValue());
				sensor.setCalibration(draft);
			}
		});
		option(label, s);
	}

	void update(float dt) {
		if (!calibrating) return;
		sensor.sampleTilt(dt);
		if (capture != null && capture.add(sensor.rawAngle(), dt)) {
			if (capture.stable()) {
				draft = new TiltCalibration(capture.mean(), draft.dead, draft.full);
				sensor.setCalibration(draft);
				status.setText("Centred. Tilt both ways to test.");
			} else status.setText("Hold steady and try Centre again");
			capture = null;
			apply.setDisabled(false);
		}
		int value = Math.round(sensor.tiltSteering() * 100);
		if (lastReading != value) {
			lastReading = value;
			reading.setText(value == 0 ? "Neutral" : (value < 0 ? "Left " : "Right ") + Math.abs(value) + "%");
		}
	}

	private final class Preview extends Actor {
		private final MotorcycleControlMode mode;
		private RideLayout layout;
		private int percent = ConfigHelper.controlSize();
		Preview(MotorcycleControlMode mode) { this.mode = mode; }
		void setSizePercent(int percent) { this.percent = percent; sizeChanged(); }
		@Override protected void sizeChanged() {
			layout = new RideLayout(0,0,getWidth(),getHeight()*2,0,ConfigHelper.mirrored(),percent);
		}
		private void block(Batch batch, Rectangle r) {
			batch.draw(theme.whiteRegion,getX()+r.x,getY()+r.y,r.width,r.height);
		}
		@Override public void draw(Batch batch, float alpha) {
			if (layout == null) return;
			batch.setColor(.12f,.10f,.22f,alpha);
			batch.draw(theme.whiteRegion,getX(),getY(),getWidth(),getHeight());
			batch.setColor(RempitUiTheme.NEON_CYAN);
			if (mode == MotorcycleControlMode.FloatingStick || mode == MotorcycleControlMode.CombinedJoystick
					|| mode == MotorcycleControlMode.CSJoystickLeanDeviceRot) block(batch, layout.joystick);
			else if (mode != MotorcycleControlMode.CombinedDeviceRot) {
				block(batch,layout.left);
				block(batch,layout.right);
				if (mode == MotorcycleControlMode.CSButtonLeanButton) {
					block(batch,layout.upperLeft);
					block(batch,layout.upperRight);
				}
			}
			block(batch,layout.throttle);
			block(batch,layout.brake);
			batch.setColor(RempitUiTheme.NEON_YELLOW);
			block(batch,layout.stunt);
			batch.setColor(1,1,1,1);
		}
	}
}
