package ua.com.merchik.merchik.Activities.ToolbarActivity;

import android.annotation.SuppressLint;
import android.content.Context;
import android.location.Location;
import android.location.LocationManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.core.location.LocationListenerCompat;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Utils.LocationFixPolicy;
import ua.com.merchik.merchik.Utils.LocationUtils;
import ua.com.merchik.merchik.Utils.MockLocationGuard;

/** One foreground request, independent of the visit's continuous tracking listener. */
public final class ToolbarLocationRequest implements LocationListenerCompat {
    private static final long TIMEOUT_MS = 30_000L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeout = () -> finish(null);
    private final Set<String> providers = new HashSet<>();
    private final Context context;
    private final LocationManager manager;
    private final Consumer<Location> result;
    private long startedAtNanos;
    private boolean finished;

    public ToolbarLocationRequest(Context context, Consumer<Location> result) {
        this.context = context;
        this.manager = context.getSystemService(LocationManager.class);
        this.result = result;
    }

    public void start() {
        startedAtNanos = SystemClock.elapsedRealtimeNanos();
        if (manager == null || !LocationUtils.hasLocationPermission(context)) {
            finish(null);
            return;
        }
        listen(LocationManager.GPS_PROVIDER);
        listen(LocationManager.NETWORK_PROVIDER);
        if (providers.isEmpty()) finish(null);
        else handler.postDelayed(timeout, TIMEOUT_MS);
    }

    @SuppressLint("MissingPermission")
    private void listen(String provider) {
        if (!LocationUtils.isProviderEnabled(manager, provider)) return;
        try {
            manager.requestLocationUpdates(provider, 0L, 0f, this, Looper.getMainLooper());
            providers.add(provider);
        } catch (SecurityException | IllegalArgumentException e) {
            Globals.writeToMLOG("WARNING", "ToolbarLocationRequest/" + provider, e.toString());
        }
    }

    @Override
    public void onLocationChanged(@NonNull Location fix) {
        // A provider may deliver its cached fix first, even with a zero minimum interval.
        if (finished || !providers.contains(fix.getProvider())) return;
        if (!LocationFixPolicy.measuredDuringRequest(startedAtNanos,
                fix.getElapsedRealtimeNanos(), SystemClock.elapsedRealtimeNanos())) return;
        if (fix.isFromMockProvider() || MockLocationGuard.isActive(context)) {
            finish(null);
        } else if (Globals.locationRejection(fix, System.currentTimeMillis()) == null) {
            finish(fix);
        }
    }

    @Override
    public void onProviderDisabled(@NonNull String provider) {
        providers.remove(provider);
        if (providers.isEmpty()) finish(null);
    }

    private void finish(Location fix) {
        if (finished) return;
        cancel();
        result.accept(fix);
    }

    public void cancel() {
        finished = true;
        handler.removeCallbacks(timeout);
        if (manager == null) return;
        try {
            manager.removeUpdates(this);
        } catch (SecurityException | IllegalArgumentException e) {
            Globals.writeToMLOG("WARNING", "ToolbarLocationRequest/cancel", e.toString());
        }
    }
}
