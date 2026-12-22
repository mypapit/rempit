/* Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com). GPL-3.0. */
package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.*;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Touchpad;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import net.mypapit.rempit.ConfigHelper.MotorcycleControlMode;

public class MotorcycleControlButtonUIFactory {
	private static Texture joystickBgTexture;

	public static void initResource() {
		joystickBgTexture = new Texture(Gdx.files.internal("data/joystickBg.png"), false);
	}

	public static void disposeResource() {
		if (joystickBgTexture != null) joystickBgTexture.dispose();
		joystickBgTexture = null;
	}

	static IMotorcycleControlButtonUI create(MotorcycleControlMode mode, MotorcycleUIHelper input, RempitUiTheme theme) {
		return new Controls(mode, input, theme);
	}

	private interface Press { void set(boolean down); }

	private static class Controls implements IMotorcycleControlButtonUI {
		private final MotorcycleUIHelper input;
		private final RempitUiTheme theme;
		private final TextButton gas, brake;
		private TextButton left, right, upperLeft, upperRight;
		private Touchpad pad;
		private FloatingStick stick;

		Controls(MotorcycleControlMode mode, MotorcycleUIHelper input, RempitUiTheme theme) {
			this.input = input;
			this.theme = theme;
			gas = button("GAS", input::setThottlePressed);
			brake = button("BRAKE", input::setBrakePressed);
			switch (mode) {
			case CombinedDeviceRot:
				break;
			case FloatingStick:
				stick = new FloatingStick();
				break;
			case CombinedJoystick:
			case CSJoystickLeanDeviceRot:
				pad = new Touchpad(0, new Touchpad.TouchpadStyle(new TextureRegionDrawable(joystickBgTexture),
						new TextureRegionDrawable(theme.whiteRegion).tint(RempitUiTheme.NEON_CYAN)));
				break;
			case CSButtonLeanButton:
				left = button("< LEAN", input::setLeanLeftPressed);
				right = button("LEAN >", input::setLeanRightPressed);
				upperLeft = button("< TURN", input::setCounterSteerLeftPressed);
				upperRight = button("TURN >", input::setCounterSteerRightPressed);
				break;
			default:
				left = button("<", input::setCounterSteerLeftPressed);
				right = button(">", input::setCounterSteerRightPressed);
			}
		}

		private TextButton button(String label, Press action) {
			TextButton.TextButtonStyle style = new TextButton.TextButtonStyle(theme.hudButtonStyle);
			style.checked = style.down;
			style.checkedFontColor = RempitUiTheme.NEON_YELLOW;
			TextButton button = new TextButton(label, style) {
				@Override public void toggle() {} // Held state comes from the input counters.
			};
			button.pad(0);
			button.addListener(new InputListener() {
				@Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int mouseButton) {
					action.set(true);
					ConfigHelper.vibrate(12);
					return true;
				}
				@Override public void touchUp(InputEvent event, float x, float y, int pointer, int mouseButton) {
					action.set(false);
				}
			});
			return button;
		}

		@Override public void addToUI(Stage stage) {
			for (Actor actor : new Actor[]{gas, brake, left, right, upperLeft, upperRight, pad, stick})
				if (actor != null) stage.addActor(actor);
		}

		private void place(TextButton button, Rectangle rect) {
			if (button == null) return;
			button.setBounds(rect.x, rect.y, rect.width, rect.height);
			button.getLabel().setFontScale(rect.height * (button.getText().length() == 1 ? .48f : .205f) / 26f);
			button.getColor().a = .84f;
		}

		@Override public void resize(RideLayout l) {
			place(gas, l.throttle);
			place(brake, l.brake);
			place(left, l.left);
			place(right, l.right);
			place(upperLeft, l.upperLeft);
			place(upperRight, l.upperRight);
			if (pad != null) {
				Rectangle r = l.joystick;
				pad.getStyle().knob.setMinWidth(r.width * .18f);
				pad.getStyle().knob.setMinHeight(r.width * .18f);
				pad.setBounds(r.x, r.y, r.width, r.height);
			}
			if (stick != null) {
				Rectangle z = l.zone;
				stick.setPedalsEnabled(ConfigHelper.stickPedals());
				stick.setSensitivity(ConfigHelper.getStickSensitivity());
				stick.layout(z.x, z.y, z.width, z.height, l.radius, l.mirrored);
			}
		}

		@Override public void update() {
			if (pad != null) input.setCounterSteeringJoystickReading(pad.getKnobPercentX());
			if (stick != null) {
				input.setCounterSteeringJoystickReading(stick.getSteer());
				input.setStickPedals(stick.isThrottle(), stick.isBrake());
			}
			boolean stopping = input.isBrakePressed() || input.isStickBrake();
			gas.setChecked(!stopping && (input.isThottlePressed() || input.isStickThrottle()));
			brake.setChecked(stopping);
			if (left != null) {
				left.setChecked(upperLeft == null ? input.isCounterSteerLeftPressed() : input.isLeanLeftPressed());
				right.setChecked(upperRight == null ? input.isCounterSteerRightPressed() : input.isLeanRightPressed());
			}
			if (upperLeft != null) {
				upperLeft.setChecked(input.isCounterSteerLeftPressed());
				upperRight.setChecked(input.isCounterSteerRightPressed());
			}
		}
	}
}
