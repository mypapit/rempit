/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import net.mypapit.rempit.track.TrackSegment;

/**
 * Automated stunt check, started with the intent extra {@code stunt_verify=true}.
 * Drives the live game screen with scripted touch-equivalent inputs and logs
 * {@code REMPIT_STUNT_DETAIL} lines plus one {@code REMPIT_STUNT} summary.
 * {@code REMPIT_STUNT_CAPTURE <name>} marks a 2.5 s frozen frame for screenshots.
 */
public class StuntVerifyHarness {
	private static final String TAG = "REMPIT_STUNT";
	private static final float CAPTURE_HOLD = 2.5f;

	private final MotomanGameScreen screen;
	private final Motorcycle bike;
	private final MotorcycleUIHelper ui;
	private final Vector3 tmpPos = new Vector3();

	private int step = 0;
	private float t = 0f;
	private float captureRemaining = 0f;
	private boolean done = false;

	private boolean thr, brk, left, right, stunt;

	// Results
	private boolean wheelieOk, wheelieSteerOk, rapidTapOk, supermanOk, supermanBelowOk = true,
			pauseOk, wikangOk, screechOnceOk, ordinaryBrakeOk, restartFromRestOk, impactOk, restartOk;
	private float releasePitch;
	private float wheelieRecoverS = -1f, maxPitchStepDown = 0f, prevPitch = 0f;
	private int screechAtStop = -1;
	private int supermanCountBefore, wikangCountBefore, scoreBefore, interruptBefore;

	public StuntVerifyHarness(MotomanGameScreen screen, Motorcycle bike, MotorcycleUIHelper ui) {
		this.screen = screen;
		this.bike = bike;
		this.ui = ui;
	}

	private void inputs(boolean throttle, boolean brake, boolean l, boolean r, boolean s) {
		if (throttle != thr) { ui.setThottlePressed(throttle); thr = throttle; }
		if (brake != brk) { ui.setBrakePressed(brake); brk = brake; }
		if (l != left) { ui.setCounterSteerLeftPressed(l); left = l; }
		if (r != right) { ui.setCounterSteerRightPressed(r); right = r; }
		if (s != stunt) { ui.setStuntPressed(s); stunt = s; }
	}

	private void inputsFollowed(boolean throttle, boolean brake, boolean sInput, Motorcycle.UpdateState st) {
		float steer = followTrackSteer(st);
		inputs(throttle, brake, steer < -0.5f, steer > 0.5f, sInput);
	}

	private float followTrackSteer(Motorcycle.UpdateState st) {
		TrackSegment seg = st.lastTrackSegment;
		if (seg == null) return 0f;
		TrackSegment target = seg;
		for (int i = 0; i < 3 && target.next != null; i++) target = target.next;
		float scale = Track.getTrackScaleFactor();
		float tx = target.x2 * scale;
		float tz = target.y2 * scale;
		st.pos.getTranslation(tmpPos);
		float dx = tx - tmpPos.x;
		float dz = tz - tmpPos.z;
		float dLen = (float) Math.sqrt(dx * dx + dz * dz);
		if (dLen < 0.01f) return 0f;
		dx /= dLen;
		dz /= dLen;
		float fx = st.pos.val[Matrix4.M02];
		float fz = st.pos.val[Matrix4.M22];
		float cross = fx * dz - fz * dx;
		float desiredLean = Math.max(-14f, Math.min(14f, cross * 45f));
		float diff = desiredLean - st.leanAngle;
		if (diff < -2.5f) return -1f;
		if (diff > 2.5f) return 1f;
		return 0f;
	}

	private void releaseAll() {
		inputs(false, false, false, false, false);
	}

	/** Mirrors gamePause(), which clears the UI helper counters. */
	private void forgetInputs() {
		thr = brk = left = right = stunt = false;
	}

	private void next() {
		step++;
		t = 0f;
	}

	private void restart() {
		releaseAll();
		screen.restartTrack();
		forgetInputs();
	}

	private void capture(String name) {
		Gdx.app.log(TAG + "_CAPTURE", name);
		screen.setCaptureFrozen(true);
		captureRemaining = CAPTURE_HOLD;
	}

	private void detail(String s) {
		Gdx.app.log(TAG + "_DETAIL", s);
	}

