/*
 * Rempit! - Fork of Motoman by Marco Wong (https://github.com/mammalwong/motoman)
 * Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)
 * Licensed under the GNU General Public License v3.0 (see LICENSE).
 */

package net.mypapit.rempit;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import com.badlogic.gdx.Gdx;
import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.nearby.Nearby;
import com.google.android.gms.nearby.connection.AdvertisingOptions;
import com.google.android.gms.nearby.connection.ConnectionInfo;
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback;
import com.google.android.gms.nearby.connection.ConnectionResolution;
import com.google.android.gms.nearby.connection.ConnectionsClient;
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes;
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo;
import com.google.android.gms.nearby.connection.DiscoveryOptions;
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback;
import com.google.android.gms.nearby.connection.Payload;
import com.google.android.gms.nearby.connection.PayloadCallback;
import com.google.android.gms.nearby.connection.PayloadTransferUpdate;
import com.google.android.gms.nearby.connection.Strategy;

import net.mypapit.rempit.net.RaceLink;

/**
 * Links two phones with Google Nearby Connections. This is the only class that uses Google's
 * library. The game calls it on the game thread; everything here runs on the main thread, and
 * answers go back to the game thread.
 */
final class NearbyLink implements RaceLink {
	private static final String SERVICE = "net.mypapit.rempit.race";
	private static final Strategy STRATEGY = Strategy.P2P_POINT_TO_POINT;
	private static final int PERMISSION_REQUEST = 4107;
	private static final String TAG = "REMPIT_NEARBY";
	private static final int LAST_WORDS_MS = 400;

	private final Activity activity;
	private final Handler main = new Handler(Looper.getMainLooper());
	private volatile Listener listener;
	/** Goes up on every stop, so callbacks from an earlier attempt are ignored. */
	private volatile int attempt;

	// Main thread only.
	private String name = "Rider", peer, peerName;
	private boolean hosting;
	private int permissionAttempt = -1;
	private boolean started;
	/** Payloads on their way out. Changed on the main thread, counted from the game thread. */
	private final Set<Long> outgoing = ConcurrentHashMap.newKeySet();

	NearbyLink(Activity activity) {
		this.activity = activity;
	}

	private ConnectionsClient client() {
		return Nearby.getConnectionsClient(activity);
	}

	@Override
	public String unavailableReason() {
		return GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(activity) == ConnectionResult.SUCCESS
				? null : "Multiplayer needs an up-to-date Google Play services on this phone.";
	}

	@Override
	public void setListener(Listener l) {
		listener = l;
	}

	@Override
	public void host(String riderName) {
		begin(riderName, true);
	}

	@Override
	public void search(String riderName) {
		begin(riderName, false);
	}

	private void begin(String riderName, boolean asHost) {
		int mine = attempt;
		activity.runOnUiThread(() -> {
			if (mine != attempt) return;
			// Ends the previous attempt now if it is still sending its goodbye.
			shutDown();
			name = riderName;
			hosting = asHost;
			List<String> missing = missingPermissions();
			if (missing.isEmpty()) {
				start(mine);
			} else {
				permissionAttempt = mine;
				activity.requestPermissions(missing.toArray(new String[0]), PERMISSION_REQUEST);
			}
		});
	}

	private List<String> missingPermissions() {
		List<String> wanted = new ArrayList<>();
		if (Build.VERSION.SDK_INT >= 31) {
			wanted.add(Manifest.permission.BLUETOOTH_ADVERTISE);
			wanted.add(Manifest.permission.BLUETOOTH_CONNECT);
			wanted.add(Manifest.permission.BLUETOOTH_SCAN);
		}
		if (Build.VERSION.SDK_INT >= 33) {
			wanted.add(Manifest.permission.NEARBY_WIFI_DEVICES);
		} else {
			wanted.add(Manifest.permission.ACCESS_COARSE_LOCATION);
			wanted.add(Manifest.permission.ACCESS_FINE_LOCATION);
		}
		if (Build.VERSION.SDK_INT >= 37) wanted.add(Manifest.permission.ACCESS_LOCAL_NETWORK);
		wanted.removeIf(p -> activity.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED);
		return wanted;
	}

	/** Call from the activity's onRequestPermissionsResult. */
	void onPermissionResult(int request) {
		if (request != PERMISSION_REQUEST) return;
		int mine = permissionAttempt;
		permissionAttempt = -1;
		if (mine != attempt) return;
		if (missingPermissions().isEmpty()) start(mine);
		else tell(mine, l -> l.onProblem(Problem.PERMISSION, ""));
	}

	private void start(int mine) {
		started = true;
		if (hosting) {
			client().startAdvertising(name, SERVICE, connection(mine),
					new AdvertisingOptions.Builder().setStrategy(STRATEGY).build())
					.addOnFailureListener(e -> failed(mine, e));
		} else {
			client().startDiscovery(SERVICE, new EndpointDiscoveryCallback() {
				@Override
				public void onEndpointFound(String id, DiscoveredEndpointInfo info) {
					tell(mine, l -> l.onFound(id, info.getEndpointName()));
				}

				@Override
				public void onEndpointLost(String id) {
					tell(mine, l -> l.onLost(id));
				}
			}, new DiscoveryOptions.Builder().setStrategy(STRATEGY).build())
					.addOnFailureListener(e -> failed(mine, e));
		}
	}

