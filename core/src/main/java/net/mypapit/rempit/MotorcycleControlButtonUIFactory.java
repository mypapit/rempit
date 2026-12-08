/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Touchpad;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;

public class MotorcycleControlButtonUIFactory {
	private static Texture turnLeftBtnTexture;
	private static Texture turnRightBtnTexture;
	private static Texture thottleBtnTexture;
	private static Texture brakeBtnTexture;
	private static Texture joystickBgTexture;

	public static void initResource() {
		turnLeftBtnTexture = new Texture(Gdx.files.internal("data/turnL.png"), false);
		turnRightBtnTexture = new Texture(Gdx.files.internal("data/turnR.png"), false);
		thottleBtnTexture = new Texture(Gdx.files.internal("data/thottle.png"), false);
		brakeBtnTexture = new Texture(Gdx.files.internal("data/brake.png"), false);
		joystickBgTexture = new Texture(Gdx.files.internal("data/joystickBg.png"), false);
	}

	public static void disposeResource() {
		if (turnLeftBtnTexture != null) { turnLeftBtnTexture.dispose(); turnLeftBtnTexture = null; }
		if (turnRightBtnTexture != null) { turnRightBtnTexture.dispose(); turnRightBtnTexture = null; }
		if (thottleBtnTexture != null) { thottleBtnTexture.dispose(); thottleBtnTexture = null; }
		if (brakeBtnTexture != null) { brakeBtnTexture.dispose(); brakeBtnTexture = null; }
		if (joystickBgTexture != null) { joystickBgTexture.dispose(); joystickBgTexture = null; }
	}

	private static class MotorcycleControlButtonBase implements IMotorcycleControlButtonUI {
		private final ImageButton thottleBtn;
		private final ImageButton brakeBtn;

