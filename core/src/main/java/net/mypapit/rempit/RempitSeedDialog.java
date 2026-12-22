/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.util.Locale;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;

import net.mypapit.rempit.RempitUiTheme.SpringState;

/**
 * "Track Code" screen. A track is shown as a name ("Midnight Harimau") with a shareable
 * code ("228-309"). Players either get a new track every race or lock one code in.
 */
public class RempitSeedDialog {
	private final RempitUiTheme theme;
	private final Runnable onApplied;
	private Runnable onClickSound;

	private Stage stage;
	private final Table scrimRoot;
	private final Table card;
	private final Label headingLabel;
	private final Label nameLabel;
	private final Label codeLabel;
	private final TextField codeField;
	private final TextButton shuffleButton;
	private final TextButton classicButton;
	private final TextButton everyRaceChip;
	private final TextButton lockChip;
	private final Label hintLabel;
	private final TextButton applyButton;
	private final TextButton cancelButton;

	private final SpringState openSpring = new SpringState();
	private boolean open = false;
	private boolean draftLocked = false;
	private float innerWidth;

	public RempitSeedDialog(RempitUiTheme theme, final Runnable onApplied) {
		this.theme = theme;
		this.onApplied = onApplied;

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
		card.setBackground(theme.panelHotDrawable);
		card.setTransform(true);

		headingLabel = new Label("TRACK CODE", theme.menuHotStyle);
		headingLabel.setAlignment(Align.center);

		nameLabel = new Label("", theme.menuTitleStyle);
		nameLabel.setAlignment(Align.center);
		codeLabel = new Label("", theme.menuAccentStyle);
		codeLabel.setAlignment(Align.center);

		codeField = new TextField("", theme.textFieldStyle);
		codeField.setMessageText("Type a code");
		codeField.setMaxLength(9);
		codeField.setAlignment(Align.center);
		codeField.setTextFieldFilter(new TextField.TextFieldFilter.DigitsOnlyFilter());
		codeField.setTextFieldListener(new TextField.TextFieldListener() {
			@Override
			public void keyTyped(TextField textField, char c) {
				if (Character.isDigit(c) || c == '\b') {
					draftLocked = true;
				}
				refreshDraft();
			}
		});

		shuffleButton = new TextButton("SHUFFLE", theme.buttonStyle);
		RempitUiTheme.attachMenuButtonSpring(shuffleButton);
		shuffleButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				click();
				setDraftCode(100000 + new java.util.Random().nextInt(900000));
			}
		});

		classicButton = new TextButton("CLASSIC " + RempitSeedCodes.format(ConfigHelper.DEFAULT_TRACK_SEED), theme.buttonStyle);
		RempitUiTheme.attachMenuButtonSpring(classicButton);
		classicButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				click();
				setDraftCode(ConfigHelper.DEFAULT_TRACK_SEED);
			}
		});

		everyRaceChip = new TextButton("NEW TRACK EVERY RACE", theme.chipButtonStyle);
		everyRaceChip.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				click();
				draftLocked = false;
				refreshDraft();
			}
		});
		lockChip = new TextButton("LOCK THIS TRACK", theme.chipButtonStyle);
		lockChip.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				click();
				draftLocked = true;
				refreshDraft();
			}
		});

		hintLabel = new Label("", theme.menuMutedStyle);
		hintLabel.setAlignment(Align.center);
		hintLabel.setWrap(true);

		applyButton = new TextButton("LOCK IN", theme.primaryButtonStyle);
		RempitUiTheme.attachMenuButtonSpring(applyButton);
		applyButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				click();
				applyAndClose();
			}
		});

		cancelButton = new TextButton("BACK", theme.buttonStyle);
		RempitUiTheme.attachMenuButtonSpring(cancelButton);
		cancelButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				click();
				hide();
			}
		});

		scrimRoot.add(card);
	}

	private void click() {
		if (onClickSound != null) onClickSound.run();
	}

	public void setOnClickSound(Runnable onClickSound) {
		this.onClickSound = onClickSound;
	}

	public void addToStage(Stage stage) {
		this.stage = stage;
		stage.addActor(scrimRoot);
	}

	private void setDraftCode(int seed) {
		draftLocked = true;
		codeField.setText(Integer.toString(seed));
		codeField.setCursorPosition(codeField.getText().length());
		refreshDraft();
	}

	private int draftSeed() {
		int parsed = RempitSeedCodes.parse(codeField.getText());
		return parsed > 0 ? parsed : -1;
	}

	private void refreshDraft() {
		int seed = draftSeed();
		if (seed > 0) {
			nameLabel.setText(RempitSeedCodes.name(seed).toUpperCase(Locale.US));
			codeLabel.setText("CODE " + RempitSeedCodes.format(seed));
		} else {
			nameLabel.setText("???");
			codeLabel.setText("Codes are 1 to 9 digits");
		}
		everyRaceChip.setStyle(draftLocked ? theme.chipButtonStyle : theme.chipSelectedStyle);
		lockChip.setStyle(draftLocked ? theme.chipSelectedStyle : theme.chipButtonStyle);
		codeField.getColor().a = draftLocked ? 1f : 0.55f;
		nameLabel.getColor().a = draftLocked ? 1f : 0.55f;
		hintLabel.setText(draftLocked
				? "Same code, same track. Share it so friends can race your line."
				: "You get a fresh track each ride. Lock one to chase a record.");
		applyButton.setText(draftLocked ? "LOCK IN" : "SAVE");
		if (innerWidth > 0f) theme.fit(nameLabel, 24f, innerWidth);
		boolean blocked = draftLocked && seed <= 0;
		applyButton.setDisabled(blocked);
		applyButton.getColor().a = blocked ? 0.45f : 1f;
	}

	private void applyAndClose() {
		int seed = draftSeed();
		if (draftLocked && seed <= 0) return;
		if (seed > 0) ConfigHelper.setTrackSeed(seed);
		ConfigHelper.setUseCustomSeed(draftLocked);
		Gdx.app.log("REMPIT_SEED_UI", "applied=" + seed + " locked=" + draftLocked);
		hide();
		if (onApplied != null) onApplied.run();
	}

	public void show() {
		draftLocked = ConfigHelper.isUseCustomSeed();
		codeField.setText(Integer.toString(ConfigHelper.getTrackSeed()));
		codeField.setCursorPosition(codeField.getText().length());
		refreshDraft();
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
		Gdx.input.setOnscreenKeyboardVisible(false);
		if (stage != null) {
			stage.setKeyboardFocus(null);
		}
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
		float u = theme.resizeMenus(width - safeLeft - safeRight, height - safeTop - safeBottom);
		// Text fields cache the font height, so apply the new scale.
		codeField.setStyle(theme.textFieldStyle);
		float rowH = 46f * u;
		float pad = 8f * u;
		innerWidth = 540f * u;
		float halfW = (innerWidth - pad) * 0.5f;
		float thirdW = (innerWidth - pad * 2f) / 3f;

		theme.size(headingLabel, 20f);
		theme.fit(nameLabel, 24f, innerWidth);
		theme.size(codeLabel, 15f);
		theme.size(hintLabel, 14f);
		theme.fit(everyRaceChip, 15f, halfW);
		theme.fit(lockChip, 15f, halfW);
		theme.fit(shuffleButton, 15f, thirdW);
		theme.fit(classicButton, 15f, thirdW);
		theme.fit(cancelButton, 17f, halfW);
		theme.fit(applyButton, 18f, halfW);
		scrimRoot.pad(safeTop, safeLeft, safeBottom, safeRight);

		Table codeRow = new Table();
		codeRow.add(shuffleButton).width(thirdW).height(rowH).padRight(pad);
		codeRow.add(codeField).width(thirdW).height(rowH).padRight(pad);
		codeRow.add(classicButton).width(thirdW).height(rowH);

		card.clearChildren();
		card.pad(12f * u, 16f * u, 12f * u, 16f * u);
		card.add(headingLabel).colspan(2).padBottom(pad * 0.4f).row();
		card.add(nameLabel).colspan(2).width(innerWidth).row();
		card.add(codeLabel).colspan(2).width(innerWidth).padBottom(pad).row();
		card.add(everyRaceChip).width(halfW).height(rowH).padRight(pad).padBottom(pad);
		card.add(lockChip).width(halfW).height(rowH).padBottom(pad).row();
		card.add(codeRow).colspan(2).padBottom(pad).row();
		card.add(hintLabel).colspan(2).width(innerWidth).padBottom(pad).row();
		card.add(cancelButton).width(halfW).height(rowH).padRight(pad);
		card.add(applyButton).width(halfW).height(rowH).row();
		card.pack();
	}
}