	private boolean running() {
		return !bike.state.isStandBy && !bike.state.isCrashed;
	}

	public void update(float rawDelta) {
		if (done) return;
		if (captureRemaining > 0f) {
			captureRemaining -= rawDelta;
			if (captureRemaining <= 0f) screen.setCaptureFrozen(false);
			return;
		}
		t += rawDelta;
		Motorcycle.UpdateState s = bike.state;

		switch (step) {
		// ---------- Wheelie: sudden acceleration below threshold ----------
		case 0:
			restart();
			next();
			break;
		case 1:
			if (running()) next();
			break;
		case 2: // throttle first, then stunt shortly after (still accelerating, below threshold)
			inputs(true, false, false, false, t >= 0.15f);
			if (t >= 0.9f) {
				detail("wheelie_active type=" + s.stuntType + " pitch=" + fmt(s.stuntPitch) + " kmh=" + fmt(bike.getSpeedKmh()));
				supermanBelowOk = bike.supermanCount == 0;
				capture("wheelie");
				next();
			}
			break;
		case 3: // steer during wheelie
			inputs(true, false, t < 0.3f, false, true);
			if (t >= 0.35f) {
				wheelieSteerOk = running() && s.stuntType == Motorcycle.STUNT_WHEELIE;
				releasePitch = prevPitch = s.stuntPitch;
				maxPitchStepDown = 0f;
				next();
			}
			break;
		case 4: // release stunt, keep throttle: front wheel lowers smoothly
			inputs(true, false, false, false, false);
			maxPitchStepDown = Math.max(maxPitchStepDown, prevPitch - s.stuntPitch);
			prevPitch = s.stuntPitch;
			if (s.stuntType == Motorcycle.STUNT_NONE && s.stuntPitch == 0f) {
				wheelieRecoverS = t;
				float expected = releasePitch / bike.getBikeClass().handling.wheelieRecoveryRate;
				// The harness samples once per frame, including the input-release frame.
				wheelieOk = bike.wheelieCount >= 1 && bike.maxWheeliePitch >= 20f && running()
						&& Math.abs(t - expected) <= .23f;
				detail("bike=" + bike.getBikeClass() + " expected_recovery_s=" + fmt(expected));
				detail("wheelie count=" + bike.wheelieCount + " max_pitch=" + fmt(bike.maxWheeliePitch)
						+ " recover_s=" + fmt(wheelieRecoverS) + " max_pitch_step_down=" + fmt(maxPitchStepDown)
						+ " steer_ok=" + wheelieSteerOk + " score=" + bike.getStuntScore());
				next();
			} else if (t > 2f) {
				detail("wheelie recover timeout pitch=" + fmt(s.stuntPitch));
				next();
			}
			break;
		// ---------- Rapid taps ----------
		case 5:
			restart();
			next();
			break;
		case 6:
			if (running()) next();
			break;
		case 7: {
			int tap = (int) (t / 0.1f);
			inputsFollowed(true, false, t < 1.2f && (tap % 2 == 1), s);
			if (t >= 1.2f) next();
			break;
		}
		case 8:
			inputsFollowed(true, false, false, s);
			if (s.stuntType == Motorcycle.STUNT_NONE && s.stuntPitch == 0f) {
				rapidTapOk = running();
				detail("rapid_taps wheelie_count=" + bike.wheelieCount + " settle_s=" + fmt(t) + " crashed=" + s.isCrashed);
				next();
			} else if (t > 2f) {
				detail("rapid_taps settle timeout type=" + s.stuntType);
				next();
			}
			break;
		// ---------- Superman above threshold ----------
		case 9:
			restart();
			next();
			break;
		case 10:
			if (running()) next();
			break;
		case 11:
			inputsFollowed(true, false, false, s);
			if (s.engineOutput >= bike.getBikeClass().supermanThreshold + 5f) {
				supermanCountBefore = bike.supermanCount;
				scoreBefore = bike.getStuntScore();
				next();
			} else if (t > 5f || !running()) {
				detail("superman speed not reached kmh=" + fmt(bike.getSpeedKmh()) + " crashed=" + s.isCrashed);
				step = 14;
				t = 0f;
			}
			break;
		case 12:
			inputsFollowed(true, false, true, s);
			if (t >= 0.6f) {
				detail("superman_active type=" + s.stuntType + " phase=" + s.stuntPhase + " kmh=" + fmt(bike.getSpeedKmh()));
				supermanOk = s.stuntType == Motorcycle.STUNT_SUPERMAN && s.stuntPhase == Motorcycle.PHASE_ACTIVE;
				capture("superman");
				next();
			}
			break;
		case 13:
			inputsFollowed(true, false, false, s);
			if (s.stuntType == Motorcycle.STUNT_NONE) {
				supermanOk = supermanOk && bike.supermanCount == supermanCountBefore + 1
						&& bike.getStuntScore() > scoreBefore && t <= 0.6f && running();
				detail("superman count=" + bike.supermanCount + " return_s=" + fmt(t) + " score=" + bike.getStuntScore());
				next();
			} else if (t > 1.5f) {
				detail("superman return timeout");
				next();
			}
			break;
		// ---------- Pause during stunt ----------
		case 14:
			restart();
			next();
			break;
		case 15:
			if (running()) next();
			break;
		case 16:
			inputsFollowed(true, false, false, s);
			if (s.engineOutput >= bike.getBikeClass().supermanThreshold + 5f) next();
			else if (t > 5f || !running()) { step = 20; t = 0f; detail("pause test speed not reached"); }
			break;
		case 17:
			inputsFollowed(true, false, true, s);
			if (t >= 0.4f) {
				boolean wasActive = s.stuntType == Motorcycle.STUNT_SUPERMAN;
				screen.pauseFromHarness();
				forgetInputs();
				detail("pause_during_stunt was_active=" + wasActive + " button_cleared=" + (!ui.isStuntPressed() && !bike.stuntButtonHeld));
				pauseOk = wasActive && !ui.isStuntPressed() && !bike.stuntButtonHeld;
				next();
			}
			break;
		case 18:
			if (t >= 0.5f) {
				screen.resumeFromHarness();
				next();
			}
			break;
		case 19:
			if (s.stuntType == Motorcycle.STUNT_NONE) {
				pauseOk = pauseOk && t <= 0.8f && !s.isCrashed;
				detail("pause_resume settle_s=" + fmt(t) + " crashed=" + s.isCrashed);
				next();
			} else if (t > 2f) {
				pauseOk = false;
				detail("pause_resume settle timeout type=" + s.stuntType);
				next();
			}
			break;
		// ---------- Ordinary braking from low speed: no Wikang ----------
		case 20:
			restart();
			next();
			break;
		case 21:
			if (running()) next();
			break;
		case 22:
			inputs(true, false, false, false, false);
			if (t >= 0.5f) {
				wikangCountBefore = bike.wikangCount;
				next();
			}
			break;
		case 23:
			inputs(false, true, false, false, false);
			if (t >= 1.0f) {
				ordinaryBrakeOk = bike.wikangCount == wikangCountBefore && s.stuntType != Motorcycle.STUNT_WIKANG
						&& s.engineOutput >= 19.9f && running();
				detail("ordinary_brake wikang_count=" + bike.wikangCount + " kmh=" + fmt(bike.getSpeedKmh()));
				next();
			}
			break;
		// ---------- Wikang: hard brake from speed to a complete stop ----------
		case 24:
			restart();
			next();
			break;
		case 25:
			if (running()) next();
			break;
		case 26:
			inputsFollowed(true, false, false, s);
			// 100 (150 km/h) is above the Kapcai 125's top output of 72, so cap the target at 90% of the bike's top.
			if (s.engineOutput >= Math.min(100f, 0.9f * bike.getBikeClass().maxEngineOutput)) {
				wikangCountBefore = bike.wikangCount;
				screechAtStop = bike.screechCount;
				next();
			} else if (t > 5f || !running()) {
				detail("wikang speed not reached");
				step = 31;
				t = 0f;
			}
			break;
		case 27:
			inputsFollowed(false, true, false, s);
			if (s.stuntType == Motorcycle.STUNT_WIKANG && s.stuntPitch <= -10f) {
				detail("wikang_active pitch=" + fmt(s.stuntPitch) + " kmh=" + fmt(bike.getSpeedKmh()));
				capture("wikang");
				next();
			} else if (t > 3f) {
				detail("wikang never reached pitch type=" + s.stuntType + " pitch=" + fmt(s.stuntPitch));
				next();
			}
			break;
		case 28:
			inputsFollowed(false, true, false, s);
			if (bike.wikangCount > wikangCountBefore) {
				detail("wikang stopped stop_s=" + fmt(t) + " kmh=" + fmt(bike.getSpeedKmh()) + " max_pitch=" + fmt(bike.maxWikangPitch)
						+ " score=" + bike.getStuntScore());
				next();
			} else if (t > 4f) {
				detail("wikang stop timeout kmh=" + fmt(bike.getSpeedKmh()) + " type=" + s.stuntType);
				next();
			}
			break;
		case 29: // keep braking at rest: no second screech, stays stopped
			inputsFollowed(false, true, false, s);
			if (t >= 0.6f) {
				screechOnceOk = bike.screechCount == screechAtStop + 1;
				wikangOk = bike.wikangCount == wikangCountBefore + 1 && bike.getSpeedKmh() == 0f
						&& bike.maxWikangPitch >= 8f && s.stuntPitch == 0f && running();
				detail("wikang rest kmh=" + fmt(bike.getSpeedKmh()) + " screech_events=" + (bike.screechCount - screechAtStop)
						+ " pitch=" + fmt(s.stuntPitch));
				next();
			}
			break;
		case 30: // ride away from rest
			inputsFollowed(true, false, false, s);
			if (t >= 1.0f) {
				restartFromRestOk = bike.getSpeedKmh() > 20f && running();
				detail("ride_away kmh=" + fmt(bike.getSpeedKmh()));
				next();
			}
			break;
		// ---------- Impact interrupts Superman ----------
		case 31:
			restart();
			next();
			break;
		case 32:
			if (running()) next();
			break;
		case 33:
			inputsFollowed(true, false, false, s);
			if (s.engineOutput >= bike.getBikeClass().supermanThreshold + 5f) {
				interruptBefore = bike.stuntInterruptCount;
				next();
			} else if (t > 5f || !running()) {
				detail("impact test speed not reached");
				step = 36;
				t = 0f;
			}
			break;
		case 34: // superman, then steer into the barrier
			inputs(true, false, false, t >= 0.3f, true);
			if (s.isCrashed) {
				impactOk = bike.stuntInterruptCount == interruptBefore + 1 && s.stuntType == Motorcycle.STUNT_NONE
						&& !bike.rider.state.attached;
				detail("impact crashed_s=" + fmt(t) + " interrupts=" + bike.stuntInterruptCount + " rider_attached=" + bike.rider.state.attached);
				releaseAll();
				next();
			} else if (t > 8f) {
				detail("impact timeout type=" + s.stuntType);
				releaseAll();
				next();
			}
			break;
		case 35: // crash recovery hands control back
			if (!s.isCrashed && t > 0.5f) {
				impactOk = impactOk && s.stuntType == Motorcycle.STUNT_NONE && s.stuntPitch == 0f;
				detail("impact recovered_s=" + fmt(t));
				next();
			} else if (t > 6f) {
				impactOk = false;
				detail("impact recover timeout");
				next();
			}
			break;
		// ---------- Restart resets stunt state ----------
		case 36:
			restart();
			restartOk = bike.getStuntScore() == 0 && s.stuntType == Motorcycle.STUNT_NONE && s.stuntPitch == 0f
					&& !s.restHold && s.isStandBy;
			next();
			break;
		default:
			releaseAll();
			Gdx.app.log(TAG,
					"wheelie_ok=" + wheelieOk
					+ " wheelie_steer_ok=" + wheelieSteerOk
					+ " superman_not_below_threshold=" + supermanBelowOk
					+ " rapid_tap_ok=" + rapidTapOk
					+ " superman_ok=" + supermanOk
					+ " pause_ok=" + pauseOk
					+ " ordinary_brake_ok=" + ordinaryBrakeOk
					+ " wikang_ok=" + wikangOk
					+ " screech_once_ok=" + screechOnceOk
					+ " ride_away_ok=" + restartFromRestOk
					+ " impact_interrupt_ok=" + impactOk
					+ " restart_reset_ok=" + restartOk);
			done = true;
			break;
		}
	}

	private static String fmt(float v) {
		return String.format(java.util.Locale.US, "%.2f", v);
	}
}
