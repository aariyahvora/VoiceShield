package com.example.sample1;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.telephony.TelephonyManager;
import android.util.Log;

public class CallReceiver extends BroadcastReceiver {

    private static final String TAG = "VoiceShield";

    @Override
    public void onReceive(Context context, Intent intent) {

        Log.d(TAG, "📞 PHONE STATE RECEIVED");

        String state = intent.getStringExtra(TelephonyManager.EXTRA_STATE);
        if (state == null) return;

        // 📞 CALL ANSWERED
        if (state.equals(TelephonyManager.EXTRA_STATE_OFFHOOK)) {

            Log.d(TAG, "🚀 CALL DETECTED → START SERVICE");

            Intent serviceIntent = new Intent(context, VoiceShieldService.class);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent);
            } else {
                context.startService(serviceIntent);
            }
        }

        // 📵 CALL ENDED
        if (state.equals(TelephonyManager.EXTRA_STATE_IDLE)) {

            Log.d(TAG, "🛑 CALL ENDED → STOP SERVICE");

            Intent stopIntent = new Intent(context, VoiceShieldService.class);
            context.stopService(stopIntent);
        }
    }
}