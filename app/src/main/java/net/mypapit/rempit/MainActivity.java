/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Bundle;

import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;

import games.rednblack.miniaudio.MiniAudio;
import net.mypapit.rempit.audio.PlatformAudioHook;

public class MainActivity extends AndroidApplication implements PlatformAudioHook {
    private AudioManager audioManager;
    private AudioFocusRequest audioFocusRequest;
    private volatile AudioFocusCallback focusCallback;
    private NearbyLink nearbyLink;

    private final AudioManager.OnAudioFocusChangeListener focusChangeListener = new AudioManager.OnAudioFocusChangeListener() {
        @Override
        public void onAudioFocusChange(int focusChange) {
            AudioFocusCallback cb = focusCallback;
            if (cb == null) return;
            switch (focusChange) {
                case AudioManager.AUDIOFOCUS_LOSS:
                case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                    cb.onFocusLost();
                    break;
                case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                    cb.onFocusDuck();
                    break;
                case AudioManager.AUDIOFOCUS_GAIN:
                    cb.onFocusGain();
                    break;
                default:
                    break;
            }
        }
    };

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            audioFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(true)
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener(focusChangeListener)
                    .build();
        }

        AndroidApplicationConfiguration cfg = new AndroidApplicationConfiguration();
        cfg.useGL30 = true;
        cfg.useAccelerometer = true;
        cfg.useCompass = false;
        cfg.useImmersiveMode = true;
        cfg.maxSimultaneousSounds = 32;

        boolean baselineRun = getIntent() != null && getIntent().getBooleanExtra("baseline_run", false);
        boolean bulletVerify = getIntent() != null && getIntent().getBooleanExtra("bullet_verify", false);
        boolean stuntVerify = getIntent() != null && getIntent().getBooleanExtra("stunt_verify", false);
        boolean visualVerify = getIntent() != null && getIntent().getBooleanExtra("visual_verify", false);
        boolean audioVerify = getIntent() != null && getIntent().getBooleanExtra("audio_verify", false);
        String rideTime = getIntent() != null ? getIntent().getStringExtra("ride_time") : null;
        String vfxPreset = getIntent() != null ? getIntent().getStringExtra("vfx_preset") : null;
        String bikeClass = getIntent() != null ? getIntent().getStringExtra("bike_class") : null;
        MotomanGame game = new MotomanGame(this, baselineRun, bulletVerify, stuntVerify, visualVerify, audioVerify, rideTime, vfxPreset, bikeClass);
        nearbyLink = new NearbyLink(this);
        game.setRaceLink(nearbyLink, versionName());
        initialize(game, cfg);
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "?";
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        nearbyLink.onPermissionResult(requestCode);
    }

    @Override
    public void setupMiniAudio(MiniAudio miniAudio) {
        if (miniAudio != null) {
            miniAudio.setupAndroid(getAssets());
        }
    }

    @Override
    public void setAudioFocusListener(AudioFocusCallback callback) {
        this.focusCallback = callback;
        if (callback != null && audioManager != null && audioFocusRequest != null) {
            int res = audioManager.requestAudioFocus(audioFocusRequest);
            if (res == AudioManager.AUDIOFOCUS_REQUEST_FAILED) {
                callback.onFocusLost();
            } else if (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                callback.onFocusGain();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (focusCallback != null && audioManager != null && audioFocusRequest != null) {
            audioManager.requestAudioFocus(audioFocusRequest);
        }
    }

    @Override
    protected void onDestroy() {
        focusCallback = null;
        nearbyLink.shutDown();
        if (audioManager != null && audioFocusRequest != null) {
            audioManager.abandonAudioFocusRequest(audioFocusRequest);
        }
        super.onDestroy();
    }
}
