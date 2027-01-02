/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.util.List;
import java.util.Locale;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;

import net.mypapit.rempit.ConfigHelper.BikeClass;
import net.mypapit.rempit.ConfigHelper.GameMode;
import net.mypapit.rempit.ConfigHelper.OutlawLevel;
import net.mypapit.rempit.RempitLeaderboardStore.Entry;
import net.mypapit.rempit.RempitUiTheme.SpringState;
import net.mypapit.rempit.track.CircuitPreset;

/**
 * Arcade highscore board. Selectors filter by mode, circuit and bike; rows scroll and each has a RACE
 * button that loads that exact track, circuit, mode and bike.
 */
public class RempitLeaderboardDialog {
	public interface RaceListener {
		void onRaceTrack(Entry entry);
	}

	private final RempitUiTheme theme;
	private Runnable onClickSound;
	private RaceListener raceListener;

	private final Table scrimRoot;
	private final Table card;
	private final Label headingLabel;
	private final RempitTitleMenu.Selector modeFilter;
	private final RempitTitleMenu.Selector circuitFilter;
	private final RempitTitleMenu.Selector bikeFilter;
	private final Table headerTable;
	private final Table rowsTable;
	private final ScrollPane rowsPane;
	private final TextButton doneButton;

	private final SpringState openSpring = new SpringState();
	private boolean open = false;
	private int highlightedRank = -1;
	private int lastWidth = 800;
	private int lastHeight = 480;
	private float lastSafeLeft, lastSafeTop, lastSafeRight, lastSafeBottom;

	private GameMode filterMode = GameMode.STUNTS;
	private OutlawLevel filterLevel = OutlawLevel.NORMAL;
	private CircuitPreset filterCircuit = CircuitPreset.CLASSIC;
	/** Null shows all bikes merged. */
	private BikeClass filterBike = null;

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

		headingLabel = new Label("HIGHSCORES", theme.menuHotStyle);
		headingLabel.setAlignment(Align.center);

		modeFilter = filter("MODE", dir -> {
			// The modes in enum order, with Outlaw last and once for each level.
			GameMode[] modes = GameMode.values();
			OutlawLevel[] levels = OutlawLevel.values();
			int outlaw = GameMode.OUTLAW.ordinal();
			int now = filterMode == GameMode.OUTLAW ? outlaw + filterLevel.ordinal() : filterMode.ordinal();
			int next = Math.floorMod(now + dir, outlaw + levels.length);
			filterMode = modes[Math.min(next, outlaw)];
			if (next >= outlaw) filterLevel = levels[next - outlaw];
		});
		circuitFilter = filter("CIRCUIT", dir -> {
			CircuitPreset[] all = CircuitPreset.values();
			filterCircuit = all[Math.floorMod(filterCircuit.ordinal() + dir, all.length)];
		});
		bikeFilter = filter("BIKE", dir -> {
			// All bikes, then each bike in enum order.
			BikeClass[] all = BikeClass.values();
			int next = Math.floorMod((filterBike == null ? 0 : filterBike.ordinal() + 1) + dir, all.length + 1);
			filterBike = next == 0 ? null : all[next - 1];
		});
		headerTable = new Table();
		rowsTable = new Table();
		rowsTable.top();
		rowsPane = new ScrollPane(rowsTable);
		rowsPane.setScrollingDisabled(true, false);
		rowsPane.setOverscroll(false, false);

