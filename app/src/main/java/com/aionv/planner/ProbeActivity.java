package com.aionv.planner;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.*;

public final class ProbeActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final TextView[] values = new TextView[5];
    private final Button[] grants = new Button[3];
    private final String[] topics = {"Battery, range and charge port", "Odometer", "Speed"};
    private LinearLayout body;
    private TextView status;

    private TextView line(String text, int size, boolean bold) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(size);
        label.setTextColor(bold ? 0xff124c3c : 0xff263932);
        if (bold) label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setPadding(0, bold ? 22 : 6, 0, 6);
        body.addView(label);
        return label;
    }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        ScrollView scroll = new ScrollView(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = (int)(20 * getResources().getDisplayMetrics().density);
        body.setPadding(pad,pad,pad,pad);
        body.setBackgroundColor(0xfff5f6ef);
        scroll.addView(body);
        setContentView(scroll);
        line("Android Auto test",26,true);
        status = line("",16,false);
        for (int i=0; i<5; i++) {
            line(Probe.LABEL[i],17,true);
            values[i] = line("",17,false);
        }
        line("Vehicle access",21,true);
        line("While parked, allow each reading below. These permissions let Android Auto share vehicle readings during the test. No GPS or trip logging.",15,false);
        for (int i=0; i<3; i++) {
            final int index = i;
            Button button = new Button(this);
            button.setAllCaps(false);
            button.setOnClickListener(v -> requestPermissions(new String[]{Probe.ACCESS[index]},index+1));
            grants[i]=button;
            body.addView(button);
        }
        line("Connect to the car",21,true);
        line("For an in-car test, install through Google Play internal sharing or testing. A direct APK may be hidden by Android Auto. Connect your phone and open Aion V Tracker 2.2 on the car display. Reopen it after changing permissions.",16,false);
        line("Wait 15 seconds. Times show when readings arrived in Jamaica time. Plugged in does not confirm charging. This screen holds only the latest test in memory until the app process closes.",15,false);
        Button back = new Button(this);
        back.setText("Return to Tracker");
        back.setOnClickListener(v -> finish());
        body.addView(back);
    }

    private final Runnable update = new Runnable() {
        @Override public void run() {
            boolean tested = Probe.started != 0;
            status.setText(!tested ? "No car app session yet. Vehicle support is unknown."
                    : (Probe.active ? "Car screen active" : "Last session · offline")
                    + " · started " + Probe.clock(Probe.started));
            for (int i=0; i<5; i++) {
                String value=Probe.rows[i];
                if (!tested) value="No session";
                else if (!Probe.active && "Waiting for car".equals(value)) value="Session ended without data";
                values[i].setText(value);
            }
            for (int i=0; i<3; i++) {
                boolean allowed=checkSelfPermission(Probe.ACCESS[i]) == PackageManager.PERMISSION_GRANTED;
                grants[i].setEnabled(!allowed);
                grants[i].setText((allowed ? "Allowed · " : "Allow · ")+topics[i]);
            }
            ui.postDelayed(this,1000);
        }
    };
    @Override protected void onResume() { super.onResume(); update.run(); }
    @Override protected void onPause() { ui.removeCallbacks(update); super.onPause(); }
}
