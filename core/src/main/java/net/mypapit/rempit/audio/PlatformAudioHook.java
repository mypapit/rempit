/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit.audio;

import games.rednblack.miniaudio.MiniAudio;

/** Platform hook for configuring native MiniAudio assets and receiving OS audio-focus callbacks. */
public interface PlatformAudioHook {
	interface AudioFocusCallback {
		void onFocusLost();
		void onFocusDuck();
		void onFocusGain();
	}

	void setupMiniAudio(MiniAudio miniAudio);

	void setAudioFocusListener(AudioFocusCallback callback);
}
