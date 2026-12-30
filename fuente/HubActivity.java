package app.hub;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputFilter;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Pantalla de inicio de la TV. */
public final class HubActivity extends Activity implements VistaHub.Acciones {
    private static final long MIN = 60000, CADA_FOTO = 20000, CLIMA_CADA = 30 * MIN, CLIMA_REINTENTO = 5 * MIN, CLIMA_VENCE = 3 * 60 * MIN;
    /** Pasado este tiempo mostrando fotos, la TV puede volver a su ahorro de energia normal. */
    private static final long ENCENDIDA_MAX = 2 * 60 * MIN;
    private static final int SALVAS = 3;
    private static final String NUVIO = "com.nuvio.tv.lite";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private ExecutorService disco, red;
    private File archivo;
    private Config config = new Config();
    private VistaHub vista;
    private boolean visible, seguro, pidiendoClima;
    private long ultimoIntento;
    private int nFoto, pedidoFoto;
    /** Que fondo esta puesto; null si lo que hay en pantalla es una foto del salvapantalla, o nada. */
    private String puesto;
    private AlertDialog dialogo;

    // Fijo entre una copia de esta pantalla y otra: al elegir el hub como inicio, Android puede crear una nueva.
    private static HubActivity actual;
    private static boolean usado, preguntoInicio, preguntoTeclado, salio;
    private static final int NADA = 0, INICIO = 1, TECLADO = 2;
    /** Que se mando a elegir en otra pantalla, para revisar como quedo al volver. */
    private static int pendiente, intentos;

    /** Al terminar de encender: el hub ya esta a la vista, o ya se abrio algo desde aqui. */
    static boolean noInterrumpir() { return usado || actual != null && actual.visible; }

