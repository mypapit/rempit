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
