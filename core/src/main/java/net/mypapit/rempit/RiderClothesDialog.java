/* Rempit! © 2026 Mohammad Hafiz bin Ismail. GPL-3.0. */
package net.mypapit.rempit;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;

import net.mypapit.rempit.RempitUiTheme.SpringState;
import net.mypapit.rempit.RiderOutfit.Dye;
import net.mypapit.rempit.RiderOutfit.Garment;

/** Picks the colour of each garment, with the rider turning beside it. Every tap is saved. */
final class RiderClothesDialog {
	private static final int SWATCHES_PER_ROW = 5;
	/** Degrees per second. */
	private static final float TURN_SPEED = 24f;

	private final RempitUiTheme theme;
	private final RiderPreview preview = new RiderPreview();
	private final Image previewImage = new Image();
	private final Table scrimRoot = new Table();
	private final Table card = new Table();
	private final Label heading;
	private final Label choice;
	private final Label hint;
	private final TextButton[] tabs = new TextButton[Garment.values().length];
	private final Swatch[] swatches = new Swatch[Dye.values().length];
	private final TextButton originalButton;
	private final TextButton doneButton;
	private final SpringState openSpring = new SpringState();

	private Runnable onClickSound;
	private RiderOutfit outfit = RiderOutfit.STOCK;
	private Garment garment = Garment.SHIRT;
	private boolean open, dragging;
	private float unit = 1f, choiceWidth;

	RiderClothesDialog(RempitUiTheme theme) {
		this.theme = theme;
		scrimRoot.setFillParent(true);
		scrimRoot.setBackground(theme.scrimDrawable);
		scrimRoot.setTouchable(Touchable.enabled);
		scrimRoot.addListener(new InputListener() {
			@Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) { return true; }
		});
		scrimRoot.setVisible(false);
		card.setBackground(theme.panelDrawable);
		card.setTransform(true);