    private final BroadcastReceiver minuto = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            vista.invalidate();
            if (Intent.ACTION_TIME_TICK.equals(i.getAction())) revisarClima();
        }
    };
    private final BroadcastReceiver paquetes = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { cargarApps(); }
    };
    private final Runnable empezarMarco = this::empezarMarco;
    private final Runnable otraFoto = this::otraFoto;
    private final Runnable revisarTv = this::revisarTv;
    private final Runnable dejarApagar = () -> getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    private final Runnable arranqueBueno = () -> prefs().edit().putInt("arranques", 0).apply();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (actual != null) actual.finishAndRemoveTask(); // una sola copia: cada una guarda su fondo en memoria
        actual = this;
        // Si se cayo tres veces seguidas al partir, parte sin fotos, sin clima y sin iconos.
        int n = prefs().getInt("arranques", 0);
        seguro = n >= 3;
        prefs().edit().putInt("arranques", n + 1).commit();
        ui.postDelayed(arranqueBueno, 10000);
        archivo = new File(getFilesDir(), "hub.properties");
        disco = Executors.newSingleThreadExecutor();
        red = Executors.newSingleThreadExecutor();
        vista = new VistaHub(this, this);
        setContentView(vista);
        vista.requestFocus();
        if (seguro) aviso("El hub se cerró varias veces. Partió en modo simple, sin fotos ni clima.");
    }

    private SharedPreferences prefs() { return Inicio.prefs(this); }

    @Override protected void onStart() {
        super.onStart();
        visible = true;
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(minuto, f);
        f = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(paquetes, f);
        recargar();
    }

    @Override protected void onResume() {
        super.onResume();
        actividad();
        ui.removeCallbacks(revisarTv);
        ui.postDelayed(revisarTv, 1500); // despues de dibujar, para no demorar el inicio
    }

    @Override protected void onPause() {
        salio = true;
        ui.removeCallbacks(empezarMarco);
        ui.removeCallbacks(revisarTv);
        super.onPause();
    }

    /** Al salir suelta las fotos del salvapantalla; el fondo (2 MB) queda, para volver al inicio sin un parpadeo negro. */
    @Override protected void onStop() {
        visible = false;
        unregisterReceiver(minuto);
        unregisterReceiver(paquetes);
        terminarMarco();
        pedidoFoto++;
        if (puesto == null) vista.foto = vista.borrosa = null;
        super.onStop();
    }

    /** Si a la TV le falta memoria mientras se ve otra cosa, tambien suelta el fondo. */
    @Override public void onTrimMemory(int nivel) {
        super.onTrimMemory(nivel);
        if (visible || vista == null || nivel < TRIM_MEMORY_MODERATE) return;
        vista.foto = vista.borrosa = null;
        puesto = null;
    }

    @Override public void onWindowFocusChanged(boolean con) {
        super.onWindowFocusChanged(con);
        if (con && !vista.marco) actividad(); // se cerro un cuadro de dialogo: vuelve a contar para el marco
    }

    @Override protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        arranqueBueno.run(); // se cerro en orden, no fue una caida
        if (dialogo != null) dialogo.dismiss();
        if (actual == this) actual = null;
        disco.shutdown();
        red.shutdown();
        super.onDestroy();
    }

    /** Boton Home estando ya en el inicio. */
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        if (dialogo != null) dialogo.dismiss();
        actividad();
        vista.foco = 0;
        vista.invalidate();
    }

    @Override public void onBackPressed() {
        // Como pantalla de inicio no hay adonde volver; si se abrio como una app cualquiera, se cierra.
        if (getIntent() == null || !getIntent().hasCategory(Intent.CATEGORY_HOME)) super.onBackPressed();
    }

    private void recargar() {
        disco.execute(() -> {
            final Config c = Config.cargar(archivo);
            ui.post(() -> {
                if (!visible) return;
                if (c.lat != config.lat || c.lon != config.lon) { vista.clima = null; ultimoIntento = 0; }
                config = c;
                vista.ciudad = c.ciudad;
                // Mientras se leen las apps ya se puede usar todo lo demas.
                if (vista.botones.isEmpty() && c.esFavorita(NUVIO)) vista.poner(Pantalla.botones(vista, c, Collections.singletonList(new String[]{NUVIO, "Nuvio"})));
                cargarApps();
                cargarFondo();
                revisarClima();
                actividad();
            });
        });
    }

    private void cargarApps() {
        final Config c = config;
        final List<String> ids = new ArrayList<>(c.favoritas);
        disco.execute(() -> {
            final List<Apps.App> l = new ArrayList<>();
            for (String id : ids) {
                Apps.App a = Apps.leer(this, id, seguro ? 1 : 96);
                if (a != null) l.add(a);
            }
            ui.post(() -> {
                if (!visible || c != config) return;
                vista.iconos.clear();
                List<String[]> pares = new ArrayList<>();
                for (Apps.App a : l) {
                    pares.add(new String[]{a.id, Pantalla.nombreApp(a.id, a.nombre)});
                    if (a.icono != null && !seguro) vista.iconos.put(a.id, a.icono);
                }
                vista.poner(Pantalla.botones(vista, c, pares));
            });
        });
    }

    // ---- Fondo y salvapantalla

    private interface Origen { InputStream abrir() throws IOException; }

    private Origen incluida(String n) { return () -> getResources().openRawResource(getResources().getIdentifier(n, "raw", getPackageName())); }

    private void cargarFondo() {
        final File mia = new File(getFilesDir(), Config.ARCHIVO_MIA);
        boolean propia = config.fondo.equals(Config.MIA) && mia.isFile();
        String cual = config.fondo.equals(Config.MIA) ? Config.FONDOS[0] : config.fondo;
        String clave = propia ? Config.MIA + mia.lastModified() : cual;
        if (clave.equals(puesto)) return;
        cargarFoto(propia ? () -> new FileInputStream(mia) : incluida("fondo_" + cual), clave);
    }

    /** clave: null para el salvapantalla. */
    private void cargarFoto(final Origen o, final String clave) {
        if (seguro) return;
        final int pedido = ++pedidoFoto;
        disco.execute(() -> {
            Bitmap b = null, d = null;
            float v = 0;
            try {
                BitmapFactory.Options p = new BitmapFactory.Options();
                p.inJustDecodeBounds = true;
                try (InputStream in = o.abrir()) { BitmapFactory.decodeStream(in, null, p); }
                p.inSampleSize = 1;
                while (p.outWidth / (p.inSampleSize * 2) >= 1280 || (long) p.outWidth * p.outHeight / (p.inSampleSize * p.inSampleSize) > 4000000L) p.inSampleSize *= 2;
                p.inJustDecodeBounds = false;
                p.inPreferredConfig = Bitmap.Config.RGB_565; // la mitad de memoria
                try (InputStream in = o.abrir()) { b = BitmapFactory.decodeStream(in, null, p); }
                if (b != null) {
                    final Bitmap f = b;
                    Pantalla.Imagen im = (y, l) -> f.getPixels(l, 0, f.getWidth(), 0, y, f.getWidth(), 1);
                    v = Pantalla.velo(Pantalla.claridad(im, f.getWidth(), f.getHeight(), clave == null), clave == null);
                    d = Bitmap.createBitmap(Pantalla.borrosa(im, f.getWidth(), f.getHeight()), Pantalla.BW, Pantalla.BH, Bitmap.Config.ARGB_8888);
                }
            } catch (IOException | RuntimeException | OutOfMemoryError ignored) { }
            final Bitmap lista = b, borrosa = d;
            final float velo = v;
            ui.post(() -> {
                if (!visible || pedido != pedidoFoto) return;
                if (lista == null && clave != null && clave.startsWith(Config.MIA)) { cargarFoto(incluida("fondo_" + Config.FONDOS[0]), Config.FONDOS[0]); return; }
                if (lista == null && clave == null) return; // foto danada: sigue la anterior, no una pantalla negra
                vista.foto = lista;
                vista.borrosa = borrosa;
                vista.velo = velo;
                puesto = lista == null ? null : clave;
                vista.invalidate();
            });
        });
    }

    /** Cualquier tecla o toque: sale del marco y vuelve a contar los minutos. */
    @Override public void actividad() {
        if (vista.marco) { terminarMarco(); cargarFondo(); }
        ui.removeCallbacks(empezarMarco);
        if (visible && config.marco > 0 && !seguro) ui.postDelayed(empezarMarco, config.marco * MIN);
    }

    private void empezarMarco() {
        if (!visible || !hasWindowFocus()) return;
        vista.marco = true;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ui.postDelayed(dejarApagar, ENCENDIDA_MAX);
        otraFoto();
    }

    private void otraFoto() {
        final File[] l = Servidor.fotos(getFilesDir());
        int n = nFoto++;
        // Sin fotos propias, se turnan rincones de la lamina.
        if (l.length == 0) cargarFoto(incluida("salva_" + (n % SALVAS + 1)), null);
        else cargarFoto(() -> new FileInputStream(l[n % l.length]), null);
        if (l.length != 1) ui.postDelayed(otraFoto, CADA_FOTO);
    }

    private void terminarMarco() {
        ui.removeCallbacks(otraFoto);
        ui.removeCallbacks(dejarApagar);
        dejarApagar.run();
        if (vista.marco) pedidoFoto++; // una foto que venia en camino ya no debe quedar de fondo
        vista.marco = false;
        vista.invalidate();
    }

    // ---- Clima

    private void revisarClima() {
        long ahora = System.currentTimeMillis();
        if (vista.clima != null && Math.abs(ahora - vista.clima.pedido) > CLIMA_VENCE) { vista.clima = null; vista.invalidate(); }
        if (seguro || pidiendoClima || config.ciudad.isEmpty() || Math.abs(ahora - ultimoIntento) < CLIMA_REINTENTO
                || (vista.clima != null && Math.abs(ahora - vista.clima.pedido) < CLIMA_CADA)) return;
        pidiendoClima = true;
        ultimoIntento = ahora;
        final Config c = config;
        red.execute(() -> {
            Clima r = null;
            try { r = Clima.pedir(c.lat, c.lon); } catch (Exception ignored) { } // sin internet: se reintenta solo
            final Clima nuevo = r;
            ui.post(() -> {
                pidiendoClima = false;
                if (c.lat != config.lat || c.lon != config.lon) { if (visible) revisarClima(); return; }
                if (nuevo != null) { vista.clima = nuevo; vista.invalidate(); }
            });
        });
    }

    // ---- Botones

    @Override public void abrir(Pantalla.Boton b) {
        usado = true;
        try {
            if (b.tipo == Pantalla.FUENTE) startActivity(new Intent(this, EntradaActivity.class).putExtra("destino", b.id).putExtra("titulo", b.titulo)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)); // si no, un error de HDMI 1 reapareceria al abrir HDMI 2
            else if (b.id.equals("apps")) startActivity(new Intent(this, AppsActivity.class));
            else if (b.id.equals("ajustes")) menu();
            else Apps.abrir(this, b.id);
        } catch (Exception e) {
            aviso("No pude abrir " + b.titulo + ".");
        }
    }

    @Override public void editar(final Pantalla.Boton b) {
        if (b.tipo == Pantalla.FUENTE) aparato(b.numero - 1);
        else if (b.id.equals("apps") || b.id.equals("ajustes")) abrir(b);
        else if (b.tipo == Pantalla.PRINCIPAL) lista(b.titulo, new String[]{"Elegir otras apps para el inicio", "Sacar del inicio"}, n -> {
            if (n == 0) startActivity(new Intent(this, AppsActivity.class)); else { config.alternar(b.id); guardar(); }
        });
        else lista(b.titulo, new String[]{"Ponerla en grande", "Sacar del inicio"}, n -> {
            if (n == 0) config.principal(b.id); else config.alternar(b.id);
            guardar();
        });
    }

    private void fuentes() {
        String[] op = new String[Config.ENTRADAS.length];
        for (int i = 0; i < op.length; i++)
            op[i] = Config.ENTRADAS[i] + ":  " + (config.nombres[i].isEmpty() ? "no se muestra" : config.nombres[i].equals(Config.ENTRADAS[i]) && i < 3 ? "libre" : config.nombres[i]);
        lista("¿Cuál fuente quieres cambiar?", op, this::aparato);
    }

    private void aparato(final int i) {
        final String[] op = Arrays.copyOf(Config.APARATOS, Config.APARATOS.length + 2);
        op[op.length - 2] = i == Config.AV ? "Nada (no mostrar)" : i < 3 ? "Nada (dejar libre)" : Config.ENTRADAS[i];
        op[op.length - 1] = "Escribir otro…";
        lista("¿Qué hay en " + Config.ENTRADAS[i] + "?", op, n -> {
            if (n == op.length - 1) { escribir(i); return; }
            config.nombre(i, n == op.length - 2 ? "" : op[n]);
            guardar();
        });
    }

    private void escribir(final int i) {
        final EditText t = new EditText(this);
        t.setSingleLine(true);
        t.setFilters(new InputFilter[]{new InputFilter.LengthFilter(Config.MAX_NOMBRE)});
        t.setText(config.nombres[i]);
        t.selectAll();
        mostrar(new AlertDialog.Builder(this).setTitle("¿Qué hay en " + Config.ENTRADAS[i] + "?").setView(t)
                .setPositiveButton("Guardar", (d, w) -> { config.nombre(i, t.getText().toString()); guardar(); })
                .setNegativeButton("Cancelar", null));
    }

    @Override public void menu() {
        lista("Ajustes", new String[]{"Configurar desde el celular", "Qué hay en cada fuente", "Fondo de pantalla", "Salvapantalla", "Al encender la TV", "Teclado", "Ajustes de la TV", "Usar otro launcher"}, n -> {
            try {
                if (n == 0) startActivity(new Intent(this, TelefonoActivity.class));
                else if (n == 1) fuentes();
                else if (n == 2) fondos();
                else if (n == 3) salvapantalla();
                else if (n == 4) encendido();
                else if (n == 5) teclado();
                else if (n == 6) startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                else otroLauncher();
            } catch (Exception e) {
                aviso("Esta TV no deja abrir esa pantalla.");
            }
        });
    }

    private void fondos() {
        final int k = Config.FONDOS.length;
        final boolean hayMia = new File(getFilesDir(), Config.ARCHIVO_MIA).isFile();
        String[] op = Arrays.copyOf(Config.NOMBRES_FONDO, k + 1);
        op[k] = hayMia ? "Mi imagen" : "Usar una imagen mía…";
        for (int i = 0; i <= k; i++) if (config.fondo.equals(i < k ? Config.FONDOS[i] : Config.MIA)) op[i] = "✓ " + op[i];
        lista("Fondo de pantalla", op, n -> {
            if (n == k && !hayMia) { startActivity(new Intent(this, TelefonoActivity.class)); return; }
            config.fondo(n < k ? Config.FONDOS[n] : Config.MIA);
            guardar();
        });
    }

    private void salvapantalla() {
        String[] op = new String[Config.MINUTOS_MARCO.length];
        for (int i = 0; i < op.length; i++) {
            int m = Config.MINUTOS_MARCO[i];
            op[i] = (m == config.marco ? "✓ " : "") + (m == 0 ? "No usar" : "Después de " + m + " minutos");
        }
        lista("Salvapantalla", op, n -> { config.minutosMarco(Config.MINUTOS_MARCO[n]); guardar(); });
    }

    /** Siempre deja una salida hacia el launcher que ya habia. */
    private void otroLauncher() {
        final List<String> nombres = new ArrayList<>();
        final List<ComponentName> cuales = new ArrayList<>();
        for (ResolveInfo r : getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) {
            if (r.activityInfo.packageName.equals(getPackageName()) || r.activityInfo.packageName.equals("com.android.settings")) continue;
            nombres.add(String.valueOf(r.loadLabel(getPackageManager())));
            cuales.add(new ComponentName(r.activityInfo.packageName, r.activityInfo.name));
        }
        nombres.add("Elegir cuál abre el botón Home");
        lista("Abrir otro launcher", nombres.toArray(new String[0]), n -> {
            try {
                if (n < cuales.size()) startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setComponent(cuales.get(n)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                else Inicio.preguntar(this);
            } catch (Exception e) {
                aviso("Esta TV no deja abrir esa pantalla.");
            }
        });
    }

    // ---- Lo que la TV cambia sola: con que parte y que teclado usa

    /** Al entrar al inicio: revisa lo que se fue a elegir afuera; si no habia nada, avisa una vez de lo que falta. */
    private void revisarTv() {
        if (!visible || seguro || vista.marco || dialogo != null && dialogo.isShowing()) return;
        try {
            int p = salio ? pendiente : NADA;
            if (p != NADA) pendiente = NADA;
            if (p == INICIO) {
                if (!Inicio.esElHub(this)) { insistir(); return; }
                aviso("Listo: la TV va a partir en el Hub.");
            }
            Teclado t = Teclado.propio(this);
            if (p == TECLADO && t != null && !t.puesto(this) && t.activado(this)) { Teclado.elegir(this); return; }
            if (!preguntoInicio && Inicio.alEncender(this) && !prefs().getBoolean("preguntado", false) && !Inicio.esElHub(this)) {
                preguntoInicio = true;
                String f = Inicio.fijo(this);
                pregunta("¿Partir siempre en el Hub?", (f == null ? "La TV todavía no tiene un inicio fijo." : "Hoy la TV parte en " + f + ".")
                        + " En la pantalla que viene elige Hub y presiona Siempre.", "Sí, usar el Hub", this::fijarInicio, this::noPreguntar);
            } else if (!preguntoTeclado && t != null && !t.puesto(this)) {
                preguntoTeclado = true;
                pregunta("La TV cambió de teclado", "Ya no está puesto " + t.nombre + ".", "Volver a " + t.nombre, () -> poner(t), null);
            }
        } catch (RuntimeException ignored) { } // nada de esto es necesario para usar el inicio
    }

    private void fijarInicio() {
        intentos = 1;
        irA(INICIO, () -> Inicio.preguntar(this));
    }

    /** Android a veces deja el hub "solo por esta vez" y hay que pasar de nuevo; si tampoco, queda la pantalla de ajustes. */
    private void insistir() {
        final Intent ajustes = new Intent(Settings.ACTION_HOME_SETTINGS);
        if (intentos == 1) {
            intentos = 2;
            pregunta("Falta un paso", "El Hub todavía no quedó fijo. En la pantalla que viene elige Hub y presiona Siempre.", "Seguir", () -> irA(INICIO, () -> Inicio.preguntar(this)), this::noPreguntar);
        } else if (intentos == 2 && ajustes.resolveActivity(getPackageManager()) != null) {
            intentos = 3;
            pregunta("Otra forma de dejarlo fijo", "En la pantalla que viene busca la app de inicio y elige Hub.", "Abrir ajustes", () -> irA(INICIO, () -> startActivity(ajustes)), this::noPreguntar);
        } else {
            noPreguntar();
            aviso("La TV no dejó fijarlo, pero el Hub se va a abrir solo cuando termine de encender.");
        }
    }

    /** Ya respondio, o la TV no lo permite: no se vuelve a preguntar en cada encendido. Sigue en Ajustes. */
    private void noPreguntar() { prefs().edit().putBoolean("preguntado", true).apply(); }

    /** Un momento despues, para que alcance a cerrarse el cuadro anterior. */
    private void elegirTeclado() { ui.postDelayed(() -> Teclado.elegir(this), 300); }

    private void encendido() {
        boolean si = Inicio.alEncender(this);
        lista("Al encender la TV", new String[]{(si ? "✓ " : "") + "Abrir el Hub", (si ? "" : "✓ ") + "No abrirlo solo"}, n -> {
            prefs().edit().putBoolean("encender", n == 0).apply();
            if (n == 0 && Inicio.esElHub(this)) aviso("Listo: la TV va a partir en el Hub.");
            else if (n == 0) fijarInicio();
            else {
                getPackageManager().clearPackagePreferredActivities(getPackageName());
                aviso("Listo. Con el botón Home la TV te va a preguntar cuál launcher usar.");
            }
        });
    }

    private void teclado() {
        final Teclado t = Teclado.propio(this);
        final List<String> op = new ArrayList<>();
        final List<Runnable> que = new ArrayList<>();
        if (t != null) { op.add((t.puesto(this) ? "✓ " : "") + "Usar " + t.nombre); que.add(() -> poner(t)); }
        op.add("Elegir de la lista");
        que.add(this::elegirTeclado);
        for (final ApplicationInfo a : Teclado.deFabrica(this)) {
            final String n = String.valueOf(a.loadLabel(getPackageManager()));
            if (a.enabled && t == null) continue; // es el unico que hay
            op.add((a.enabled ? "Inhabilitar " : "Volver a habilitar ") + n);
            que.add(() -> {
                if (a.enabled && !t.puesto(this)) aviso("Primero deja puesto " + t.nombre + ".");
                else if (a.enabled) pregunta("Inhabilitar " + n, t.nombre + " va a quedar como único teclado. En la pantalla que viene elige Inhabilitar. Si un día no aparece ningún teclado, vuelve a este menú para recuperarlo.", "Seguir", () -> detalles(a.packageName), null);
                else detalles(a.packageName);
            });
        }
        lista("Teclado", op.toArray(new String[0]), n -> que.get(n).run());
    }

    private void poner(Teclado t) {
        if (t.puesto(this)) aviso(t.nombre + " ya está puesto.");
        else if (t.activado(this)) elegirTeclado();
        else {
            aviso("Activa " + t.nombre + " y vuelve atrás.");
            irA(TECLADO, () -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        }
    }

    private void detalles(String paquete) { irA(NADA, () -> startActivity(Apps.detalles(paquete))); }

    private void irA(int que, Runnable abrir) {
        pendiente = que;
        salio = false;
        try { abrir.run(); }
        catch (RuntimeException e) { pendiente = NADA; aviso("Esta TV no deja abrir esa pantalla."); }
    }

    private void pregunta(String titulo, String texto, String si, Runnable hacer, Runnable no) {
        mostrar(new AlertDialog.Builder(this).setTitle(titulo).setMessage(texto).setPositiveButton(si, (d, w) -> hacer.run())
                .setNegativeButton("Ahora no", (d, w) -> { if (no != null) no.run(); }));
    }

    private interface Eleccion { void elegir(int n); }

    private void lista(String titulo, String[] op, final Eleccion e) {
        mostrar(new AlertDialog.Builder(this).setTitle(titulo).setItems(op, (d, n) -> e.elegir(n)));
    }

    private void mostrar(AlertDialog.Builder b) {
        if (isFinishing()) return;
        dialogo = b.show();
    }

    private void guardar() {
        try {
            config.guardar(archivo);
        } catch (Exception e) {
            aviso("No pude guardar el cambio.");
        }
        recargar();
    }

    private void aviso(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }
}
