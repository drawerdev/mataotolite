package io.github.drawerdev.musicplayer.lite.device;

import android.annotation.TargetApi;
import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

public final class MusicHome {

    private static final String ALIAS_CLASS = "io.github.drawerdev.musicplayer.lite.MusicHomeAlias";

    private MusicHome() {}

    private static ComponentName alias(Context context) {
        return new ComponentName(context.getPackageName(), ALIAS_CLASS);
    }

    public static boolean isEnabled(Context context) {
        return context.getPackageManager().getComponentEnabledSetting(alias(context))
                == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    public static void setEnabled(Context context, boolean enabled) {
        context.getPackageManager().setComponentEnabledSetting(
                alias(context),
                enabled ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
        );
    }

    public static boolean isDefaultHome(Context context) {
        if (!isEnabled(context)) return false;
        if (Build.VERSION.SDK_INT >= 29) {
            Boolean held = Api29RoleHelper.isDefaultHome(context);
            if (held != null) return held;
        }
        String pkg = resolveDefaultHomePackage(context);
        return context.getPackageName().equals(pkg);
    }

    public static String resolveDefaultHomePackage(Context context) {
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo resolved = context.getPackageManager().resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
        if (resolved != null && resolved.activityInfo != null) {
            return resolved.activityInfo.packageName;
        }
        return null;
    }

    public static boolean needsClearDefaultOnLegacy(Context context) {
        if (Build.VERSION.SDK_INT >= 21) return false;
        String resolvedPkg = resolveDefaultHomePackage(context);
        return resolvedPkg != null
                && !"android".equals(resolvedPkg)
                && !context.getPackageName().equals(resolvedPkg);
    }

    public static Intent chooseHomeIntent(Context context) {
        if (Build.VERSION.SDK_INT >= 29) {
            Intent roleIntent = Api29RoleHelper.createRequestRoleIntent(context);
            if (roleIntent != null) return roleIntent;
        }
        return homeSettingsIntent(context);
    }

    public static Intent homeSettingsIntent(Context context) {
        if (Build.VERSION.SDK_INT >= 21) {
            return new Intent("android.settings.HOME_SETTINGS");
        }
        String resolvedPkg = resolveDefaultHomePackage(context);
        if (resolvedPkg != null && !"android".equals(resolvedPkg) && !context.getPackageName().equals(resolvedPkg)) {
            if (Build.VERSION.SDK_INT >= 9) {
                return new Intent("android.settings.APPLICATION_DETAILS_SETTINGS",
                        Uri.fromParts("package", resolvedPkg, null));
            }
            return new Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS);
        }
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
    }

    public static Intent fallbackSettingsIntent() {
        return new Intent(Settings.ACTION_SETTINGS);
    }

    @TargetApi(29)
    private static final class Api29RoleHelper {
        static Boolean isDefaultHome(Context context) {
            try {
                RoleManager rm = (RoleManager) context.getSystemService(Context.ROLE_SERVICE);
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    return rm.isRoleHeld(RoleManager.ROLE_HOME);
                }
            } catch (Throwable ignored) {
            }
            return null;
        }

        static Intent createRequestRoleIntent(Context context) {
            try {
                RoleManager rm = (RoleManager) context.getSystemService(Context.ROLE_SERVICE);
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                    return rm.createRequestRoleIntent(RoleManager.ROLE_HOME);
                }
            } catch (Throwable ignored) {
            }
            return null;
        }
    }
}
