package app.hub;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.lang.reflect.InvocationTargetException;
import java.util.Arrays;
import java.util.List;

/** Cambia la entrada de la TV y abre la pantalla de TV del fabricante. Es el mismo codigo de los iconos HDMI. */
public final class EntradaActivity extends Activity {
    private static final String SERVICIO = "com.cvte.tv.api.impl";
    private static final long ESPERA_MS = 10000;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private HandlerThread hilo;
    private Handler fondo;
    private String destino;
    private volatile Object api;
    private boolean enlazado, cerrada;

    private final Runnable demora = new Runnable() {
        @Override public void run() { error("La TV no respondio a tiempo.", null); }
    };

    private final ServiceConnection conexion = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, final IBinder binder) {
            fondo.post(new Runnable() { @Override public void run() { preparar(binder); } });
        }

        @Override public void onServiceDisconnected(ComponentName n) { api = null; }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        destino = String.valueOf(getIntent().getStringExtra("destino"));
        if (!Arrays.asList(Config.DESTINOS).contains(destino)) destino = "menu";
        setTitle(getIntent().getStringExtra("titulo"));
        hilo = new HandlerThread("entradas");
        hilo.start();
        fondo = new Handler(hilo.getLooper());
        conectar();
    }

    @Override protected void onDestroy() {
        cerrada = true;
        ui.removeCallbacksAndMessages(null);
        desconectar();
        hilo.quitSafely();
        super.onDestroy();
    }

    private void conectar() {
        desconectar();
        columna(destino.equals("menu") ? "Buscando entradas..." : "Abriendo " + getTitle() + "...", null);
        ui.postDelayed(demora, ESPERA_MS);
        try {
            enlazado = true;
            Intent i = new Intent("com.cvte.tv.api.TV_API_SERVICE").setPackage(SERVICIO);
            if (!getApplicationContext().bindService(i, conexion, Context.BIND_AUTO_CREATE))
                error("Esta TV no deja usar su servicio de entradas.", null);
        } catch (Exception e) {
            error("No pude conectar con el servicio de entradas.", e);
        }
    }

    private void desconectar() {
        if (!enlazado) return;
        enlazado = false;
        try { getApplicationContext().unbindService(conexion); } catch (IllegalArgumentException ignored) { }
    }

    /** En segundo plano: las llamadas a la TV pueden tardar. */
    private void preparar(IBinder binder) {
        try {
            api = clase("com.cvte.tv.api.aidl.ITvApiManager$Stub").getMethod("asInterface", IBinder.class).invoke(null, binder);
            final List<Cvte.Fuente> fuentes = Cvte.listar(api);
            if (destino.equals("menu")) {
                ui.post(new Runnable() { @Override public void run() { menu(fuentes); } });
                return;
            }
            Cvte.Fuente f = Cvte.elegir(fuentes, destino);
            if (f == null) errorDesdeFondo("La TV no informa la entrada " + getTitle() + ".\nEntradas que informa: " + fuentes, null);
            else cambiar(f);
        } catch (Throwable e) {
            errorDesdeFondo("No pude leer las entradas de la TV.", e);
        }
    }

    private Class<?> clase(String nombre) throws Exception {
        try {
            return Class.forName(nombre);
        } catch (ClassNotFoundException e) {
            // Si el firmware no la comparte con todas las apps, se toma del propio servicio de la TV.
            return createPackageContext(SERVICIO, CONTEXT_INCLUDE_CODE | CONTEXT_IGNORE_SECURITY).getClassLoader().loadClass(nombre);
        }
    }

    private void cambiar(final Cvte.Fuente f) {
        try {
            Cvte.cambiar(api, f.id);
            ui.post(new Runnable() { @Override public void run() { abrirTv(); } });
        } catch (Throwable e) {
            errorDesdeFondo("No pude cambiar a " + f + ".", e);
        }
    }

    private void abrirTv() {
        ui.removeCallbacks(demora);
        if (cerrada) return;
        try {
            // La accion MAIN es obligatoria: sin ella esta pantalla del fabricante puede cerrarse sola.
            startActivity(new Intent(Intent.ACTION_MAIN)
                    .setClassName("com.cvte.tv.androidsetting", "com.cvte.tv.androidsetting.TvSettingActivity")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
        } catch (Exception e) {
            error("No pude abrir la pantalla de TV.", e);
        }
    }

    private void menu(List<Cvte.Fuente> fuentes) {
        ui.removeCallbacks(demora);
        if (cerrada) return;
        if (fuentes.isEmpty()) { error("La TV no informo ninguna entrada.", null); return; }
        LinearLayout col = columna("Elige una entrada", null);
        for (final Cvte.Fuente f : fuentes) {
            boton(col, f.titulo(), new View.OnClickListener() {
                @Override public void onClick(View v) {
                    columna("Abriendo " + f.titulo() + "...", null);
                    ui.postDelayed(demora, ESPERA_MS);
                    fondo.post(new Runnable() { @Override public void run() { cambiar(f); } });
                }
            });
        }
        TextView datos = new TextView(this);
        datos.setText("Datos tecnicos: " + fuentes);
        datos.setTextColor(Color.GRAY);
        datos.setTextSize(12);
        col.addView(datos);
        col.getChildAt(1).requestFocus();
    }

    private void errorDesdeFondo(final String texto, final Throwable e) {
        ui.post(new Runnable() { @Override public void run() { error(texto, e); } });
    }

    private void error(String texto, Throwable e) {
        ui.removeCallbacks(demora);
        if (cerrada) return;
        if (e instanceof InvocationTargetException && e.getCause() != null) e = e.getCause();
        LinearLayout col = columna(texto, e == null ? "Sin mas detalles." : "Detalle: " + e);
        boton(col, "Reintentar", new View.OnClickListener() {
            @Override public void onClick(View v) { conectar(); }
        });
        boton(col, "Abrir TV sin cambiar de entrada", new View.OnClickListener() {
            @Override public void onClick(View v) { abrirTv(); }
        });
        col.getChildAt(2).requestFocus();
    }

    private LinearLayout columna(String titulo, String detalle) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        int m = px(32);
        col.setPadding(m, m, m, m);
        TextView t = new TextView(this);
        t.setText(titulo);
        t.setTextColor(Color.WHITE);
        t.setTextSize(26);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, 0, 0, px(16));
        col.addView(t);
        if (detalle != null) {
            TextView d = new TextView(this);
            d.setText(detalle);
            d.setTextColor(Color.LTGRAY);
            d.setTextSize(16);
            d.setPadding(0, 0, 0, px(16));
            col.addView(d);
        }
        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        s.setBackgroundColor(0xFF0A0A0A);
        s.addView(col);
        setContentView(s);
        return col;
    }

    private void boton(LinearLayout col, String texto, View.OnClickListener accion) {
        Button b = new Button(this);
        b.setText(texto);
        b.setAllCaps(false);
        b.setTextSize(22);
        b.setOnClickListener(accion);
        col.addView(b, new LinearLayout.LayoutParams(px(420), LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private int px(int dp) { return Math.round(dp * getResources().getDisplayMetrics().density); }
}
