package net.mypapit.rempit;

import com.badlogic.gdx.Gdx;

public class MainMotorcycle extends Motorcycle {
	private static IMeshContext mainBodyModelMeshContext;
	private static IMeshContext mainFrontWheelModelMeshContext;
	private static IMeshContext mainRearWheelModelMeshContext;

	public static void initResource() {
		ObjLoaderEx objLoader = new ObjLoaderEx();
		LegacyModel mainBodyModel = objLoader.loadObj(Gdx.files.internal("data/bikeBody.obj"), true);
		StaticModelTextureFilterConfigManager.add(mainBodyModel);
		mainBodyModelMeshContext = MeshOptimized.globalStaticMesh.add(mainBodyModel);

		LegacyModel mainFrontWheelModel = objLoader.loadObj(Gdx.files.internal("data/bikeFrontWheel.obj"), true);
		StaticModelTextureFilterConfigManager.add(mainFrontWheelModel);
		mainFrontWheelModelMeshContext = MeshOptimized.globalStaticMesh.add(mainFrontWheelModel);

		LegacyModel mainRearWheelModel = objLoader.loadObj(Gdx.files.internal("data/bikeRearWheel.obj"), true);
		StaticModelTextureFilterConfigManager.add(mainRearWheelModel);
		mainRearWheelModelMeshContext = MeshOptimized.globalStaticMesh.add(mainRearWheelModel);
	}

	public static void disposeResource() {
		mainBodyModelMeshContext = null;
		mainFrontWheelModelMeshContext = null;
		mainRearWheelModelMeshContext = null;
	}

	public MainMotorcycle(Track track, IMotorcycleInputMeters inputMeters) {
		this(track, inputMeters, ConfigHelper.BikeClass.SUPERBIKE_1000);
	}

	public MainMotorcycle(Track track, IMotorcycleInputMeters inputMeters, ConfigHelper.BikeClass bikeClass) {
		super(track, inputMeters);

		this.bikeClass = bikeClass != null ? bikeClass : ConfigHelper.BikeClass.SUPERBIKE_1000;
		this.engineOutputMax = this.bikeClass.maxEngineOutput;
		this.engineOutputAdjust = this.bikeClass.accelRate;
		float s = this.bikeClass.visualScale;
		this.shadowScale = s;

		this.bodyModelMeshContext = mainBodyModelMeshContext;
		this.frontWheelModelMeshContext = mainFrontWheelModelMeshContext;
		this.rearWheelModelMeshContext = mainRearWheelModelMeshContext;

		final float zAdjust = 0.95f;
		this.bodyPos.idt().translate(0, zAdjust * s, 0).scale(s, s, s);
		this.frontWheelPos.idt().translate(0, zAdjust * s, 2.35f * s).scale(s, s, s);
		this.rearWheelPos.idt().translate(0, (zAdjust + 0.05f) * s, -2.4f * s).scale(s, s, s);
		// Keep ridePos pure translation so Rider.detach() stays orthonormal.
		this.ridePos.idt().translate(0, (zAdjust + 1.6f) * s, -1f * s);
		this.backfirePos.set(0, (zAdjust + 2.14038f) * s, -2.74571f * s);
		this.massCenterHeight = (zAdjust + 1.75f) * s;
		this.leanAngleMaxWhenRunning = 55;
		this.leanAngleMaxWhenRunningRenderHeightShift = 0.07f;
		this.leanAngleMaxWhenCrashedRenderHeightShift = 0.7f;
		this.leanAngleSafe = 30;
	}
}