		doneButton = new TextButton("BACK", theme.buttonStyle);
		RempitUiTheme.attachMenuButtonSpring(doneButton);
		doneButton.addListener(new ClickListener() {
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

	public void setRaceListener(RaceListener raceListener) {
		this.raceListener = raceListener;
	}

	public void addToStage(Stage stage) {
		stage.addActor(scrimRoot);
	}

	/** Opens on the current race setup; highlightRank marks a just-saved run (1-based) or -1. */
	public void show(int highlightRank) {
		this.highlightedRank = highlightRank;
		filterMode = ConfigHelper.getGameMode();
		filterLevel = ConfigHelper.getOutlawLevel();
		filterCircuit = ConfigHelper.getCircuit();
		filterBike = highlightRank > 0 ? ConfigHelper.getBikeClass() : null;
		rebuild();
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

	private interface Cycle {
		void by(int dir);
	}

	private RempitTitleMenu.Selector filter(String caption, Cycle cycle) {
		return new RempitTitleMenu.Selector(theme, caption, () -> changeFilter(cycle, -1), () -> changeFilter(cycle, 1));
	}

	private void changeFilter(Cycle cycle, int dir) {
		click();
		highlightedRank = -1;
		cycle.by(dir);
		rebuild();
	}

	private void rebuildRows(float u, float cardW) {
		headerTable.clearChildren();
		rowsTable.clearChildren();
		float[] widths = { 0.05f, 0.21f, 0.19f, 0.24f, 0.18f, 0.13f };
		for (int i = 0; i < widths.length; i++) widths[i] *= cardW;
		boolean time = filterMode == GameMode.TIME;
		boolean outlaw = filterMode == GameMode.OUTLAW;

		String[] headers = { "#", "RIDER", outlaw ? "POS / TIME" : time ? "TIME" : "MARKS", "TRACK", "BIKE", "" };
		for (int i = 0; i < headers.length; i++) {
			cell(headerTable, headers[i], widths[i], 13f, theme.menuAccentStyle);
		}

		List<Entry> entries = RempitLeaderboardStore.query(filterMode, filterLevel, filterCircuit, filterBike, null);
		if (entries.isEmpty()) {
			Label empty = new Label(outlaw ? "Finish an " + ConfigHelper.modeLabel(filterMode, filterLevel) + " race to set the first record!" : time
					? "No times yet. Finish a Time Attack run to set the first record!"
					: "No marks yet. Pull some stunts and set the first record!", theme.menuAccentStyle);
			empty.setAlignment(Align.center);
			empty.setWrap(true);
			theme.size(empty, 16f);
			rowsTable.add(empty).width(cardW * 0.8f).padTop(50f * u);
			return;
		}

		float rowH = RempitUiTheme.TOUCH * u;
		for (int i = 0; i < entries.size(); i++) {
			int rank = i + 1;
			final Entry e = entries.get(i);
			boolean highlight = rank == highlightedRank;
			Label.LabelStyle style = highlight ? theme.menuTitleStyle : (rank == 1 ? theme.menuHotStyle : theme.menuBodyStyle);
			String score = outlaw ? e.marks + " / " + RempitLeaderboardStore.formatTime(e.timeMs)
					: time ? RempitLeaderboardStore.formatTime(e.timeMs) : Integer.toString(e.marks);
			cell(rowsTable, Integer.toString(rank), widths[0], 15f, style);
			cell(rowsTable, e.name, widths[1], 15f, style);
			cell(rowsTable, score, widths[2], 15f, style);
			cell(rowsTable, RempitSeedCodes.name(e.seed) + "\n" + RempitSeedCodes.format(e.seed), widths[3], 13f,
					theme.menuMutedStyle);
			cell(rowsTable, e.bike.displayName, widths[4], 13f, theme.menuMutedStyle);
			TextButton race = new TextButton("RACE", theme.chipButtonStyle);
			theme.fit(race, 15f, widths[5]);
			race.addListener(new ClickListener() {
				@Override
				public void clicked(InputEvent event, float x, float y) {
					click();
					if (raceListener != null) {
						hide();
						raceListener.onRaceTrack(e);
					}
				}
			});
			rowsTable.add(race).width(widths[5]).height(rowH).padBottom(4f * u).row();
		}
	}

	private void cell(Table table, String text, float width, float size, Label.LabelStyle style) {
		Label label = new Label(text, style);
		label.setAlignment(Align.left);
		theme.fit(label, size, width * 0.95f);
		label.setEllipsis(true);
		table.add(label).width(width);
	}

	private void rebuild() {
		resize(lastWidth, lastHeight, lastSafeLeft, lastSafeTop, lastSafeRight, lastSafeBottom);
	}

	public void resize(int width, int height, float safeLeft, float safeTop, float safeRight, float safeBottom) {
		this.lastWidth = width;
		this.lastHeight = height;
		this.lastSafeLeft = safeLeft;
		this.lastSafeTop = safeTop;
		this.lastSafeRight = safeRight;
		this.lastSafeBottom = safeBottom;

		float u = theme.resizeMenus(width - safeLeft - safeRight, height - safeTop - safeBottom);
		float cardW = 600f * u;
		float touch = RempitUiTheme.TOUCH * u;
		float pad = 6f * u;
		scrimRoot.pad(safeTop, safeLeft, safeBottom, safeRight);

		modeFilter.setValue(ConfigHelper.modeLabel(filterMode, filterLevel).toUpperCase(Locale.US), "", RempitTitleMenu.colorFor(filterMode));
		circuitFilter.setValue(filterCircuit.displayName.toUpperCase(Locale.US), "",
				RempitTitleMenu.colorFor(filterCircuit));
		bikeFilter.setValue(filterBike == null ? "ALL BIKES" : filterBike.displayName.toUpperCase(Locale.US), "",
				filterBike == null ? Color.WHITE : RempitTitleMenu.colorFor(filterBike));
		Table filters = new Table();
		float filterW = (cardW - 2f * pad) / 3f;
		RempitTitleMenu.Selector[] selectors = { modeFilter, circuitFilter, bikeFilter };
		for (int i = 0; i < selectors.length; i++) {
			selectors[i].layoutCompact(theme, filterW, touch, 42f * u);
			filters.add(selectors[i].table).width(filterW).padRight(i < selectors.length - 1 ? pad : 0f);
		}

		rebuildRows(u, cardW);

		theme.size(headingLabel, 20f);
		theme.fit(doneButton, 16f, 120f * u);
		Table top = new Table();
		top.add(headingLabel).expandX().left();
		top.add(doneButton).width(120f * u).height(touch);

		card.clearChildren();
		card.pad(9f * u, 12f * u + RempitUiTheme.PANEL_GLOW, 9f * u, 12f * u + RempitUiTheme.PANEL_GLOW);
		card.add(top).width(cardW).padBottom(pad).row();
		card.add(filters).width(cardW).padBottom(pad).row();
		card.add(headerTable).width(cardW).padBottom(2f * u).row();
		card.add(rowsPane).width(cardW).height(Math.min(height - safeTop - safeBottom - 144f * u, 480f * u)).row();
		card.pack();

		card.validate();
		rowsPane.validate();
		float rowStep = touch + 4f * u;
		rowsPane.setScrollY(highlightedRank > 0 ? Math.max(0f, (highlightedRank - 2) * rowStep) : 0f);
		rowsPane.updateVisualScroll();
	}
}
