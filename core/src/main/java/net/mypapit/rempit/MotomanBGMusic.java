/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import games.rednblack.miniaudio.MASound;
import net.mypapit.rempit.audio.RempitAudioEngine;

public class MotomanBGMusic {
	private final float volume = 0.25f;
	private final RempitAudioEngine audioEngine;
	private MASound m1;

	public MotomanBGMusic(RempitAudioEngine audioEngine) {
		this.audioEngine = audioEngine;
		if (audioEngine != null && audioEngine.isInitialized()) {
			m1 = audioEngine.createUiSound("data/bgm1.ogg", true);
			if (m1 != null) {
				m1.setVolume(volume);
			}
		}
	}

	public MASound getMusicSound() {
		return m1;
	}

	public void play() {
	}

	public void stop() {
		if (m1 != null) m1.stop();
	}

	public void gamePause() {
		if (m1 != null && m1.isPlaying()) m1.pause();
	}

	public void gameResume() {
	}

	public void dispose() {
		stop();
		if (audioEngine != null && m1 != null) {
			audioEngine.disposeSound(m1);
			m1 = null;
		}
	}
}
