package com.aionv.planner;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import androidx.car.app.CarAppService;
import androidx.car.app.CarContext;
import androidx.car.app.Screen;
import androidx.car.app.Session;
import androidx.car.app.hardware.CarHardwareManager;
import androidx.car.app.hardware.common.CarValue;
import androidx.car.app.hardware.common.OnCarDataAvailableListener;
import androidx.car.app.hardware.info.*;
import androidx.car.app.model.*;
import androidx.car.app.validation.HostValidator;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

public final class ProbeService extends CarAppService {
    @Override public HostValidator createHostValidator() {
        return new HostValidator.Builder(this)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build();
    }

    @Override public Session onCreateSession() {
        return new Session() {
            @Override public Screen onCreateScreen(Intent intent) {
                return new Readings(getCarContext());
            }
        };
    }

    @SuppressWarnings("UnsafeOptInUsageError")
    private static final class Readings extends Screen implements DefaultLifecycleObserver {
        private final Handler ui = new Handler(Looper.getMainLooper());
        private final List<Runnable> cleanup = new ArrayList<>();
        private int token;
        private boolean pending;
        private final Runnable refresh = () -> {
            pending = false;
            if (live()) invalidate();
        };

        Readings(CarContext context) {
            super(context);
            getLifecycle().addObserver(this);
        }

        private boolean live() {
            return Probe.active && token == Probe.generation;
        }

        private void show(int i, String text) {
            if (!live() || text.equals(Probe.rows[i])) return;
            Probe.rows[i] = text;
            if (!pending) {
                pending = true;
                ui.postDelayed(refresh, 1000);
            }
        }

        private void read(int i, CarValue<?> v) {
            show(i, v == null ? "Missing" :
                    Probe.format(i, v.getStatus(), v.getValue(), System.currentTimeMillis()));
        }

        private void subscribe(int i, Runnable add, Runnable remove) {
            String problem;
            try {
                if (ContextCompat.checkSelfPermission(getCarContext(), Probe.ACCESS[Probe.GROUP[i]])
                        != PackageManager.PERMISSION_GRANTED) throw new SecurityException();
                add.run();
                cleanup.add(remove);
                return;
            } catch (SecurityException denied) {
                problem = "Permission needed on phone";
            } catch (UnsupportedOperationException unsupported) {
                problem = "Unsupported";
            } catch (RuntimeException error) {
                problem = "Listener failed";
            }
            show(i, problem);
            if (i == 0) show(1, problem);
        }

        @Override public void onStart(LifecycleOwner owner) {
            token = Probe.begin();
            final int session = token;
            Executor main = command -> ui.post(() -> {
                if (Probe.active && session == Probe.generation) command.run();
            });
            CarInfo info;
            try {
                info = getCarContext().getCarService(CarHardwareManager.class).getCarInfo();
            } catch (RuntimeException unavailable) {
                for (int i=0; i<5; i++) show(i, "Hardware API unavailable");
                return;
            }
            OnCarDataAvailableListener<EnergyLevel> energy = data -> {
                if (session != Probe.generation) return;
                read(0, data.getBatteryPercent());
                read(1, data.getRangeRemainingMeters());
            };
            // In 1.4 the misnamed getter already returns km (renamed in 1.8).
            OnCarDataAvailableListener<Mileage> mileage = data -> {
                if (session == Probe.generation) read(2, data.getOdometerMeters());
            };
            OnCarDataAvailableListener<Speed> speed = data -> {
                if (session != Probe.generation) return;
                CarValue<Float> display = data.getDisplaySpeedMetersPerSecond();
                read(3, display.getStatus() == CarValue.STATUS_SUCCESS && display.getValue() != null
                        ? display : data.getRawSpeedMetersPerSecond());
            };
            OnCarDataAvailableListener<EvStatus> port = data -> {
                if (session == Probe.generation) read(4, data.getEvChargePortConnected());
            };
            subscribe(0, () -> info.addEnergyLevelListener(main, energy), () -> info.removeEnergyLevelListener(energy));
            subscribe(2, () -> info.addMileageListener(main, mileage), () -> info.removeMileageListener(mileage));
            subscribe(3, () -> info.addSpeedListener(main, speed), () -> info.removeSpeedListener(speed));
            subscribe(4, () -> info.addEvStatusListener(main, port), () -> info.removeEvStatusListener(port));
            ui.postDelayed(() -> {
                for (int i=0; i<5; i++) if ("Waiting for car".equals(Probe.rows[i])) show(i, "No response");
            }, 15000);
            invalidate();
        }

        @Override public void onStop(LifecycleOwner owner) {
            if (live()) Probe.active = false;
            ui.removeCallbacksAndMessages(null);
            pending = false;
            for (Runnable remove : cleanup) {
                try { remove.run(); } catch (RuntimeException disconnected) { /* Host already gone. */ }
            }
            cleanup.clear();
        }

        @Override public Template onGetTemplate() {
            ItemList.Builder list = new ItemList.Builder();
            for (int i=0; i<5; i++) {
                list.addItem(new Row.Builder().setTitle(Probe.LABEL[i])
                        .addText(live() ? Probe.rows[i] : "Waiting for session").build());
            }
            return new ListTemplate.Builder().setTitle("Aion V · Vehicle test")
                    .setHeaderAction(Action.APP_ICON).setSingleList(list.build()).build();
        }
    }
}
