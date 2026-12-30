package app.hub;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.provider.Settings;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Apps instaladas. Cada una se identifica como "paquete/clase"; tambien se acepta solo el paquete. */
final class Apps {
    static final class App {
        final String id, nombre;
        final Bitmap icono;

        App(String id, String nombre, Bitmap icono) { this.id = id; this.nombre = nombre; this.icono = icono; }
    }

    private Apps() { }

    static ComponentName componente(Context x, String id) {
        PackageManager pm = x.getPackageManager();
        try {
            if (id.contains("/")) {
                ComponentName n = ComponentName.unflattenFromString(id);
                return n != null && pm.getActivityInfo(n, 0).isEnabled() ? n : null;
            }
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
        Intent i = pm.getLeanbackLaunchIntentForPackage(id);
        if (i == null) i = pm.getLaunchIntentForPackage(id);
        return i == null ? null : i.getComponent();
    }

    /** null si ya no esta instalada. */
    static App leer(Context x, String id, int tam) {
        ComponentName n = componente(x, id);
        if (n == null) return null;
        PackageManager pm = x.getPackageManager();
        try {
            String t = String.valueOf(pm.getActivityInfo(n, 0).loadLabel(pm)).trim();
            return new App(id, t.isEmpty() ? n.getPackageName() : Pantalla.sinTienda(t), dibujo(pm.getActivityIcon(n), tam));
        } catch (Exception | OutOfMemoryError e) {
            return new App(id, n.getPackageName(), null);
        }
    }

    static List<App> todas(Context x, int tam) {
        PackageManager pm = x.getPackageManager();
        Set<String> vistas = new HashSet<>();
        List<App> r = new ArrayList<>();
        for (String cat : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            Set<String> antes = new HashSet<>(vistas);
            for (ResolveInfo i : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) {
                String paquete = i.activityInfo.packageName;
                // Una app con version para TV no se repite con su version de telefono.
                if (paquete.equals(x.getPackageName()) || antes.contains(paquete)) continue;
                vistas.add(paquete);
                App a = leer(x, new ComponentName(paquete, i.activityInfo.name).flattenToString(), tam);
                boolean repetida = false;
                for (App o : r) repetida |= a != null && o.id.equals(a.id);
                if (a != null && !repetida) r.add(a);
            }
        }
        final Collator orden = Collator.getInstance(new Locale("es"));
        Collections.sort(r, (a, b) -> orden.compare(a.nombre, b.nombre));
        return r;
    }

    static void abrir(Context x, String id) {
        ComponentName n = componente(x, id);
        if (n == null) throw new IllegalStateException("Esa app ya no está instalada");
        x.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(id.contains("/") ? Intent.CATEGORY_LAUNCHER : Intent.CATEGORY_LEANBACK_LAUNCHER)
                .setComponent(n).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
    }

    /** Las que vienen con la TV no se pueden desinstalar. */
    static boolean deLaTv(Context x, String paquete) {
        try { return (x.getPackageManager().getApplicationInfo(paquete, 0).flags & ApplicationInfo.FLAG_SYSTEM) != 0; }
        catch (PackageManager.NameNotFoundException e) { return false; }
    }

    static boolean instalada(Context x, String paquete) {
        try { x.getPackageManager().getPackageInfo(paquete, 0); return true; }
        catch (PackageManager.NameNotFoundException e) { return false; }
    }

    /** La ficha de la app en los ajustes de la TV. */
    static Intent detalles(String paquete) { return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", paquete, null)); }

    private static Bitmap dibujo(Drawable d, int tam) {
        Bitmap b = Bitmap.createBitmap(tam, tam, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, tam, tam);
        d.draw(new Canvas(b));
        return b;
    }
}
