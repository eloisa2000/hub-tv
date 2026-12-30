package app.hub;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

/** Que la TV parta en el hub: como pantalla de inicio elegida y, por si acaso, abriendolo al terminar de encender. */
final class Inicio {
    private Inicio() { }

    static SharedPreferences prefs(Context x) { return x.getSharedPreferences("arranque", Context.MODE_PRIVATE); }

    static Intent casa() { return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); }

    static boolean alEncender(Context x) { return prefs(x).getBoolean("encender", true); }

    private static ResolveInfo actual(Context x) { return x.getPackageManager().resolveActivity(casa(), PackageManager.MATCH_DEFAULT_ONLY); }

    static boolean esElHub(Context x) {
        ResolveInfo r = actual(x);
        return r != null && r.activityInfo.packageName.equals(x.getPackageName());
    }

    /** Nombre del launcher que la TV tiene fijo; null si no hay ninguno y pregunta cada vez. */
    static String fijo(Context x) {
        ResolveInfo r = actual(x);
        return r == null || r.activityInfo.packageName.equals("android") ? null : String.valueOf(r.loadLabel(x.getPackageManager()));
    }

    /**
     * Hace que la TV pregunte cual launcher usar. Android olvida el que estaba fijo cuando aparece uno nuevo, asi que
     * por un instante se muestra un segundo acceso al hub ("app.hub.Otro"); al abrirse la lista ya no esta.
     */
    static void preguntar(Context x) {
        PackageManager pm = x.getPackageManager();
        ComponentName otro = new ComponentName(x, "app.hub.Otro");
        pm.setComponentEnabledSetting(otro, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
        try { x.startActivity(casa()); }
        finally { pm.setComponentEnabledSetting(otro, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP); }
    }
}
