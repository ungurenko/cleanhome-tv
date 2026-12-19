package com.gathin.tvhome;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Toast;

/** Lets the user change HOME through the system UI, without shell or privileged permissions. The picker is translucent
 *  on Android 14 (permissioncontroller), so this stays behind it as a black backdrop: over Home, its text sat on the
 *  tiles. */
public class HomeSettingsActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }

    private boolean left;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) { left = true; return; }
        int hint = HomeRole.openPicker(this);
        if (hint == 0) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        Toast.makeText(this, getString(hint, getString(R.string.app_name)), Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        left = true;
    }

    /** Back from the picker: this screen was only the backdrop. */
    @Override
    protected void onResume() {
        super.onResume();
        if (left) finish();
    }
}
