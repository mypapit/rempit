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

/** Material 3 modal dialog allowing players to choose Auto or a custom numeric track seed. */
public class RempitSeedDialog {
	private final RempitUiTheme theme;
	private final Runnable onApplied;
	private Runnable onClickSound;

	private Stage stage;
	private final Table scrimRoot;
	private final Table card;
	private final Label headingLabel;
	private final Label modeLabel;
	private final TextButton modeToggleButton;
	private final Label seedInputLabel;
	private final TextField seedTextField;
	private final TextButton randomButton;
	private final TextButton defaultButton;
	private final TextButton applyButton;
	private final TextButton cancelButton;

	private final SpringState openSpring = new SpringState();
	private boolean open = false;
	private boolean draftCustomSeed = false;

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
		card.setBackground(theme.panelDrawable);
		card.setTransform(true);

		headingLabel = new Label("Track Seed", theme.headingStyle);
		headingLabel.setAlignment(Align.center);

		modeLabel = new Label("Seed Mode", theme.bodyStyle);
		modeToggleButton = new TextButton("", theme.chipButtonStyle);
		RempitUiTheme.attachMenuButtonSpring(modeToggleButton);
		modeToggleButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				if (onClickSound != null) onClickSound.run();
				draftCustomSeed = !draftCustomSeed;
				refreshDraftLabels();
			}
		});

		seedInputLabel = new Label("Custom Seed #", theme.bodyStyle);
		seedTextField = new TextField("", theme.textFieldStyle);
		seedTextField.setMessageText("1-999999999");
		seedTextField.setMaxLength(9);
		seedTextField.setAlignment(Align.center);
		seedTextField.setTextFieldFilter(new TextField.TextFieldFilter.DigitsOnlyFilter());
		seedTextField.setTextFieldListener(new TextField.TextFieldListener() {
			@Override
			public void keyTyped(TextField textField, char c) {
				if (Character.isDigit(c) && !draftCustomSeed) {
					draftCustomSeed = true;
					refreshDraftLabels();
				}
			}
		});

		randomButton = new TextButton("Random", theme.buttonStyle);
		RempitUiTheme.attachMenuButtonSpring(randomButton);
		randomButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				if (onClickSound != null) onClickSound.run();
				int rand = 100000 + new java.util.Random().nextInt(900000);
				draftCustomSeed = true;
				seedTextField.setText(Integer.toString(rand));
				seedTextField.setCursorPosition(seedTextField.getText().length());
				refreshDraftLabels();
			}
		});

		defaultButton = new TextButton("Default (" + ConfigHelper.DEFAULT_TRACK_SEED + ")", theme.buttonStyle);
		RempitUiTheme.attachMenuButtonSpring(defaultButton);
		defaultButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				if (onClickSound != null) onClickSound.run();
				draftCustomSeed = true;
				seedTextField.setText(Integer.toString(ConfigHelper.DEFAULT_TRACK_SEED));
				seedTextField.setCursorPosition(seedTextField.getText().length());
				refreshDraftLabels();
			}
		});

		applyButton = new TextButton("Apply", theme.primaryButtonStyle);
		RempitUiTheme.attachMenuButtonSpring(applyButton);
		applyButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				if (onClickSound != null) onClickSound.run();
				applyAndClose();
			}
		});

		cancelButton = new TextButton("Cancel", theme.buttonStyle);
		RempitUiTheme.attachMenuButtonSpring(cancelButton);
		cancelButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				if (onClickSound != null) onClickSound.run();
				hide();
			}
		});

		scrimRoot.add(card);
		refreshDraftLabels();
	}

	public void setOnClickSound(Runnable onClickSound) {
		this.onClickSound = onClickSound;
	}

	public void addToStage(Stage stage) {
		this.stage = stage;
		stage.addActor(scrimRoot);
	}

	private void refreshDraftLabels() {
		modeToggleButton.setText(draftCustomSeed ? "Custom Seed" : "Auto (New Each Race)");
		seedTextField.getColor().a = draftCustomSeed ? 1f : 0.65f;
	}

	private int parseFieldSeedOrFallback() {
		String raw = seedTextField.getText() == null ? "" : seedTextField.getText().trim();
		if (raw.isEmpty()) {
			return ConfigHelper.getTrackSeed();
		}
		try {
			long parsed = Long.parseLong(raw);
			if (parsed <= 0L) return ConfigHelper.DEFAULT_TRACK_SEED;
			return (int) Math.min(parsed, 999999999L);
		} catch (NumberFormatException e) {
			return ConfigHelper.getTrackSeed();
		}
	}

	private void applyAndClose() {
		int parsedSeed = parseFieldSeedOrFallback();
		ConfigHelper.setTrackSeed(parsedSeed);
		ConfigHelper.setUseCustomSeed(draftCustomSeed);
		Gdx.app.log("REMPIT_SEED_UI", "applied=" + parsedSeed + " custom=" + draftCustomSeed);
		hide();
		if (onApplied != null) onApplied.run();
	}

	public void show() {
		draftCustomSeed = ConfigHelper.isUseCustomSeed();
		seedTextField.setText(Integer.toString(ConfigHelper.getTrackSeed()));
		seedTextField.setCursorPosition(seedTextField.getText().length());
		refreshDraftLabels();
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
		float cardW = Math.min(width - safeLeft - safeRight - height * 0.08f, Math.max(460f, height * 1.10f));
		float labelW = cardW * 0.40f;
		float optW = cardW * 0.52f;
		float rowH = Math.max(40f, height * 0.088f);
		float pad = Math.max(8f, height * 0.016f);

		headingLabel.setFontScale(1.25f);
		scrimRoot.pad(safeTop + pad, safeLeft + pad, safeBottom + pad, safeRight + pad);

		card.clearChildren();
		card.pad(pad * 1.5f);
		card.add(headingLabel).colspan(2).padBottom(pad * 1.2f).row();

		modeLabel.setAlignment(Align.left);
		card.add(modeLabel).width(labelW).padRight(pad).padBottom(pad).left();
		card.add(modeToggleButton).width(optW).height(rowH).padBottom(pad).right().row();

		seedInputLabel.setAlignment(Align.left);
		card.add(seedInputLabel).width(labelW).padRight(pad).padBottom(pad).left();
		card.add(seedTextField).width(optW).height(rowH * 1.08f).padBottom(pad).right().row();

		float halfW = (cardW - pad * 0.5f) * 0.48f;
		card.add(randomButton).width(halfW).height(rowH).padRight(pad).padBottom(pad * 1.3f).left();
		card.add(defaultButton).width(halfW).height(rowH).padBottom(pad * 1.3f).right().row();

		card.add(cancelButton).width(halfW).height(rowH * 1.1f).padRight(pad).left();
		card.add(applyButton).width(halfW).height(rowH * 1.1f).right().row();
		card.pack();
	}
}
