/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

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

/** Material 3 dialog shown at race completion or Save Marks & Quit to record player name, marks, and seed. */
public class RempitScoreSubmitDialog {
	public interface Callback {
		void onSaved(int rank);
		void onSkipped();
	}

	private final RempitUiTheme theme;
	private final Callback callback;
	private Runnable onClickSound;

	private Stage stage;
	private final Table scrimRoot;
	private final Table card;
	private final Label headingLabel;
	private final Label scoreLabel;
	private final Label summaryLabel;
	private final Label nameLabel;
	private final TextField nameTextField;
	private final TextButton saveButton;
	private final TextButton skipButton;

	private final SpringState openSpring = new SpringState();
	private boolean open = false;
	private RempitLeaderboardStore.Entry pending;

	public RempitScoreSubmitDialog(RempitUiTheme theme, final Callback callback) {
		this.theme = theme;
		this.callback = callback;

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

		headingLabel = new Label("SAVE HIGHSCORE", theme.menuHotStyle);
		headingLabel.setAlignment(Align.center);

		scoreLabel = new Label("", theme.heroStyle);
		scoreLabel.setAlignment(Align.center);
		summaryLabel = new Label("", theme.menuAccentStyle);
		summaryLabel.setAlignment(Align.center);

		nameLabel = new Label("RIDER NAME", theme.menuMutedStyle);
		nameTextField = new TextField("", theme.textFieldStyle);
		nameTextField.setMessageText("Rider");
		nameTextField.setMaxLength(14);
		nameTextField.setAlignment(Align.center);
		nameTextField.setTextFieldFilter(new TextField.TextFieldFilter() {
			@Override
			public boolean acceptChar(TextField textField, char c) {
				return c != '|' && c != '\r' && c != '\n' && !Character.isISOControl(c);
			}
		});

		saveButton = new TextButton("SAVE SCORE", theme.primaryButtonStyle);
		RempitUiTheme.attachMenuButtonSpring(saveButton);
		saveButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				if (onClickSound != null) onClickSound.run();
				String name = RempitLeaderboardStore.sanitizeName(nameTextField.getText());
				RempitLeaderboardStore.Entry e = pending;
				RempitLeaderboardStore.Entry named = new RempitLeaderboardStore.Entry(
						name, e.marks, e.seed, e.bike, e.mode, e.circuit, e.timeMs);
				int rank = RempitLeaderboardStore.addEntry(named);
				Gdx.app.log("REMPIT_SCORE_SAVED", "rank=" + rank + " mode=" + e.mode + " circuit=" + e.circuit
						+ " marks=" + e.marks + " time_ms=" + e.timeMs + " seed=" + e.seed + " bike=" + e.bike);
				hide();
				if (callback != null) callback.onSaved(rank);
			}
		});

		skipButton = new TextButton("SKIP", theme.buttonStyle);
		RempitUiTheme.attachMenuButtonSpring(skipButton);
		skipButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				if (onClickSound != null) onClickSound.run();
				hide();
				if (callback != null) callback.onSkipped();
			}
		});

		scrimRoot.add(card);
	}

	public void setOnClickSound(Runnable onClickSound) {
		this.onClickSound = onClickSound;
	}

	public void addToStage(Stage stage) {
		this.stage = stage;
		stage.addActor(scrimRoot);
	}

	/** Shows the dialog for a finished or quit run. The entry's name is replaced by the typed name. */
	public void show(String heading, RempitLeaderboardStore.Entry run) {
		this.pending = run;

		headingLabel.setText((heading != null ? heading : "Save Highscore").toUpperCase(java.util.Locale.US));
		String score = run.mode != ConfigHelper.GameMode.STUNTS
				? (run.timeMs > 0 ? RempitLeaderboardStore.formatTime(run.timeMs) : "DNF")
				: run.marks + " MARKS";
		scoreLabel.setText(score);
		summaryLabel.setText(run.mode.displayName + "  \u00b7  " + run.circuit.displayName + "  \u00b7  " + run.bike.displayName
				+ "\n" + RempitSeedCodes.name(run.seed) + "  " + RempitSeedCodes.format(run.seed));
		nameTextField.setText(RempitLeaderboardStore.getLastPlayerName());
		nameTextField.setCursorPosition(nameTextField.getText().length());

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
		nameTextField.setStyle(theme.textFieldStyle);
		float cardW = 480f * u;
		float labelW = cardW * 0.32f;
		float rowH = 48f * u;
		float pad = 8f * u;
		float halfW = (cardW - pad) * 0.5f;

		theme.size(headingLabel, 20f);
		scoreLabel.setFontScale(50f * u / (theme.heroFont.getLineHeight() / theme.heroFont.getScaleY()));
		theme.size(summaryLabel, 15f);
		theme.size(nameLabel, 15f);
		theme.fit(skipButton, 17f, halfW);
		theme.fit(saveButton, 18f, halfW);
		scrimRoot.pad(safeTop, safeLeft, safeBottom, safeRight);

		card.clearChildren();
		card.pad(12f * u, 16f * u, 12f * u, 16f * u);
		card.add(headingLabel).colspan(2).row();
		card.add(scoreLabel).colspan(2).row();
		card.add(summaryLabel).colspan(2).padBottom(pad * 1.4f).row();

		Table nameRow = new Table();
		nameRow.add(nameLabel).width(labelW);
		nameRow.add(nameTextField).width(cardW - labelW).height(rowH);
		card.add(nameRow).colspan(2).padBottom(pad * 1.4f).row();

		card.add(skipButton).width(halfW).height(rowH).padRight(pad);
		card.add(saveButton).width(halfW).height(rowH).row();
		card.pack();
	}
}