		public MotorcycleControlButtonBase(final MotorcycleUIHelper uiHelper) {
			TextureRegionDrawable thottleBtnTextureDrawable = new TextureRegionDrawable(new TextureRegion(thottleBtnTexture));
			thottleBtn = new ImageButton(thottleBtnTextureDrawable);
			thottleBtn.addListener(new InputListener() {
				@Override
				public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
					uiHelper.setThottlePressed(true);
					return true;
				}

				@Override
				public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
					uiHelper.setThottlePressed(false);
				}
			});
			TextureRegionDrawable brakeBtnTextureDrawable = new TextureRegionDrawable(new TextureRegion(brakeBtnTexture));
			brakeBtn = new ImageButton(brakeBtnTextureDrawable);
			brakeBtn.addListener(new InputListener() {
				@Override
				public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
					uiHelper.setBrakePressed(true);
					return true;
				}

				@Override
				public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
					uiHelper.setBrakePressed(false);
				}
			});
		}

		@Override
		public void addToUI(Stage ui) {
			ui.addActor(thottleBtn);
			ui.addActor(brakeBtn);
		}

		@Override
		public void resize(int width, int height) {
			float safeRight = Gdx.graphics.getSafeInsetRight();
			float safeBottom = Gdx.graphics.getSafeInsetBottom();
			thottleBtn.setBounds(
					width - safeRight - (0.05f + 0.25f) * height,
					safeBottom + (0.05f + 0.25f) * height,
					0.25f * height,
					0.25f * height);
			brakeBtn.setBounds(
					width - safeRight - (0.05f + 0.25f) * height,
					safeBottom + 0.05f * height,
					0.25f * height,
					0.25f * height);
		}

		@Override
		public void update() {
		}
	}

	public static IMotorcycleControlButtonUI createThottleBrakeOnlyControlUI(MotorcycleUIHelper uiHelper) {
		return new MotorcycleControlButtonBase(uiHelper);
	}

	private static class MotorcycleSingleTurningControlButton extends MotorcycleControlButtonBase {
		private final ImageButton turnL1;
		private final ImageButton turnR1;

		public MotorcycleSingleTurningControlButton(final MotorcycleUIHelper uiHelper, final boolean controlCounterSteering) {
			super(uiHelper);

			TextureRegionDrawable counterSteeringLeftBtnTextureDrawable = new TextureRegionDrawable(new TextureRegion(turnLeftBtnTexture));
			turnL1 = new ImageButton(counterSteeringLeftBtnTextureDrawable);
			turnL1.addListener(new InputListener() {
				@Override
				public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
					if (controlCounterSteering)
						uiHelper.setCounterSteerLeftPressed(true);
					else
						uiHelper.setLeanLeftPressed(true);
					return true;
				}

				@Override
				public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
					if (controlCounterSteering)
						uiHelper.setCounterSteerLeftPressed(false);
					else
						uiHelper.setLeanLeftPressed(false);
				}
			});
			TextureRegionDrawable counterSteeringRightBtnTextureDrawable = new TextureRegionDrawable(new TextureRegion(turnRightBtnTexture));
			turnR1 = new ImageButton(counterSteeringRightBtnTextureDrawable);
			turnR1.addListener(new InputListener() {
				@Override
				public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
					if (controlCounterSteering)
						uiHelper.setCounterSteerRightPressed(true);
					else
						uiHelper.setLeanRightPressed(true);
					return true;
				}

				@Override
				public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
					if (controlCounterSteering)
						uiHelper.setCounterSteerRightPressed(false);
					else
						uiHelper.setLeanRightPressed(false);
				}
			});
		}

		@Override
		public void addToUI(Stage ui) {
			super.addToUI(ui);
			ui.addActor(turnL1);
			ui.addActor(turnR1);
		}

		@Override
		public void resize(int width, int height) {
			super.resize(width, height);
			float safeLeft = Gdx.graphics.getSafeInsetLeft();
			float safeBottom = Gdx.graphics.getSafeInsetBottom();
			turnL1.setBounds(
					safeLeft + 0.05f * height,
					safeBottom + 0.05f * height,
					0.25f * height,
					0.25f * height);
			turnR1.setBounds(
					safeLeft + (0.05f + 0.25f) * height,
					safeBottom + 0.05f * height,
					0.25f * height,
					0.25f * height);
		}
	}

	public static IMotorcycleControlButtonUI createCounterSteeringControlUI(MotorcycleUIHelper uiHelper) {
		return new MotorcycleSingleTurningControlButton(uiHelper, true);
	}

	private static class MotorcycleMultiTurningControlButton extends MotorcycleSingleTurningControlButton {
		private final ImageButton turnL2;
		private final ImageButton turnR2;

		public MotorcycleMultiTurningControlButton(final MotorcycleUIHelper uiHelper) {
			super(uiHelper, false);

			TextureRegionDrawable leanLeftBtnTextureDrawable = new TextureRegionDrawable(new TextureRegion(turnLeftBtnTexture));
			turnL2 = new ImageButton(leanLeftBtnTextureDrawable);
			turnL2.addListener(new InputListener() {
				@Override
				public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
					uiHelper.setCounterSteerLeftPressed(true);
					return true;
				}

				@Override
				public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
					uiHelper.setCounterSteerLeftPressed(false);
				}
			});
			TextureRegionDrawable leanRightBtnTextureDrawable = new TextureRegionDrawable(new TextureRegion(turnRightBtnTexture));
			turnR2 = new ImageButton(leanRightBtnTextureDrawable);
			turnR2.addListener(new InputListener() {
				@Override
				public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
					uiHelper.setCounterSteerRightPressed(true);
					return true;
				}

				@Override
				public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
					uiHelper.setCounterSteerRightPressed(false);
				}
			});
		}

		@Override
		public void addToUI(Stage ui) {
			super.addToUI(ui);
			ui.addActor(turnL2);
			ui.addActor(turnR2);
		}

		@Override
		public void resize(int width, int height) {
			super.resize(width, height);
			float safeLeft = Gdx.graphics.getSafeInsetLeft();
			float safeBottom = Gdx.graphics.getSafeInsetBottom();
			turnL2.setBounds(
					safeLeft + 0.05f * height,
					safeBottom + (0.05f + 0.25f) * height,
					0.25f * height,
					0.25f * height);
			turnR2.setBounds(
					safeLeft + (0.05f + 0.25f) * height,
					safeBottom + (0.05f + 0.25f) * height,
					0.25f * height,
					0.25f * height);
		}
	}

	public static IMotorcycleControlButtonUI createCounterSteeringLeaningControlUI(MotorcycleUIHelper uiHelper) {
		return new MotorcycleMultiTurningControlButton(uiHelper);
	}

	public static class MotorcycleJoystickControlButton extends MotorcycleControlButtonBase {
		private final Touchpad joystick;
		private final MotorcycleUIHelper uiHelper;

		public MotorcycleJoystickControlButton(MotorcycleUIHelper uiHelper) {
			super(uiHelper);
			this.uiHelper = uiHelper;

			joystick = new Touchpad(0, new Touchpad.TouchpadStyle(
					new TextureRegionDrawable(new TextureRegion(joystickBgTexture)), null));
		}

		@Override
		public void addToUI(Stage ui) {
			super.addToUI(ui);
			ui.addActor(joystick);
		}

		@Override
		public void resize(int width, int height) {
			super.resize(width, height);
			float safeLeft = Gdx.graphics.getSafeInsetLeft();
			float safeBottom = Gdx.graphics.getSafeInsetBottom();
			joystick.setBounds(
					safeLeft + 0.075f * height,
					safeBottom + 0.075f * height,
					0.4f * height,
					0.4f * height);
		}

		@Override
		public void update() {
			super.update();
			float reading = joystick.getKnobPercentX();
			if (reading < -1) reading = -1;
			if (reading > 1) reading = 1;
			uiHelper.setCounterSteeringJoystickReading(reading);
		}
	}

	public static IMotorcycleControlButtonUI createCounterSteeringJoystickControlUI(MotorcycleUIHelper uiHelper) {
		return new MotorcycleJoystickControlButton(uiHelper);
	}

	/**
	 * Floating stick on the left half (appears where the thumb lands) plus the usual throttle
	 * and brake buttons on the right. The stick's vertical axis also works as throttle/brake.
	 */
	public static class MotorcycleFloatingStickControl extends MotorcycleControlButtonBase {
		private final FloatingStick stick = new FloatingStick();
		private int appliedSensitivity = -1;
		private final MotorcycleUIHelper uiHelper;

		public MotorcycleFloatingStickControl(MotorcycleUIHelper uiHelper) {
			super(uiHelper);
			this.uiHelper = uiHelper;
			stick.setSensitivity(ConfigHelper.getStickSensitivity());
		}

		@Override
		public void addToUI(Stage ui) {
			super.addToUI(ui);
			ui.addActor(stick);
		}

		@Override
		public void resize(int width, int height) {
			super.resize(width, height);
			float safeLeft = Gdx.graphics.getSafeInsetLeft();
			float safeBottom = Gdx.graphics.getSafeInsetBottom();
			// Bottom-left zone, kept below the stunt text band (0.52 h) and clear of the
			// stunt button on the right half.
			stick.layout(safeLeft, safeBottom, width * 0.45f - safeLeft, height * 0.50f - safeBottom,
					height * 0.15f);
		}

		@Override
		public void update() {
			super.update();
			// Pick up a sensitivity change made from the pause menu without restarting.
			int level = ConfigHelper.getStickSensitivity();
			if (level != appliedSensitivity) {
				appliedSensitivity = level;
				stick.setSensitivity(level);
			}
			uiHelper.setCounterSteeringJoystickReading(stick.getSteer());
			uiHelper.setStickPedals(stick.isThrottle(), stick.isBrake());
		}

		public FloatingStick getStick() {
			return stick;
		}
	}

	public static IMotorcycleControlButtonUI createFloatingStickControlUI(MotorcycleUIHelper uiHelper) {
		return new MotorcycleFloatingStickControl(uiHelper);
	}
}
