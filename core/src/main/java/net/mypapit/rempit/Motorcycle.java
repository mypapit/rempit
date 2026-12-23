/*
 * Rempit! - Modified fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import net.mypapit.rempit.physics.BulletRaceWorld;
import net.mypapit.rempit.track.TrackSegment;

public class Motorcycle implements ITrackee {
	private final IMotorcycleInputMeters inputMeters;

	public Track track;
	private BulletRaceWorld bulletWorld;

	public MotorcycleFX fx = new MotorcycleFX();
	public MotorcycleSFX sfx = new MotorcycleSFX(this, new SFXBackfireReporter());

	public Rider rider;
	public Matrix4 ridePos = new Matrix4();

	public Matrix4 bodyPos = new Matrix4();
	public Matrix4 frontWheelPos = new Matrix4();
	public Matrix4 rearWheelPos = new Matrix4();
	public Vector3 backfirePos = new Vector3();

	public float massCenterHeight = 0;
	public float leanAngleMaxWhenRunning;
	public float leanAngleMaxWhenRunningRenderHeightShift;
	public float leanAngleMaxWhenCrashedRenderHeightShift;
	public float leanAngleSafe;

	public IMeshContext bodyModelMeshContext;
	public IMeshContext frontWheelModelMeshContext;
	public IMeshContext rearWheelModelMeshContext;

	protected ConfigHelper.BikeClass bikeClass = ConfigHelper.BikeClass.SUPERBIKE_1000;
	protected float engineOutputMin = 20;
	protected float engineOutputMax = 200;
	protected float engineOutputAdjust = 50;
	/** Rate used while braking (meter below zero). Defaults to the throttle rate. */
	protected float engineBrakeAdjust = 50;
	protected float shadowScale = 1f;

	public ConfigHelper.BikeClass getBikeClass() {
		return bikeClass;
	}

	public static final int STUNT_NONE = 0;
	public static final int STUNT_WHEELIE = 1;
	public static final int STUNT_WIKANG = 2;
	public static final int STUNT_SUPERMAN = 3;
	public static final int PHASE_NONE = 0;
	public static final int PHASE_ACTIVE = 1;
	public static final int PHASE_RECOVER = 2;

	/** Stunt button input, written by the game screen (touch) or a harness. */
	public boolean stuntButtonHeld = false;
	// Persist-step-only stunt statistics and HUD feedback.
	/** Combo chain holding banked and unbanked stunt points for the live run. */
	public final StuntCombo combo = new StuntCombo();
	private int stuntScoreAtStart = 0;
	public int wheelieCount = 0;
	public int wikangCount = 0;
	public int supermanCount = 0;
	public int screechCount = 0;
	public int stuntInterruptCount = 0;
	public int wikangAbortCount = 0;
	public float maxWheeliePitch = 0;
	public float maxWikangPitch = 0;
	public String stuntEventText = "";
	/** False in Outlaw, where marks do not count towards the result. */
	boolean showMarks = true;
	public float stuntEventTime = 0;

	public class UpdateState {
		public float leanAngle = 0;
		public boolean isCrashed = false;
		public boolean isStandBy = true;
		public float engineOutput = engineOutputMin;
		public float frontTraction = 1;
		public float backTraction = 1;
		public float slideDuration = 0;
		public boolean isTouchingGround = false;
		public Vector3 bikeVelo = new Vector3();
		public Matrix4 pos = new Matrix4();
		public Matrix4 lean = new Matrix4();
		public Matrix4 frontWheelRot = new Matrix4();
		public Matrix4 rearWheelRot = new Matrix4();
		public float latestCounterSteeringPositionShift = 0;
		public float crashSfxCooldown = 0;
		public float glancingSfxCooldown = 0;
		public int glancingContactCount = 0;
		public TrackSegment lastTrackSegment;
		public int stuntType = STUNT_NONE;
		public int stuntPhase = PHASE_NONE;
		public float stuntTime = 0;
		public float stuntPitch = 0;
		public float wikangEntrySpeed = 0;
		public boolean stuntButtonPrev = false;
		public boolean restHold = false;

		public void copyTo(UpdateState s) {
			s.stuntType = stuntType;
			s.stuntPhase = stuntPhase;
			s.stuntTime = stuntTime;
			s.stuntPitch = stuntPitch;
			s.wikangEntrySpeed = wikangEntrySpeed;
			s.stuntButtonPrev = stuntButtonPrev;
			s.restHold = restHold;
			s.leanAngle = leanAngle;
			s.isCrashed = isCrashed;
			s.isStandBy = isStandBy;
			s.engineOutput = engineOutput;
			s.frontTraction = frontTraction;
			s.backTraction = backTraction;
			s.slideDuration = slideDuration;
			s.isTouchingGround = isTouchingGround;
			s.bikeVelo.set(bikeVelo);
			s.pos.set(pos);
			s.lean.set(lean);
			s.frontWheelRot.set(frontWheelRot);
			s.rearWheelRot.set(rearWheelRot);
			s.latestCounterSteeringPositionShift = latestCounterSteeringPositionShift;
			s.crashSfxCooldown = crashSfxCooldown;
			s.glancingSfxCooldown = glancingSfxCooldown;
			s.glancingContactCount = glancingContactCount;
			s.lastTrackSegment = lastTrackSegment;
		}
	}

	public UpdateState stateTmp = new UpdateState();
	public UpdateState statePersist = new UpdateState();
	public UpdateState state = statePersist;

	private static IMeshContext shadowModelMeshContext;

	public static void initResource() {
		LegacyModel shadowModel = new ObjLoaderEx().loadObj(Gdx.files.internal("data/bikeShadow.obj"), true);
		StaticModelTextureFilterConfigManager.add(shadowModel);
		shadowModelMeshContext = MeshOptimized.globalStaticMesh.add(shadowModel);
	}

	public static void disposeResource() {
		shadowModelMeshContext = null;
	}

	public Motorcycle(Track track, IMotorcycleInputMeters inputMeters) {
		this.track = track;
		this.inputMeters = inputMeters;
		this.inputMeters.setMotorcycle(this);
	}

	public void setBulletWorld(BulletRaceWorld bulletWorld) {
		this.bulletWorld = bulletWorld;
	}

	public BulletRaceWorld getBulletWorld() {
		return bulletWorld;
	}

	private final Matrix4 tmpMat2 = new Matrix4();

	private void renderModel(ShaderProgram shader, Camera camera, IMeshContext meshContext, Matrix4 modelPos) {
		tmpMat2.set(camera.combined);
		tmpMat2.mul(modelPos);
		shader.setUniformMatrix("modelviewproj", tmpMat2);
		tmpMat2.set(camera.view);
		tmpMat2.mul(modelPos);
		shader.setUniformMatrix("modelview", tmpMat2);
		meshContext.render(shader);
	}

	public float getLeanHeightShift() {
		float leanAngleAbs = Math.abs(state.leanAngle);
		float leanAngleHeightShift;
		if (leanAngleAbs <= leanAngleMaxWhenRunning) {
			leanAngleHeightShift = (leanAngleAbs / leanAngleMaxWhenRunning) * leanAngleMaxWhenRunningRenderHeightShift;
		} else {
			float crashHeightRatio = (leanAngleAbs - leanAngleMaxWhenRunning) / (90 - leanAngleMaxWhenRunning);
			leanAngleHeightShift =
					leanAngleMaxWhenRunningRenderHeightShift * (1 - crashHeightRatio) +
					leanAngleMaxWhenCrashedRenderHeightShift * crashHeightRatio;
		}
		return leanAngleHeightShift;
	}

	private final Vector3 tmpVec4 = new Vector3();
	private final Matrix4 tmpMat = new Matrix4();
	private final Matrix4 tmpMat3 = new Matrix4();

	/**
	 * Body frame used by the bike and attached rider: position, lean and stunt pitch.
	 * Positive stunt pitch lifts the front wheel (pivot on rear axle); negative lifts
	 * the rear wheel (pivot on front axle).
	 */
	public Matrix4 applyBodyTransform(Matrix4 out) {
		out.set(state.pos);
		out.translate(0, getLeanHeightShift(), 0);
		out.mul(state.lean);
		float p = state.stuntPitch;
		if (p != 0) {
			Matrix4 pivot = p > 0 ? rearWheelPos : frontWheelPos;
			float py = pivot.val[Matrix4.M13];
			float pz = pivot.val[Matrix4.M23];
			out.translate(0, py, pz);
			out.rotate(1, 0, 0, -p);
			out.translate(0, -py, -pz);
		}
		return out;
	}

	void renderRival(ShaderProgram shader, Camera camera, OutlawRace.Rival rival, PatrolKit kit) {
		tmpMat3.setToTranslation(rival.x, 0, rival.z).rotate(0,1,0,rival.yaw);
		renderModel(shader, camera, shadowModelMeshContext, tmpMat.set(tmpMat3).translate(0,.012f,0));
		tmpMat3.rotate(0,0,1,rival.lean);
		shader.setUniformi("uBikeLivery", rival.livery);
		renderModel(shader, camera, MainMotorcycle.mainBodyModelMeshContext, tmpMat.set(tmpMat3).translate(0,.95f,0));
		float spin = rival.distance * com.badlogic.gdx.math.MathUtils.radiansToDegrees;
		renderModel(shader, camera, MainMotorcycle.mainFrontWheelModelMeshContext,
				tmpMat.set(tmpMat3).translate(0,.95f,2.35f).rotate(1,0,0,spin));
		renderModel(shader, camera, MainMotorcycle.mainRearWheelModelMeshContext,
				tmpMat.set(tmpMat3).translate(0,1,-2.4f).rotate(1,0,0,spin));
		rider.renderPose(shader, camera, tmpMat3);
		if (kit != null) kit.render(shader, camera, tmpMat3);
		shader.setUniformi("uBikeLivery", 0);
	}

	public void render(ShaderProgram shader, Camera camera) {
		applyBodyTransform(tmpMat3);

		shader.setUniformi("uBikeLivery", bikeClass != null ? bikeClass.liveryId : 0);
		tmpMat.set(tmpMat3);
		tmpMat.mul(bodyPos);
		renderModel(shader, camera, bodyModelMeshContext, tmpMat);
		tmpMat.set(tmpMat3);
		tmpMat.mul(frontWheelPos);
		tmpMat.mul(state.frontWheelRot);
		renderModel(shader, camera, frontWheelModelMeshContext, tmpMat);
		tmpMat.set(tmpMat3);
		tmpMat.mul(rearWheelPos);
		tmpMat.mul(state.rearWheelRot);
		renderModel(shader, camera, rearWheelModelMeshContext, tmpMat);
		shader.setUniformi("uBikeLivery", 0);

		tmpVec4.set(0, massCenterHeight, 0);
		tmpVec4.mul(state.lean);
		tmpMat.set(state.pos);
		tmpMat.translate(tmpVec4.x, 0.01f, 0);
		tmpMat.scale((1 + 0.5f * Math.abs(tmpVec4.x)) * shadowScale, 1, shadowScale);
		renderModel(shader, camera, shadowModelMeshContext, tmpMat);
	}

	/**
	 * Draws this bike's body and wheels at a recorded body transform (Time Attack ghost).
	 * No shadow; the caller sets blending and the uGhost uniform.
	 */
	public void renderGhost(ShaderProgram shader, Camera camera, Matrix4 ghostBody) {
		shader.setUniformi("uBikeLivery", bikeClass != null ? bikeClass.liveryId : 0);
		tmpMat.set(ghostBody);
		tmpMat.mul(bodyPos);
		renderModel(shader, camera, bodyModelMeshContext, tmpMat);
		tmpMat.set(ghostBody);
		tmpMat.mul(frontWheelPos);
		renderModel(shader, camera, frontWheelModelMeshContext, tmpMat);
		tmpMat.set(ghostBody);
		tmpMat.mul(rearWheelPos);
		renderModel(shader, camera, rearWheelModelMeshContext, tmpMat);
		shader.setUniformi("uBikeLivery", 0);
	}

	public float getRawEngineAndBrakeMeter() {
		return inputMeters.getEngineAndBrakeMeter();
	}

	public float getEngineAndBrakeMeter() {
		if (state.isCrashed || state.isStandBy)
			return 0;
		return getRawEngineAndBrakeMeter();
	}

	private float getCounterSteeringMeter() {
		if (state.isCrashed || state.isStandBy)
			return 0;
		return inputMeters.getCounterSteeringMeter();
	}

	public float getLeanMeter() {
		if (state.isCrashed || state.isStandBy)
			return 0;
		return inputMeters.getLeanMeter();
	}

	public void setPersist(boolean b) {
		if (b) {
			if (state != statePersist) {
				state = statePersist;
			}
		} else {
			// Always restart from the last fixed step. Above 60 fps some frames have no fixed
			// step, and advancing the previous preview again would overshoot.
			statePersist.copyTo(stateTmp);
			state = stateTmp;
		}
	}

	public void update(float delta) {
		updateBikePhysics(delta);
		if (state == statePersist) {
			updateFX(delta);
			sfx.update(delta);
		}
	}

	private final Vector3 tmpVec = new Vector3();
	private final Vector3 tmpVec2 = new Vector3();
	private final Vector3 tmpVec5 = new Vector3();
	private final Matrix4 tmpMat4 = new Matrix4();
	private final Quaternion tmpQua = new Quaternion();
	private final Vector3 tmpBikeVeloNew = new Vector3();
	private final Matrix4 prevPosMat = new Matrix4();
	private final Vector3 prevRiderPos = new Vector3();
	private final Vector3 currRiderPos = new Vector3();
	private final Vector3 prevBikePosVec = new Vector3();
	private final Vector3 currBikePosVec = new Vector3();
	private final BulletRaceWorld.SweepHit sweepHit = new BulletRaceWorld.SweepHit();

	private float pushX, pushZ, pushDrag;

	/**
	 * Another bike leans on this one, until the next call.
	 * @param vx   sideways velocity in units per second, on top of the bike's own
	 * @param drag speed lost per second
	 */
	void setPush(float vx, float vz, float drag) {
		pushX = vx;
		pushZ = vz;
		pushDrag = drag;
	}

	private void updateBikePhysics(float delta) {
		if (state.crashSfxCooldown > 0f) state.crashSfxCooldown = Math.max(0f, state.crashSfxCooldown - delta);
		if (state.glancingSfxCooldown > 0f) state.glancingSfxCooldown = Math.max(0f, state.glancingSfxCooldown - delta);
		if (state == statePersist && bulletWorld != null) {
			prevPosMat.set(state.pos);
			rider.getTrackeePos(prevRiderPos);
		}
		boolean isOverLean = false;
		float leanAngleMax = state.isCrashed ? 90 : leanAngleMaxWhenRunning;
		float rotAngle = 0;
		final float leanToRotFactor = 2f;

		// Use actual speed fraction, including the idle crawl. Both input paths share this rate.
		float leanRate = 90f * bikeClass.handling.steeringResponse(state.engineOutput / engineOutputMax);
		final float counterSteeringAffectRotAngleFactor = 1 / 5f;
		float counterSteeringMeter = getCounterSteeringMeter() * getStuntSteeringScale();
		float counterSteeringTractionFactor = (state.frontTraction <= 0 && state.backTraction <= 0) ? 0 : 1;
		float counterSteeringRiderStrengthFactor = 3 / 4f + rider.getStrength() * 1 / 4f;
		float counterSteeringLean = delta * counterSteeringMeter * leanRate * counterSteeringTractionFactor * counterSteeringRiderStrengthFactor;
		float counterSteeredLeanAngle = state.leanAngle + counterSteeringLean;
		if (counterSteeredLeanAngle < -leanAngleMax) counterSteeredLeanAngle = -leanAngleMax;
		if (counterSteeredLeanAngle > leanAngleMax) counterSteeredLeanAngle = leanAngleMax;
		counterSteeringLean = counterSteeredLeanAngle - state.leanAngle;
		tmpMat4.idt();
		tmpMat4.rotate(0, 0, 1, state.leanAngle);
		tmpVec.set(0, massCenterHeight, 0);
		tmpVec.mul(tmpMat4);
		tmpMat4.idt();
		tmpMat4.rotate(0, 0, 1, counterSteeredLeanAngle);
		tmpVec2.set(0, massCenterHeight, 0);
		tmpVec2.mul(tmpMat4);
		float massCenterShift = tmpVec2.x - tmpVec.x;
		state.leanAngle = counterSteeredLeanAngle;
		rotAngle += counterSteeringLean * counterSteeringAffectRotAngleFactor * leanToRotFactor;
		state.pos.translate(massCenterShift * delta, 0, 0);

		float leanPressureForceRatio = 0.8f + 0.2f * (Math.abs(state.leanAngle) / 90);
		final float leanAnglePressEpsilon = 10;
		float leanMeter = getLeanMeter();
		float leanRiderStrengthFactor = 2 / 3f + rider.getStrength() * 1 / 3f;
		if ((state.leanAngle >= -leanAnglePressEpsilon && state.leanAngle <= leanAnglePressEpsilon) ||
			(state.leanAngle >= 0 && leanMeter > 0) ||
			(state.leanAngle <= 0 && leanMeter < 0))
			state.leanAngle += delta * leanPressureForceRatio * leanRate * leanMeter * leanRiderStrengthFactor;
		if (state.leanAngle < -leanAngleMax) { state.leanAngle = -leanAngleMax; isOverLean = true; }
		if (state.leanAngle > leanAngleMax) { state.leanAngle = leanAngleMax; isOverLean = true; }

		float gravityForceRatio = Math.abs(state.leanAngle) / 90;
		final float gravityForceWhenRunning = 25;
		final float gravityForceWhenCrashed = gravityForceWhenRunning * 10;
		float gravityForce = state.isCrashed ? gravityForceWhenCrashed : gravityForceWhenRunning;
		if (state.leanAngle > 0) state.leanAngle += delta * gravityForceRatio * gravityForce;
		if (state.leanAngle < 0) state.leanAngle -= delta * gravityForceRatio * gravityForce;
		if (state.leanAngle < -leanAngleMax) { state.leanAngle = -leanAngleMax; isOverLean = true; }
		if (state.leanAngle > leanAngleMax) { state.leanAngle = leanAngleMax; isOverLean = true; }

		float engineAndBrakeMeter = getEngineAndBrakeMeter();
		float prevEngineOutput = state.engineOutput;
		if (!state.isStandBy) {
			float rate = engineAndBrakeMeter >= 0 ? this.engineOutputAdjust : this.engineBrakeAdjust;
			state.engineOutput += rate * delta * engineAndBrakeMeter;
			if (state.stuntType == STUNT_WIKANG) state.engineOutput -= StuntTuning.wikangExtraDecel * delta;
			if (state.engineOutput > engineOutputMax) state.engineOutput = engineOutputMax;
			if (state.stuntType == STUNT_WIKANG || state.restHold) {
				if (state.engineOutput < 0) state.engineOutput = 0;
			} else if (state.engineOutput < engineOutputMin) {
				if (prevEngineOutput >= engineOutputMin) state.engineOutput = engineOutputMin;
				else state.engineOutput = Math.min(engineOutputMin, Math.max(state.engineOutput, prevEngineOutput) + 30f * delta);
			}
		} else
			state.engineOutput = 0;
		boolean pushed = !state.isStandBy && !state.isCrashed;
		if (pushed && state.engineOutput > engineOutputMin)
			state.engineOutput = Math.max(engineOutputMin, state.engineOutput - pushDrag * delta);
		updateStunts(delta, engineAndBrakeMeter, prevEngineOutput);
		boolean isTheWheelIncreasingSpeed = engineAndBrakeMeter > 0 && state.engineOutput < engineOutputMax;
		boolean isTheWheelDecreasingSpeed = engineAndBrakeMeter < 0 && state.engineOutput > engineOutputMin;

		rotAngle += -state.leanAngle * leanToRotFactor * delta;

		float traction = state.isCrashed ? 0 : Math.min((state.frontTraction + state.backTraction) * 0.5f, state.backTraction);
		state.pos.rotate(0, 1, 0, rotAngle * traction);
		state.pos.getRotation(tmpQua);
		tmpQua.toMatrix(tmpMat4.val);
		tmpVec.set(0, 0, delta * state.engineOutput);
		tmpVec.mul(tmpMat4);
		tmpBikeVeloNew.set(
				traction * tmpVec.x + (1 - traction) * state.bikeVelo.x,
				traction * tmpVec.y + (1 - traction) * state.bikeVelo.y,
				traction * tmpVec.z + (1 - traction) * state.bikeVelo.z);
		state.pos.trn(tmpBikeVeloNew);
		// Not part of the bike's velocity, or a push would also tip it over.
		if (pushed) state.pos.trn(pushX * delta, 0, pushZ * delta);
		float bikeVeloScalar = delta > 0 ? tmpBikeVeloNew.len() / delta : 0;

		float directionFalse = 0;
		if (state.bikeVelo.len2() > 0 && tmpBikeVeloNew.len2() > 0) {
			tmpVec.set(state.bikeVelo);
			tmpVec.crs(0, 1, 0);
			tmpVec.nor();
			directionFalse = tmpVec.dot(tmpBikeVeloNew);
		}

		final float cornerForceFactor = 30;
		float cornerForceRatio = 1 - Math.abs(state.leanAngle) / 90f;
		state.leanAngle -= cornerForceRatio * directionFalse * cornerForceFactor;
		if (state.leanAngle < -leanAngleMax) { state.leanAngle = -leanAngleMax; isOverLean = true; }
		if (state.leanAngle > leanAngleMax) { state.leanAngle = leanAngleMax; isOverLean = true; }

		if (state.isStandBy) {
			final float standByStandUpFactor = 90;
			if (state.leanAngle < 0) {
				state.leanAngle += standByStandUpFactor * delta;
				if (state.leanAngle > 0) state.leanAngle = 0;
			}
			if (state.leanAngle > 0) {
				state.leanAngle -= standByStandUpFactor * delta;
				if (state.leanAngle < 0) state.leanAngle = 0;
			}
		}

		boolean isSlided = false;
		if (state.backTraction < state.frontTraction || state.isCrashed) {
			final float bikeSlideRotFactor = 30;
			final float bikeSlideIncreaseDuration = 1;
			float slideDirection = state.leanAngle > 0 ? 1 : state.leanAngle < 0 ? -1 : 0;
			if (slideDirection != 0) {
				float bikeSlideDegree = Math.min(state.slideDuration / bikeSlideIncreaseDuration, 1) * Math.min(bikeVeloScalar, 1) * delta;
				float bikeSlideRotAngle = -slideDirection * bikeSlideRotFactor * bikeSlideDegree;
				state.pos.rotate(0, 1, 0, bikeSlideRotAngle);
				isSlided = true;
			}
		}
		if (isSlided) state.slideDuration += delta;
		else state.slideDuration = 0;

		state.lean.idt();
		state.lean.rotate(0, 0, 1, state.leanAngle);

		final float bikeVeloDecay = 0.5f;
		state.bikeVelo.set(tmpBikeVeloNew);
		state.bikeVelo.sub(
				state.bikeVelo.x * bikeVeloDecay * delta,
				state.bikeVelo.y * bikeVeloDecay * delta,
				state.bikeVelo.z * bikeVeloDecay * delta);

		final float leanAngleOverTractionLimitBase = 75;
		final float leanAngleOverTractionLimitFactor = 0.2f;
		float leanAngleOverTractionLimit = leanAngleOverTractionLimitBase - bikeVeloScalar * leanAngleOverTractionLimitFactor;
		if (leanAngleOverTractionLimit < 0) leanAngleOverTractionLimit = 0;
		if (leanAngleOverTractionLimit > leanAngleMax) leanAngleOverTractionLimit = leanAngleMax;

		if (state.isCrashed) {
			state.frontTraction = 0;
			state.backTraction = 0;
		} else {
			float leanAngleAbs = Math.abs(state.leanAngle);
			final float overLeanTractionDecay = 1 / 2f;
			final float overTractionLimitTractionDecay = 1 / 5f;
			final float overTractionLimitTractionFrontWheelDecay = 1 / 5f;
			final float overTractionLimitTractionRearWheelDecay = 1 / 5f;
			final float tractionRecoverRate = 1 / 3f;
			if (leanAngleAbs >= leanAngleMax || isOverLean) {
				state.frontTraction -= delta * overLeanTractionDecay;
				state.backTraction -= delta * overLeanTractionDecay;
				if (state.frontTraction < 0) state.frontTraction = 0;
				if (state.backTraction < 0) state.backTraction = 0;
			} else if (leanAngleAbs <= leanAngleSafe) {
				state.frontTraction = 1;
				state.backTraction = 1;
			} else if (leanAngleAbs >= leanAngleOverTractionLimit) {
				state.frontTraction -= delta * overTractionLimitTractionDecay;
				state.backTraction -= delta * overTractionLimitTractionDecay;
				if (isTheWheelDecreasingSpeed) state.frontTraction -= delta * overTractionLimitTractionFrontWheelDecay;
				if (isTheWheelIncreasingSpeed) state.backTraction -= delta * overTractionLimitTractionRearWheelDecay;
				if (state.frontTraction < 0) state.frontTraction = 0;
				if (state.backTraction < 0) state.backTraction = 0;
			} else {
				state.frontTraction += delta * tractionRecoverRate;
				state.backTraction += delta * tractionRecoverRate;
				if (state.frontTraction > 1) state.frontTraction = 1;
				if (state.backTraction > 1) state.backTraction = 1;
			}
			final float counterSteeringTractionDecay = 1.5f;
			if (leanAngleAbs > leanAngleSafe &&
				counterSteeringLean != 0 &&
				Math.signum(state.leanAngle) == Math.signum(counterSteeringLean)) {
				state.frontTraction -= (Math.abs(counterSteeringLean) / 90) * counterSteeringTractionDecay;
				if (state.frontTraction < 0) state.frontTraction = 0;
			}
			if (state.frontTraction <= 0 && state.backTraction > 0) state.backTraction -= delta * overTractionLimitTractionRearWheelDecay;
			if (state.backTraction <= 0 && state.frontTraction > 0) state.frontTraction -= delta * overTractionLimitTractionFrontWheelDecay;
		}

		if (!state.isStandBy && state == statePersist) {
			if (bulletWorld != null) {
				if (bulletWorld.sweepBike(prevPosMat, state.pos, sweepHit)) {
					prevPosMat.getTranslation(prevBikePosVec);
					state.pos.getTranslation(currBikePosVec);
					float resolvedX = prevBikePosVec.x + (currBikePosVec.x - prevBikePosVec.x) * sweepHit.hitFraction + sweepHit.hitNormal.x * 0.14f;
					float resolvedZ = prevBikePosVec.z + (currBikePosVec.z - prevBikePosVec.z) * sweepHit.hitFraction + sweepHit.hitNormal.z * 0.14f;
					state.pos.trn(resolvedX - currBikePosVec.x, 0f, resolvedZ - currBikePosVec.z);

					float invDelta = delta > 0f ? 1f / delta : 60f;
					float vx = state.bikeVelo.x * invDelta;
					float vz = state.bikeVelo.z * invDelta;
					float speed = (float) Math.sqrt(vx * vx + vz * vz);
					float vn = vx * sweepHit.hitNormal.x + vz * sweepHit.hitNormal.z;
					float normalSpeed = Math.max(0f, -vn);
					float impactSin = speed > 0.01f ? normalSpeed / speed : 1f;

					if (!state.isCrashed && !sweepHit.isScenery && normalSpeed < 38f && impactSin < 0.42f) {
						float veloDotN = state.bikeVelo.dot(sweepHit.hitNormal);
						if (veloDotN < 0f) {
							state.bikeVelo.sub(tmpVec2.set(sweepHit.hitNormal).scl(veloDotN));
						}
						state.bikeVelo.scl(0.85f);
						state.engineOutput = Math.max(engineOutputMin, state.engineOutput * 0.90f);
						state.leanAngle *= 0.85f;
						state.lean.idt().rotate(0, 0, 1, state.leanAngle);
						rider.setStrength(Math.max(0f, rider.getStrength() - 0.05f));
						fx.addSpark(0.8f, sweepHit.hitPoint.x, 0.8f, sweepHit.hitPoint.z);
						state.glancingContactCount++;
						if (state.glancingSfxCooldown <= 0f) {
							state.glancingSfxCooldown = 0.25f;
							ConfigHelper.vibrate(30);
						}
					} else {
						if (!state.isCrashed) {
							state.isCrashed = true;
							interruptStuntOnCrash(state == statePersist);
						}
						if (rider.state.attached) {
							rider.detach();
						}
						float veloDotN = state.bikeVelo.dot(sweepHit.hitNormal);
						if (veloDotN < 0f) {
							state.bikeVelo.sub(tmpVec2.set(sweepHit.hitNormal).scl(2f * veloDotN)).scl(0.45f);
						} else {
							state.bikeVelo.scl(0.45f);
						}
						if (state.crashSfxCooldown <= 0f) {
							sfx.playCrashSound();
							state.crashSfxCooldown = 0.35f;
						}
					}
				}

				if (!state.isCrashed && rider.state.attached) {
					rider.getTrackeePos(currRiderPos);
					if (bulletWorld.sweepRider(prevRiderPos, currRiderPos, sweepHit)) {
						state.isCrashed = true;
						interruptStuntOnCrash(state == statePersist);
						rider.detach();
						if (state.crashSfxCooldown <= 0f) {
							sfx.playCrashSound();
							state.crashSfxCooldown = 0.35f;
						}
					}
				}
			}

			if (state.frontTraction == 0 && state.backTraction == 0) {
				if (!state.isCrashed) {
					state.isCrashed = true;
					interruptStuntOnCrash(state == statePersist);
				}
				if (rider.state.attached) {
					rider.detach();
				}
			}

			if (!track.isInsideTrack(this) &&
				track.getTrackCollisionVector(this, tmpVec, tmpVec2)) {
				state.pos.getTranslation(tmpVec5);
				state.pos.trn(tmpVec.sub(tmpVec5));
				state.bikeVelo.sub(tmpVec2.scl(2 * tmpVec2.dot(state.bikeVelo))).scl(0.5f);
				if (!state.isCrashed) {
					state.isCrashed = true;
					interruptStuntOnCrash(state == statePersist);
				}
				if (rider.state.attached) {
					rider.detach();
				}
				if (state.crashSfxCooldown <= 0f) {
					sfx.playCrashSound();
					state.crashSfxCooldown = 0.35f;
				}
			}

			if (bulletWorld != null) {
				bulletWorld.updateBikeTransform(state.pos);
				rider.getTrackeePos(currRiderPos);
				bulletWorld.updateRiderTransform(currRiderPos);
			}
		}

		float rotFactor = 720 * (state.engineOutput / 20);
		state.frontWheelRot.rotate(1, 0, 0, rotFactor * delta);
		state.rearWheelRot.rotate(1, 0, 0, rotFactor * delta);

		state.latestCounterSteeringPositionShift = massCenterShift;

		state.isTouchingGround = isOverLean || Math.abs(state.leanAngle) >= leanAngleMaxWhenRunning;
	}

	public void reset() {
		state.isCrashed = false;
		state.isStandBy = true;
		state.frontTraction = 1;
		state.backTraction = 1;
		state.leanAngle = 0;
		state.slideDuration = 0;
		state.isTouchingGround = false;
		state.lean.idt();
		state.engineOutput = engineOutputMin;
		state.bikeVelo.set(0, 0, 0);
		state.crashSfxCooldown = 0;
		state.glancingSfxCooldown = 0;
		state.glancingContactCount = 0;
		state.stuntType = STUNT_NONE;
		state.stuntPhase = PHASE_NONE;
		state.stuntTime = 0;
		state.stuntPitch = 0;
		state.wikangEntrySpeed = 0;
		state.stuntButtonPrev = false;
		state.restHold = false;
		stuntButtonHeld = false;
		fx.clear();
		sfx.clear();
		if (!rider.state.attached)
			rider.attach();
		if (state == statePersist) {
			state.copyTo(stateTmp);
		}
	}

	private void interruptStuntOnCrash(boolean persist) {
		boolean wasStunt = state.stuntType != STUNT_NONE;
		if (wasStunt) {
			if (persist) {
				stuntInterruptCount++;
			}
			endStunt();
		}
		if (persist) bailCombo(wasStunt);
		state.stuntPitch = 0;
	}

	/** Crash or bail: unbanked combo points are lost. */
	private void bailCombo(boolean wasStunt) {
		float lost = combo.onBail();
		if (lost >= 1f && showMarks) {
			showStuntEvent("BAIL! -" + (int) lost);
		} else if (lost >= 1f || wasStunt) {
			showStuntEvent("BAIL!");
		}
	}

	/** Banks any open combo chain, for example at the finish line. */
	public void bankCombo() {
		int mult = combo.getMultiplier();
		float bonus = combo.bank();
		if (bonus >= 1f && showMarks) showStuntEvent("COMBO x" + mult + " +" + (int) bonus);
	}

	public void resetStuntScore() {
		combo.reset();
		wheelieCount = 0;
		wikangCount = 0;
		supermanCount = 0;
		screechCount = 0;
		stuntInterruptCount = 0;
		wikangAbortCount = 0;
		maxWheeliePitch = 0;
		maxWikangPitch = 0;
		stuntEventText = "";
		stuntEventTime = 0;
	}

	/** Live score: banked points plus unbanked combo points at 1x. */
	public int getStuntScore() {
		return combo.getTotal();
	}

	public float getSpeedKmh() {
		return state.isStandBy ? 0 : state.engineOutput * StuntTuning.KMH_PER_OUTPUT;
	}

	/** True when the stunt button would start Superman (speed at or above threshold). */
	public boolean isSupermanSpeed() {
		return !state.isStandBy && state.engineOutput >= bikeClass.supermanThreshold;
	}

	private float getStuntSteeringScale() {
		if (state.stuntType == STUNT_WHEELIE) {
			return bikeClass.handling.wheelieSteering(state.stuntPitch);
		}
		if (state.stuntType == STUNT_SUPERMAN && state.stuntPhase == PHASE_ACTIVE)
			return StuntTuning.supermanSteeringScale;
		return 1f;
	}

	private static float approach(float v, float target, float step) {
		if (v < target) return Math.min(target, v + step);
		if (v > target) return Math.max(target, v - step);
		return v;
	}

	private void addStuntScore(float points) {
		if (state == statePersist) combo.addPoints(points * bikeClass.scoreMultiplier);
	}

	private void showStuntEvent(String text) {
		if (state != statePersist) return;
		stuntEventText = text;
		stuntEventTime = 1.6f;
	}

	private String landedText(String name) {
		if (!showMarks) return name;
		String text = name + " +" + (getStuntScore() - stuntScoreAtStart);
		int chain = combo.getChain();
		return chain >= 2 ? text + "  x" + combo.getMultiplier() : text;
	}

	private void startStunt(int type) {
		state.stuntType = type;
		if (state == statePersist) {
			stuntScoreAtStart = getStuntScore();
			combo.onStuntStart();
			if (type == STUNT_WHEELIE || type == STUNT_SUPERMAN) {
				sfx.playStuntCueSound();
			}
			if (type == STUNT_SUPERMAN) sfx.playAnnouncer(Announcer.Line.SUPERMAN);
			else if (type == STUNT_WHEELIE) sfx.playAnnouncer(Announcer.Line.WHEELIE);
			else if (type == STUNT_WIKANG) sfx.playAnnouncer(Announcer.Line.WIKANG);
		}
		state.stuntPhase = PHASE_ACTIVE;
		state.stuntTime = 0;
	}

	private void endStunt() {
		state.stuntType = STUNT_NONE;
		state.stuntPhase = PHASE_NONE;
		state.stuntTime = 0;
	}

	private void updateStunts(float delta, float meter, float prevEngineOutput) {
		boolean persist = state == statePersist;
		if (persist && stuntEventTime > 0) stuntEventTime = Math.max(0, stuntEventTime - delta);
		boolean button = stuntButtonHeld && !state.isStandBy && !state.isCrashed;
		boolean justPressed = button && !state.stuntButtonPrev;
		state.stuntButtonPrev = button;
		if (meter > 0) state.restHold = false;

		if (state.isCrashed || !rider.state.attached || state.isStandBy) {
			if (state.stuntType != STUNT_NONE) {
				if (persist && state.isCrashed) {
					stuntInterruptCount++;
					bailCombo(true);
				} else if (persist) {
					combo.onStuntAborted();
				}
				endStunt();
			} else if (persist && state.isCrashed && combo.getPending() > 0) {
				bailCombo(false);
			}
			state.stuntPitch = approach(state.stuntPitch, 0, 240f * delta);
			return;
		}

		if (persist && state.stuntType == STUNT_NONE) {
			int mult = combo.getMultiplier();
			float bonus = combo.update(delta);
			if (bonus >= 1f && showMarks) showStuntEvent("COMBO x" + mult + " +" + (int) bonus);
		}

		float strength = rider.getStrength();
		float leanAbs = Math.abs(state.leanAngle);
		float factor = StuntTuning.strengthScoreFactor(strength);
		state.stuntTime += delta;

		switch (state.stuntType) {
		case STUNT_NONE: {
			state.stuntPitch = approach(state.stuntPitch, 0, 120f * delta);
			boolean accelerating = state.engineOutput > prevEngineOutput;
			if (button && state.engineOutput >= bikeClass.supermanThreshold) {
				if (justPressed && leanAbs <= StuntTuning.supermanMaxLean && strength >= StuntTuning.supermanMinStrength) {
					startStunt(STUNT_SUPERMAN);
					if (persist) supermanCount++;
					showStuntEvent("SUPERMAN!");
				}
			} else if (button && meter >= StuntTuning.wheelieMinThrottle && accelerating &&
					leanAbs <= StuntTuning.wheelieMaxLean && strength >= StuntTuning.wheelieMinStrength) {
				startStunt(STUNT_WHEELIE);
				if (persist) wheelieCount++;
				showStuntEvent("WHEELIE!");
			}
			float wikangMinEntry = StuntTuning.wikangMinEntry(engineOutputMax);
			if (state.stuntType == STUNT_NONE &&
				meter <= StuntTuning.wikangMaxBrake &&
				prevEngineOutput >= wikangMinEntry &&
				leanAbs <= StuntTuning.wikangMaxLean &&
				strength >= StuntTuning.wikangMinStrength) {
				startStunt(STUNT_WIKANG);
				state.wikangEntrySpeed = prevEngineOutput;
				if (persist) {
					sfx.playScreechSound();
					screechCount++;
				}
				showStuntEvent("WIKANG!");
			}
			break;
		}
		case STUNT_WHEELIE: {
			if (state.stuntPhase == PHASE_ACTIVE) {
				if (!button || meter <= 0 || strength <= 0.02f) {
					state.stuntPhase = PHASE_RECOVER;
				} else {
					float target = StuntTuning.wheelieMaxPitch * (0.6f + 0.4f * strength);
					state.stuntPitch = approach(state.stuntPitch, target, bikeClass.handling.wheelieLiftRate * delta);
					rider.setStrength(Math.max(0, strength - StuntTuning.wheelieStrengthDrain * delta));
					addStuntScore(StuntTuning.wheelieScoreRate * factor * delta * (state.stuntPitch / StuntTuning.wheelieMaxPitch));
					if (persist) maxWheeliePitch = Math.max(maxWheeliePitch, state.stuntPitch);
				}
			}
			if (state.stuntPhase == PHASE_RECOVER) {
				state.stuntPitch = approach(state.stuntPitch, 0, bikeClass.handling.wheelieRecoveryRate * delta);
				if (state.stuntPitch <= 0.01f) {
					state.stuntPitch = 0;
					if (persist && combo.onWheelieLanded()) {
						if (combo.getChain() >= 2) sfx.playAnnouncer(Announcer.Line.COMBO);
						showStuntEvent(landedText("WHEELIE"));
					}
					endStunt();
				}
			}
			break;
		}
		case STUNT_SUPERMAN: {
			state.stuntPitch = approach(state.stuntPitch, 0, 120f * delta);
			if (state.stuntPhase == PHASE_ACTIVE) {
				if (!button || strength <= StuntTuning.supermanAutoReturnStrength) {
					state.stuntPhase = PHASE_RECOVER;
					state.stuntTime = 0;
				} else {
					rider.setStrength(Math.max(0, strength - StuntTuning.supermanStrengthDrain * delta));
					addStuntScore(StuntTuning.supermanScoreRate * factor * delta);
				}
			} else if (state.stuntTime >= StuntTuning.supermanPoseOutTime) {
				if (persist) { combo.onStuntLanded(); if (combo.getChain() >= 2) sfx.playAnnouncer(Announcer.Line.COMBO); }
				showStuntEvent(landedText("SUPERMAN"));
				endStunt();
			}
			break;
		}
		case STUNT_WIKANG: {
			if (meter > StuntTuning.wikangAbortBrake) {
				if (persist) {
					wikangAbortCount++;
					combo.onStuntAborted();
				}
				endStunt();
				break;
			}
			float target = -StuntTuning.wikangMaxPitch * Math.min(1f, state.engineOutput / 30f);
			state.stuntPitch = approach(state.stuntPitch, target, StuntTuning.wikangPitchRate * delta);
			if (persist) maxWikangPitch = Math.max(maxWikangPitch, -state.stuntPitch);
			if (state.engineOutput <= 0.5f) {
				state.engineOutput = 0;
				state.restHold = true;
				state.stuntPitch = 0;
				addStuntScore(StuntTuning.wikangBaseScore * factor * (state.wikangEntrySpeed / engineOutputMax));
				rider.setStrength(Math.max(0, strength - StuntTuning.wikangStrengthCost));
				if (persist) wikangCount++;
				if (persist) { combo.onStuntLanded(); if (combo.getChain() >= 2) sfx.playAnnouncer(Announcer.Line.COMBO); }
				showStuntEvent(landedText("WIKANG"));
				endStunt();
			}
			break;
		}
		default:
			endStunt();
			break;
		}
	}

	public void go() {
		if (state.isCrashed || !state.isStandBy)
			return;
		state.isStandBy = false;
	}

	public void standBy() {
		if (state.isCrashed || state.isStandBy)
			return;
		state.isStandBy = true;
		state.frontTraction = 1;
		state.backTraction = 1;
		state.engineOutput = engineOutputMin;
		state.bikeVelo.set(0, 0, 0);
	}

	public float getEngineOutputPercentage() {
		float p = (state.engineOutput - engineOutputMin) / (engineOutputMax - engineOutputMin);
		if (p < 0)
			p = 0;
		return p;
	}

	@Override
	public void getTrackeePos(Vector3 vec) {
		state.pos.getTranslation(vec);
	}

	@Override
	public void setLastTrackSegment(TrackSegment ts) {
		state.lastTrackSegment = ts;
	}

	@Override
	public TrackSegment getLastTrackSegment() {
		return state.lastTrackSegment;
	}

	private float lastBackfireSize = 0;

	private class SFXBackfireReporter implements MotorcycleSFX.BackfireReporter {
		@Override
		public void reportBackfire(float size) {
			lastBackfireSize = size;
		}
	}

	private final BackfireFXPosition backfireFXPosition = new BackfireFXPosition();

	private class BackfireFXPosition implements MotorcycleFX.DynamicFXPosition {
		@Override
		public void getPosition(Vector3 vec) {
			vec.set(backfirePos);
			vec.mul(state.lean);
			vec.mul(state.pos);
		}
	}

	private final Matrix4 tmpMat5 = new Matrix4();
	private final Vector3 tmpVec3 = new Vector3();

	private void updateFX(float delta) {
		float speedRatio = Math.min(1, state.bikeVelo.len2());
		if (state.frontTraction < 1) {
			tmpMat5.set(state.pos);
			tmpVec3.set(0, 0, 0);
			tmpVec3.mul(frontWheelPos);
			tmpMat5.translate(tmpVec3.x, 0, tmpVec3.z);
			tmpMat5.getTranslation(tmpVec3);
			fx.addSmoke(((1 - state.frontTraction) * 4 + ((float) Math.random() - 0.5f)) * speedRatio,
					tmpVec3.x + 2 * ((float) Math.random() - 0.5f) * speedRatio,
					tmpVec3.y + (float) Math.random() * speedRatio,
					tmpVec3.z + 2 * ((float) Math.random() - 0.5f) * speedRatio);
		}
		if (state.backTraction < 1) {
			tmpMat5.set(state.pos);
			tmpVec3.set(0, 0, 0);
			tmpVec3.mul(rearWheelPos);
			tmpMat5.translate(tmpVec3.x, 0, tmpVec3.z);
			tmpMat5.getTranslation(tmpVec3);
			fx.addSmoke(((1 - state.backTraction) * 4 + ((float) Math.random() - 0.5f)) * speedRatio,
					tmpVec3.x + 2 * ((float) Math.random() - 0.5f) * speedRatio,
					tmpVec3.y + (float) Math.random() * speedRatio,
					tmpVec3.z + 2 * ((float) Math.random() - 0.5f) * speedRatio);
		}
		if (state.isTouchingGround) {
			tmpVec3.set(0, massCenterHeight, 0);
			tmpVec3.mul(state.lean);
			tmpVec3.y = 0;
			tmpVec3.mul(state.pos);
			fx.addSpark(((float) Math.random() + 0.5f) * speedRatio,
					tmpVec3.x + 2 * ((float) Math.random() - 0.5f) * speedRatio,
					tmpVec3.y + (float) Math.random() * speedRatio,
					tmpVec3.z + 2 * ((float) Math.random() - 0.5f) * speedRatio);
		}
		if (lastBackfireSize > 0) {
			fx.addBackfire(2 * lastBackfireSize, backfireFXPosition);
			lastBackfireSize = 0;
		}
		updateExhaust(delta);
		fx.update(delta);
	}

	private MotorcycleFX.ExhaustProfile exhaustProfile;
	private boolean exhaustLowQuality = false;
	private float exhaustAccumulator = 0;
	private float exhaustPrevOutput = 0;

	/** Emits per-bike exhaust wisps from the tailpipe: heavier on throttle, Kapcai also at idle. */
	private void updateExhaust(float delta) {
		if (exhaustProfile == null || delta <= 0) {
			exhaustProfile = MotorcycleFX.exhaustProfileFor(bikeClass);
			exhaustLowQuality = ConfigHelper.getEffectsQuality() == ConfigHelper.EffectsQuality.LOW;
			exhaustPrevOutput = state.engineOutput;
			return;
		}
		float throttle = getEngineAndBrakeMeter();
		boolean accelerating = state.engineOutput > exhaustPrevOutput + 0.01f;
		exhaustPrevOutput = state.engineOutput;
		if (state.isCrashed || !rider.state.attached) return;
		float rate;
		if (throttle > 0.3f && accelerating) {
			rate = exhaustProfile.ratePerSecond * Math.min(1f, throttle);
		} else {
			rate = exhaustProfile.idleRatePerSecond;
		}
		if (exhaustLowQuality) rate *= 0.5f;
		if (rate <= 0) return;
		exhaustAccumulator += rate * delta;
		int puffs = Math.min(4, (int) exhaustAccumulator);
		exhaustAccumulator -= puffs;
		if (puffs == 0) return;
		backfireFXPosition.getPosition(tmpVec3);
		float sizeScale = 0.8f + 0.4f * Math.max(0f, throttle);
		for (int i = 0; i < puffs; i++) {
			float jx = ((float) Math.random() - 0.5f) * 0.25f;
			float jz = ((float) Math.random() - 0.5f) * 0.25f;
			fx.addExhaust(exhaustProfile, sizeScale, tmpVec3.x + jx, tmpVec3.y, tmpVec3.z + jz,
					((float) Math.random() - 0.5f) * 0.8f, ((float) Math.random() - 0.5f) * 0.8f);
		}
	}

	public void dispose() {
		fx.dispose();
		sfx.dispose();
	}
}
