package net.mypapit.rempit;

import java.util.List;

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

import net.mypapit.rempit.RempitLeaderboardStore.Entry;
import net.mypapit.rempit.RempitUiTheme.SpringState;

/** Material 3 modal Highscore Leaderboard displaying Rank, Name, Marks, Seed, and Bike. */
public class RempitLeaderboardDialog {
	private static final int MAX_VISIBLE_ROWS = 8;

	private final RempitUiTheme theme;
	private Runnable onClickSound;

	private final Table scrimRoot;
	private final Table card;
	private final Label headingLabel;
	private final Table rowsTable;
	private final TextButton doneButton;

	private final SpringState openSpring = new SpringState();
	private boolean open = false;
	private int highlightedRank = -1;
	private int lastWidth = 800;
	private int lastHeight = 480;
	private float lastSafeLeft, lastSafeTop, lastSafeRight, lastSafeBottom;

	public RempitLeaderboardDialog(RempitUiTheme theme) {
		this.theme = theme;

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

		headingLabel = new Label("Highscores", theme.headingStyle);
		headingLabel.setAlignment(Align.center);

		rowsTable = new Table();

		doneButton = new TextButton("Done", theme.primaryButtonStyle);
		RempitUiTheme.attachMenuButtonSpring(doneButton);
		doneButton.addListener(new ClickListener() {
			@Override
			public void clicked(InputEvent event, float x, float y) {
				if (onClickSound != null) onClickSound.run();
				hide();
			}
		});

		scrimRoot.add(card);
	}

	public void setOnClickSound(Runnable onClickSound) {
		this.onClickSound = onClickSound;
	}

	public void addToStage(Stage stage) {
		stage.addActor(scrimRoot);
	}

	public void show(int highlightRank) {
		this.highlightedRank = highlightRank;
		rebuildRows();
		resize(lastWidth, lastHeight, lastSafeLeft, lastSafeTop, lastSafeRight, lastSafeBottom);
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

	private void rebuildRows() {
		rowsTable.clearChildren();
		float cardW = Math.min(lastWidth - lastSafeLeft - lastSafeRight - lastHeight * 0.08f, Math.max(540f, lastHeight * 1.42f));
		float wRank = cardW * 0.08f;
		float wName = cardW * 0.28f;
		float wMarks = cardW * 0.17f;
		float wSeed = cardW * 0.21f;
		float wBike = cardW * 0.26f;
		float rowPad = Math.max(4f, lastHeight * 0.008f);

		addHeaderCell("#", wRank, Align.center, rowPad);
		addHeaderCell("Name", wName, Align.left, rowPad);
		addHeaderCell("Marks", wMarks, Align.right, rowPad);
		addHeaderCell("Seed", wSeed, Align.right, rowPad);
		addHeaderCell("Bike", wBike, Align.right, rowPad);
		rowsTable.row();

		List<Entry> entries = RempitLeaderboardStore.getEntries();
		if (entries.isEmpty()) {
			Label empty = new Label("No highscores yet - finish a ride or save your marks!", theme.accentStyle);
			empty.setAlignment(Align.center);
			rowsTable.add(empty).colspan(5).padTop(rowPad * 3f).padBottom(rowPad * 3f).row();
			return;
		}

		int limit = Math.min(MAX_VISIBLE_ROWS, entries.size());
		for (int i = 0; i < limit; i++) {
			int rank = i + 1;
			Entry e = entries.get(i);
			boolean highlight = (rank == highlightedRank) || (highlightedRank < 0 && rank == 1);
			Label.LabelStyle style = highlight ? theme.titleStyle : theme.bodyStyle;
			addValueCell(Integer.toString(rank), wRank, Align.center, rowPad, style);
			addValueCell(e.name, wName, Align.left, rowPad, style);
			addValueCell(Integer.toString(e.marks), wMarks, Align.right, rowPad, style);
			addValueCell("#" + e.seed, wSeed, Align.right, rowPad, style);
			addValueCell(e.getBikeLabel(), wBike, Align.right, rowPad, style);
			rowsTable.row();
		}
	}

	private void addHeaderCell(String text, float width, int align, float padBottom) {
		Label lbl = new Label(text, theme.accentStyle);
		lbl.setAlignment(align);
		lbl.setFontScale(0.92f);
		rowsTable.add(lbl).width(width).padBottom(padBottom * 1.4f);
	}

	private void addValueCell(String text, float width, int align, float padBottom, Label.LabelStyle style) {
		Label lbl = new Label(text, style);
		lbl.setAlignment(align);
		lbl.setFontScale(0.88f);
		rowsTable.add(lbl).width(width).padBottom(padBottom);
	}

	public void resize(int width, int height, float safeLeft, float safeTop, float safeRight, float safeBottom) {
		this.lastWidth = width;
		this.lastHeight = height;
		this.lastSafeLeft = safeLeft;
		this.lastSafeTop = safeTop;
		this.lastSafeRight = safeRight;
		this.lastSafeBottom = safeBottom;

		float cardW = Math.min(width - safeLeft - safeRight - height * 0.08f, Math.max(540f, height * 1.42f));
		float btnH = Math.max(40f, height * 0.09f);
		float pad = Math.max(7f, height * 0.015f);

		headingLabel.setFontScale(1.22f);
		scrimRoot.pad(safeTop + pad, safeLeft + pad, safeBottom + pad, safeRight + pad);

		rebuildRows();

		card.clearChildren();
		card.pad(pad * 1.35f, pad * 1.6f, pad * 1.35f, pad * 1.6f);
		card.add(headingLabel).padBottom(pad * 1.0f).row();
		card.add(rowsTable).width(cardW).padBottom(pad * 1.1f).row();
		card.add(doneButton).width(Math.min(cardW * 0.45f, 300f)).height(btnH).row();
		card.pack();
	}
}
