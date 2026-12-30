package app.hub;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * El teclado que instalo el usuario (LeanKeyboard). Android no deja que una app cambie el teclado sola: el hub solo
 * puede darse cuenta de que cambio y abrir la pantalla justa para volver a ponerlo.
 */
final class Teclado {
    final String id, nombre;

    private Teclado(String id, String nombre) { this.id = id; this.nombre = nombre; }

    private static InputMethodManager imm(Context x) { return (InputMethodManager) x.getSystemService(Context.INPUT_METHOD_SERVICE); }

    static String enUso(Context x) { return String.valueOf(Settings.Secure.getString(x.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD)); }

    static boolean deLaTv(ApplicationInfo a) { return (a.flags & ApplicationInfo.FLAG_SYSTEM) != 0; }

    /** El instalado que se uso la ultima vez; si no se sabe, LeanKeyboard. Null si no hay ninguno. */
    static Teclado propio(Context x) {
        String usado = enUso(x), ultimo = Inicio.prefs(x).getString("teclado", "");
        InputMethodInfo r = null;
        for (InputMethodInfo i : imm(x).getInputMethodList()) {
            if (deLaTv(i.getServiceInfo().applicationInfo)) continue;
            if (i.getId().equals(usado)) { r = i; if (!usado.equals(ultimo)) Inicio.prefs(x).edit().putString("teclado", usado).apply(); break; }
            if (i.getId().equals(ultimo) || r == null && i.getId().contains("leankey")) r = i;
        }
        return r == null ? null : new Teclado(r.getId(), String.valueOf(r.loadLabel(x.getPackageManager())));
    }

    boolean puesto(Context x) { return id.equals(enUso(x)); }

    boolean activado(Context x) {
        for (InputMethodInfo i : imm(x).getEnabledInputMethodList()) if (i.getId().equals(id)) return true;
        return false;
    }

    static void elegir(Context x) { imm(x).showInputMethodPicker(); }

    /** Los que vienen con la TV, tambien los inhabilitados. */
    static List<ApplicationInfo> deFabrica(Context x) {
        List<ApplicationInfo> r = new ArrayList<>();
        Set<String> vistos = new HashSet<>();
        for (ResolveInfo i : x.getPackageManager().queryIntentServices(new Intent("android.view.InputMethod"), PackageManager.MATCH_DISABLED_COMPONENTS))
            if (deLaTv(i.serviceInfo.applicationInfo) && vistos.add(i.serviceInfo.packageName)) r.add(i.serviceInfo.applicationInfo);
        return r;
    }
}
