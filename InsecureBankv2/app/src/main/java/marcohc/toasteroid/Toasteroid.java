package com.marcohc.toasteroid;

import android.app.Activity;
import android.widget.Toast;

public class Toasteroid {

    public enum STYLES {
        SUCCESS,
        ERROR,
        WARNING,
        INFO
    }

    public static final int LENGTH_SHORT = Toast.LENGTH_SHORT;
    public static final int LENGTH_LONG = Toast.LENGTH_LONG;

    public static void show(final Activity activity,
                            final String message,
                            STYLES style,
                            final int duration) {

        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(
                    activity,
                    message,
                    duration
                ).show();
            }
        });
    }
}