		heading = new Label("RIDER CLOTHES", theme.menuHotStyle);
		choice = new Label("", theme.menuAccentStyle);
		choice.setAlignment(Align.center);
		hint = new Label("Drag to turn", theme.menuMutedStyle);
		hint.setAlignment(Align.center);
		for (Garment g : Garment.values()) {
			tabs[g.ordinal()] = button(g.displayName, theme.chipButtonStyle, () -> {
				garment = g;
				refresh();
			});
		}
		for (Dye d : Dye.values()) {
			swatches[d.ordinal()] = new Swatch(d.color);
			onClick(swatches[d.ordinal()], () -> wear(outfit.with(garment, d)));
		}
		originalButton = button("ORIGINAL", theme.buttonStyle, () -> wear(RiderOutfit.STOCK));
		doneButton = button("DONE", theme.primaryButtonStyle, this::hide);
		previewImage.addListener(new InputListener() {
			private float lastX;

			@Override public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
				if (pointer != 0) return false;
				lastX = x;
				return dragging = true;
			}

			@Override public void touchDragged(InputEvent event, float x, float y, int pointer) {
				preview.turn((lastX - x) * 180f / Math.max(1f, previewImage.getWidth()));
				lastX = x;
			}

			@Override public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
				dragging = false;
			}
		});
		scrimRoot.add(card);
	}

	private TextButton button(String text, TextButton.TextButtonStyle style, Runnable action) {
		TextButton b = new TextButton(text, style);
		RempitUiTheme.attachMenuButtonSpring(b);
		onClick(b, action);
		return b;
	}

	private void onClick(Button button, Runnable action) {
		button.addListener(new ClickListener() {
			@Override public void clicked(InputEvent event, float x, float y) {
				if (onClickSound != null) onClickSound.run();
				action.run();
			}
		});
	}

	void setOnClickSound(Runnable onClickSound) {
		this.onClickSound = onClickSound;
	}

	void addToStage(Stage stage) {
		stage.addActor(scrimRoot);
	}

	private void wear(RiderOutfit outfit) {
		this.outfit = outfit;
		ConfigHelper.setRiderOutfit(outfit);
		refresh();
	}

	private void refresh() {
		for (Garment g : Garment.values()) {
			tabs[g.ordinal()].setStyle(g == garment ? theme.chipSelectedStyle : theme.chipButtonStyle);
		}
		Dye worn = outfit.get(garment);
		for (Dye d : Dye.values()) swatches[d.ordinal()].selected = d == worn;
		choice.setText(garment.displayName + ": " + worn.displayName);
		if (choiceWidth > 0f) theme.fit(choice, 15f, choiceWidth);
	}

	void show() {
		outfit = ConfigHelper.getRiderOutfit();
		preview.reset();
		dragging = false;
		refresh();
		open = true;
		scrimRoot.setVisible(true);
		scrimRoot.toFront();
		if (ConfigHelper.isReducedMotion()) {
			openSpring.snap(1f);
		} else {
			openSpring.snap(0.86f);
			openSpring.velocity = 1.6f;
		}
		update(0f);
	}

	void hide() {
		open = false;
		scrimRoot.setVisible(false);
	}

	boolean isOpen() {
		return open;
	}

	void update(float delta) {
		if (!open) return;
		float s = openSpring.step(1f, delta);
		card.setOrigin(Align.center);
		card.setScale(s);
		scrimRoot.getColor().a = ConfigHelper.isReducedMotion() ? 1f : Math.max(0f, Math.min(1f, (s - 0.84f) / 0.16f));
	}

	/** Call before the stage draws. */
	void renderPreview(ShaderProgram shader, float delta) {
		if (!open) return;
		if (!dragging && !ConfigHelper.isReducedMotion()) preview.turn(TURN_SPEED * delta);
		preview.render(shader, outfit, ConfigHelper.getBikeClass());
	}

	void resize(int width, int height, float safeLeft, float safeTop, float safeRight, float safeBottom) {
		float u = unit = theme.resizeMenus(width - safeLeft - safeRight, height - safeTop - safeBottom);
		float gap = 6f * u;
		float touch = RempitUiTheme.TOUCH * u;
		float previewW = 230f * u, previewH = 236f * u;
		float right = 330f * u;
		float half = (right - gap) * 0.5f;
		float swatchW = (right - gap * (SWATCHES_PER_ROW - 1)) / SWATCHES_PER_ROW;
		choiceWidth = right;

		preview.resize(Math.round(previewW), Math.round(previewH));
		previewImage.setDrawable(new TextureRegionDrawable(preview.region));

		theme.size(heading, 20f);
		theme.size(hint, 12f);
		for (TextButton tab : tabs) theme.fit(tab, 15f, half);
		theme.fit(originalButton, 15f, half);
		theme.fit(doneButton, 18f, half);

		Table left = new Table();
		left.add(previewImage).size(previewW, previewH).row();
		left.add(hint).padTop(2f * u);

		Table picker = new Table();
		for (int i = 0; i < tabs.length; i++) {
			boolean last = i % 2 == 1;
			picker.add(tabs[i]).size(half, touch).padRight(last ? 0 : gap).padBottom(gap);
			if (last) picker.row();
		}
		picker.add(choice).colspan(2).width(right).padBottom(gap).row();
		Table grid = new Table();
		for (int i = 0; i < swatches.length; i++) {
			boolean last = i % SWATCHES_PER_ROW == SWATCHES_PER_ROW - 1;
			grid.add(swatches[i]).size(swatchW, touch).padRight(last ? 0 : gap).padBottom(gap);
			if (last) grid.row();
		}
		picker.add(grid).colspan(2).padBottom(gap).row();
		picker.add(originalButton).size(half, touch).padRight(gap);
		picker.add(doneButton).size(half, touch);

		float side = 12f * u + RempitUiTheme.PANEL_GLOW;
		card.clearChildren();
		card.pad(8f * u, side, 8f * u, side);
		card.add(heading).colspan(2).padBottom(gap).row();
		card.add(left).padRight(2f * gap);
		card.add(picker);
		card.pack();
		scrimRoot.pad(safeTop, safeLeft, safeBottom, safeRight);
		refresh();
	}

	void dispose() {
		preview.dispose();
	}

	/** One colour. The worn one has a white frame. */
	private final class Swatch extends Button {
		private final Color dye;
		private boolean selected;

		Swatch(Color dye) {
			super(new ButtonStyle());
			this.dye = dye;
		}

		@Override public void draw(Batch batch, float parentAlpha) {
			float a = parentAlpha * getColor().a;
			if (selected) block(batch, Color.WHITE, 0f, a);
			else block(batch, FRAME, 3f * unit, a);
			if (selected) block(batch, GROUND, 2.5f * unit, a);
			block(batch, dye, (selected ? 5f : 4f) * unit, a);
			batch.setColor(Color.WHITE);
		}

		private void block(Batch batch, Color c, float inset, float alpha) {
			batch.setColor(c.r, c.g, c.b, alpha);
			batch.draw(theme.whiteRegion, getX() + inset, getY() + inset, getWidth() - 2f * inset, getHeight() - 2f * inset);
		}
	}

	private static final Color FRAME = new Color(.42f, .38f, .60f, 1f);
	private static final Color GROUND = new Color(.09f, .08f, .19f, 1f);
}