	@Override
	public void connect(String id) {
		int mine = attempt;
		activity.runOnUiThread(() -> {
			if (mine != attempt) return;
			// Searching while connecting makes the connection slower and less reliable.
			client().stopDiscovery();
			client().requestConnection(name, id, connection(mine)).addOnFailureListener(e -> failed(mine, e));
		});
	}

	private ConnectionLifecycleCallback connection(int mine) {
		return new ConnectionLifecycleCallback() {
			@Override
			public void onConnectionInitiated(String id, ConnectionInfo info) {
				if (mine != attempt || peer != null && !peer.equals(id)) {
					client().rejectConnection(id);
					return;
				}
				peer = id;
				peerName = info.getEndpointName();
				String digits = info.getAuthenticationDigits();
				tell(mine, l -> l.onConfirm(info.getEndpointName(), digits));
			}

			@Override
			public void onConnectionResult(String id, ConnectionResolution result) {
				if (mine != attempt || !id.equals(peer)) return;
				int code = result.getStatus().getStatusCode();
				if (code == ConnectionsStatusCodes.STATUS_OK) {
					if (hosting) client().stopAdvertising();
					Gdx.app.log(TAG, "connected to " + peerName);
					tell(mine, Listener::onConnected);
				} else {
					Problem problem = code == ConnectionsStatusCodes.STATUS_CONNECTION_REJECTED
							? Problem.REJECTED : Problem.FAILED;
					tell(mine, l -> l.onProblem(problem, ConnectionsStatusCodes.getStatusCodeString(code)));
				}
			}

			@Override
			public void onDisconnected(String id) {
				if (mine == attempt && id.equals(peer)) tell(mine, Listener::onDisconnected);
			}
		};
	}

	private PayloadCallback payloads(int mine) {
		return new PayloadCallback() {
			@Override
			public void onPayloadReceived(String id, Payload payload) {
				long received = RaceLink.now();
				byte[] data = payload.getType() == Payload.Type.BYTES ? payload.asBytes() : null;
				if (data != null) tell(mine, l -> l.onMessage(data, received));
			}

			@Override
			public void onPayloadTransferUpdate(String id, PayloadTransferUpdate update) {
				if (update.getStatus() != PayloadTransferUpdate.Status.IN_PROGRESS) outgoing.remove(update.getPayloadId());
			}
		};
	}

	@Override
	public void confirm(boolean accept) {
		int mine = attempt;
		activity.runOnUiThread(() -> {
			if (mine != attempt || peer == null) return;
			if (accept) client().acceptConnection(peer, payloads(mine)).addOnFailureListener(e -> failed(mine, e));
			else client().rejectConnection(peer);
		});
	}

	@Override
	public void send(byte[] data) {
		// No attempt check: a goodbye is sent just before stop, which runs after it on the main thread.
		activity.runOnUiThread(() -> {
			if (peer == null) return;
			Payload payload = Payload.fromBytes(data);
			outgoing.add(payload.getId());
			client().sendPayload(peer, payload).addOnFailureListener(e -> outgoing.remove(payload.getId()));
		});
	}

	@Override
	public int pending() {
		return outgoing.size();
	}

	@Override
	public void stop() {
		int mine = ++attempt;
		activity.runOnUiThread(() -> {
			if (mine == attempt) finishSending(mine, LAST_WORDS_MS);
		});
	}

	/** Waits a moment for a goodbye to go out, or the other phone would report a lost connection. */
	private void finishSending(int mine, int left) {
		if (mine != attempt) return;
		if (outgoing.isEmpty() || left <= 0) shutDown();
		else main.postDelayed(() -> finishSending(mine, left - 50), 50);
	}

	/** Main thread. Also call when the activity is destroyed. */
	void shutDown() {
		main.removeCallbacksAndMessages(null);
		if (!started) return;
		started = false;
		peer = peerName = null;
		outgoing.clear();
		client().stopAdvertising();
		client().stopDiscovery();
		client().stopAllEndpoints();
	}

	private void failed(int mine, Exception e) {
		int code = e instanceof ApiException ? ((ApiException) e).getStatusCode() : ConnectionsStatusCodes.STATUS_ERROR;
		String detail = ConnectionsStatusCodes.getStatusCodeString(code);
		Gdx.app.error(TAG, "failed: " + detail, e);
		Problem problem;
		switch (code) {
		case ConnectionsStatusCodes.STATUS_RADIO_ERROR:
		case ConnectionsStatusCodes.MISSING_SETTING_LOCATION_MUST_BE_ON:
			problem = Problem.RADIO;
			break;
		default:
			problem = Problem.FAILED;
		}
		tell(mine, l -> l.onProblem(problem, detail));
	}

	private interface Call {
		void on(Listener l);
	}

	private void tell(int mine, Call call) {
		Gdx.app.postRunnable(() -> {
			Listener l = listener;
			if (mine == attempt && l != null) call.on(l);
		});
	}
}
