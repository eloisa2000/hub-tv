package app.hub;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Todas las apps. Mantener OK (o la tecla Menu) deja ponerla en el inicio, sacarla o desinstalarla. */
public final class AppsActivity extends Activity {
    private List<Apps.App> apps = new ArrayList<>();
    private Config config;
    private File archivo;
    private GridView grilla;
    private float u; // un punto del lienzo de 1366
    private TextView ayuda;
    private AlertDialog dialogo;
    /** La que se mando a desinstalar. */
    private Apps.App saliendo;

    private final BaseAdapter lista = new BaseAdapter() {
        @Override public int getCount() { return apps.size(); }
        @Override public Object getItem(int i) { return apps.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View v, ViewGroup g) {
            TextView t = (TextView) v;
            if (t == null) {
                t = new TextView(AppsActivity.this);
                t.setGravity(Gravity.CENTER_HORIZONTAL);
                t.setTextColor(Color.WHITE);
                t.setTypeface(VistaHub.letra(AppsActivity.this, Lapiz.SEMI));
                t.setTextSize(0, 22 * u);
                t.setMaxLines(1);
                t.setEllipsize(TextUtils.TruncateAt.END);
                t.setPadding(px(12), px(20), px(12), px(16));
                t.setCompoundDrawablePadding(px(12));
            }
            Apps.App a = apps.get(i);
            t.setText(config.esFavorita(a.id) ? "★ " + a.nombre : a.nombre);
            BitmapDrawable d = a.icono == null ? null : new BitmapDrawable(getResources(), a.icono);
            if (d != null) d.setBounds(0, 0, px(80), px(80));
            t.setCompoundDrawables(null, d, null, null);
            return t;
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        u = getResources().getDisplayMetrics().widthPixels / 1366f;
        archivo = new File(getFilesDir(), "hub.properties");
        config = Config.cargar(archivo);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(0xFF0A0A0A);
        col.setPadding(px(56), px(36), px(56), 0);
        final TextView t = ayuda = new TextView(this);
        t.setText("Buscando apps…");
        t.setTextColor(0xD9FFFFFF);
        t.setTypeface(VistaHub.letra(this, Lapiz.MEDIA));
        t.setTextSize(0, 26 * u);
        t.setPadding(px(8), 0, 0, px(20));
        col.addView(t);
        grilla = new GridView(this);
        grilla.setNumColumns(5);
        grilla.setHorizontalSpacing(px(14));
        grilla.setVerticalSpacing(px(14));
        grilla.setPadding(px(8), px(8), px(8), px(40));
        grilla.setClipToPadding(false);
        GradientDrawable con = new GradientDrawable();
        con.setColor(0xFF2C2C2E);
        con.setCornerRadius(px(20));
        con.setStroke(px(5), Color.WHITE);
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{}, con);
        grilla.setSelector(s);
        grilla.setAdapter(lista);
        grilla.setOnItemClickListener((g, v, i, id) -> {
            try { Apps.abrir(this, apps.get(i).id); }
            catch (Exception e) { aviso("No pude abrir " + apps.get(i).nombre + "."); }
        });
        grilla.setOnItemLongClickListener((g, v, i, id) -> { opciones(i); return true; });
        col.addView(grilla, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(col);
        cargar();
    }

    private void cargar() {
        final int tam = px(80);
        new Thread(() -> {
            final List<Apps.App> l = Apps.todas(this, tam);
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                int i = grilla.getSelectedItemPosition();
                apps = l;
                lista.notifyDataSetChanged();
                ayuda.setText("Mantén OK sobre una app para ponerla en el inicio o desinstalarla");
                grilla.requestFocus();
                if (i > 0) grilla.setSelection(Math.min(i, l.size() - 1));
            });
        }, "hub-apps").start();
    }

    @Override protected void onDestroy() {
        if (dialogo != null) dialogo.dismiss();
        super.onDestroy();
    }

    private void opciones(final int i) {
        final Apps.App a = apps.get(i);
        final String paquete = a.id.split("/")[0];
        final boolean fija = Apps.deLaTv(this, paquete);
        String[] op = {config.esFavorita(a.id) ? "Sacar del inicio" : "Poner en el inicio", fija ? "Viene con la TV: ver en Ajustes" : "Desinstalar"};
        dialogo = new AlertDialog.Builder(this).setTitle(a.nombre).setItems(op, (d, n) -> {
            if (n == 0) { alternar(a); return; }
            try {
                if (fija) { startActivity(Apps.detalles(paquete)); return; }
                saliendo = a;
                // La TV muestra su propia pregunta antes de borrar nada.
                startActivityForResult(new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", paquete, null)).putExtra(Intent.EXTRA_RETURN_RESULT, true), 1);
            } catch (RuntimeException e) {
                aviso("Esta TV no deja abrir esa pantalla.");
            }
        }).show();
    }

    @Override protected void onActivityResult(int pedido, int r, Intent i) {
        Apps.App a = saliendo;
        saliendo = null;
        String paquete = a == null ? "" : a.id.split("/")[0];
        if (a == null || Apps.instalada(this, paquete)) return; // se arrepintio, o la TV no pudo
        aviso(a.nombre + " se desinstaló");
        if (config.olvidar(paquete)) guardar();
        cargar();
    }

    @Override public boolean onKeyDown(int k, KeyEvent e) {
        if (k != KeyEvent.KEYCODE_MENU) return super.onKeyDown(k, e);
        if (e.getRepeatCount() == 0 && grilla.getSelectedItemPosition() >= 0) opciones(grilla.getSelectedItemPosition());
        return true;
    }

    private void alternar(Apps.App a) {
        if (!config.alternar(a.id)) { aviso("Ya hay " + Config.MAX_FAVORITAS + " apps en el inicio. Saca una primero."); return; }
        if (guardar()) aviso(a.nombre + (config.esFavorita(a.id) ? " quedó en el inicio" : " ya no está en el inicio"));
        lista.notifyDataSetChanged();
    }

    private boolean guardar() {
        try { config.guardar(archivo); return true; }
        catch (Exception e) { aviso("No pude guardar el cambio."); return false; }
    }

    private void aviso(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }

    private int px(float n) { return Math.round(n * u); }
}
