package com.gathin.tvhome;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.provider.Settings;

/** Opens the system UI for choosing the default Home without shell or privileged permissions. */
final class HomeRole {
    private HomeRole() {}

    /** Whether this launcher is the TV's Home right now. */
    static boolean isDefault(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                RoleManager role = context.getSystemService(RoleManager.class);
                if (role != null && role.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    return role.isRoleHeld(RoleManager.ROLE_HOME);
                }
            } catch (Throwable ignored) {
            }
        }
        ResolveInfo resolved = context.getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY);
        return resolved != null && context.getPackageName().equals(resolved.activityInfo.packageName);
    }

    /** True when the TV has any system screen that can change the default Home. */
    static boolean available(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                RoleManager role = context.getSystemService(RoleManager.class);
                if (role != null && role.isRoleAvailable(RoleManager.ROLE_HOME)) return true;
            } catch (Throwable ignored) {
            }
        }
        return settingsIntent(context, Settings.ACTION_HOME_SETTINGS) != null
                || settingsIntent(context, Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS) != null
                || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q;
    }

    /**
     * Opens the system's Home picker: the Default home app screen when the TV has one (a tap applies
     * at once, unlike the Android 10+ role dialog where Cancel is focused first), otherwise the
     * HOME role request. Returns the toast string id to explain what to press, or 0 when the TV has
     * neither.
     */
    static int openPicker(Activity activity) {
        Intent settings = settingsIntent(activity, Settings.ACTION_HOME_SETTINGS);
        if (settings == null) settings = settingsIntent(activity, Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS);
        if (settings != null) {
            try {
                activity.startActivity(settings);
                return R.string.home_settings_help;
            } catch (ActivityNotFoundException | SecurityException ignored) {
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                RoleManager role = activity.getSystemService(RoleManager.class);
                if (role != null && role.isRoleAvailable(RoleManager.ROLE_HOME)
                        && !role.isRoleHeld(RoleManager.ROLE_HOME)) {
                    activity.startActivityForResult(
                            role.createRequestRoleIntent(RoleManager.ROLE_HOME), 9001);
                    return R.string.home_role_help;
                }
            } catch (Throwable ignored) {
            }
        } else {
            // Android 9 TV has neither the role manager nor a HOME_SETTINGS screen: its resolver
            // still shows the Home chooser with an Always button when started directly.
            try {
                Intent chooser = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                        .setClassName("android", "com.android.internal.app.ResolverActivity");
                activity.startActivity(chooser);
                return R.string.home_resolver_help;
            } catch (ActivityNotFoundException | SecurityException ignored) {
            }
        }
        return 0;
    }

    private static Intent settingsIntent(Context context, String action) {
        Intent intent = new Intent(action);
        // Declared in <queries> (AndroidManifest.xml), or package visibility hides it on Android 11+.
        if (context.getPackageManager().resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) == null) return null;
        return intent;
    }
}
