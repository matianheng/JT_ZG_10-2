package com.hndl.ui;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import com.hndl.ui.activity.MainActivity;
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Intent it = new Intent(c, MainActivity.class);
        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(it);
    }
}
