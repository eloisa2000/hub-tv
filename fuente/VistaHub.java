package app.hub;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** La pantalla de inicio. Se dibuja solo cuando cambia algo: quieta no gasta procesador. */
final class VistaHub extends View implements Lapiz {
    interface Acciones {
        void abrir(Pantalla.Boton b);
        void editar(Pantalla.Boton b);
        void menu();
        void actividad();
    }

    private final Acciones acciones;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final String[] ARCHIVOS = {"medium", "semibold", "bold", "extrabold"};
    private static final Typeface[] LETRAS = new Typeface[4];
    private final Map<String, Path> trazos = new HashMap<>();
    private final RectF r = new RectF();
    private final Rect recorte = new Rect();
    private Canvas c;

    List<Pantalla.Boton> botones = new ArrayList<>();
    final Map<String, Bitmap> iconos = new HashMap<>();
    int foco;
    Bitmap foto;
    /** La misma foto, chica y desenfocada, para las tarjetas. */
    Bitmap borrosa;
    /** Oscurecimiento extra que pide la imagen actual. */
    float velo;
    boolean marco;
    Clima clima;
    String ciudad = "";

    private boolean largo;
    private int tocado = -1;
    private final Runnable toqueLargo = new Runnable() {
        @Override public void run() {
            if (tocado < 0) return;
            int i = tocado;
            tocado = -1;
            if (i < botones.size()) acciones.editar(botones.get(i));
        }
    };

    VistaHub(Context x, Acciones a) {
        super(x);
        acciones = a;
        setFocusable(true);
        setFocusableInTouchMode(true);
        setKeepScreenOn(false);
    }

    /** Letra Archivo, incluida en el APK; si faltara, la de la TV. */
    static Typeface letra(Context x, int peso) {
        if (LETRAS[peso] == null) {
            try { LETRAS[peso] = Typeface.createFromAsset(x.getAssets(), "archivo-" + ARCHIVOS[peso] + ".ttf"); }
            catch (RuntimeException e) { LETRAS[peso] = peso == MEDIA ? Typeface.SANS_SERIF : Typeface.DEFAULT_BOLD; }
        }
        return LETRAS[peso];
    }

    void poner(List<Pantalla.Boton> l) {
        String antes = foco < botones.size() ? botones.get(foco).id : "";
        botones = l;
        foco = Math.min(foco, l.size() - 1);
        for (int i = 0; i < l.size(); i++) if (l.get(i).id.equals(antes)) { foco = i; break; } // el foco sigue a su boton
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        c = canvas;
        c.save();
        c.scale(getWidth() / (float) Pantalla.ANCHO, getHeight() / (float) Pantalla.ALTO);
        String[] hora = Clima.horaYFecha(System.currentTimeMillis(), clima);
        if (marco) Pantalla.marco(this, hora, clima, ciudad, velo);
        else Pantalla.inicio(this, botones, foco, hora, clima, ciudad, velo);
        c.restore();
        setContentDescription(marco || botones.isEmpty() ? hora[0] : botones.get(foco).titulo);
    }

    // ---- Control remoto

    @Override public boolean onKeyDown(int k, KeyEvent e) {
        boolean estaba = marco;
        acciones.actividad();
        if (estaba) return k != KeyEvent.KEYCODE_VOLUME_UP && k != KeyEvent.KEYCODE_VOLUME_DOWN && k != KeyEvent.KEYCODE_VOLUME_MUTE || super.onKeyDown(k, e);
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_LEFT: return mover(-1, 0);
            case KeyEvent.KEYCODE_DPAD_RIGHT: return mover(1, 0);
            case KeyEvent.KEYCODE_DPAD_UP: return mover(0, -1);
            case KeyEvent.KEYCODE_DPAD_DOWN: return mover(0, 1);
            case KeyEvent.KEYCODE_MENU:
                if (e.getRepeatCount() == 0) acciones.menu();
                return true;
            default:
        }
        if (esOk(k)) {
            if (e.getRepeatCount() == 0) { largo = false; e.startTracking(); }
            return true;
        }
        int n = numero(k);
        for (int i = 0; n > 0 && e.getRepeatCount() == 0 && i < botones.size(); i++) {
            if (botones.get(i).numero != n) continue;
            foco = i;
            invalidate();
            acciones.abrir(botones.get(i));
            return true;
        }
        return super.onKeyDown(k, e);
    }

    @Override public boolean onKeyLongPress(int k, KeyEvent e) {
        if (!esOk(k) || marco || foco >= botones.size()) return super.onKeyLongPress(k, e);
        largo = true;
        acciones.editar(botones.get(foco));
        return true;
    }

    @Override public boolean onKeyUp(int k, KeyEvent e) {
        if (!esOk(k)) return super.onKeyUp(k, e);
        // isTracking: el OK que cerro el marco o un cuadro de dialogo no debe abrir ademas un boton.
        if (!largo && e.isTracking() && !e.isCanceled() && !marco && foco < botones.size()) acciones.abrir(botones.get(foco));
        return true;
    }

    private boolean mover(int dx, int dy) {
        if (!botones.isEmpty()) foco = Pantalla.mover(botones, foco, dx, dy);
        invalidate();
        return true;
    }

    private static boolean esOk(int k) {
        return k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER || k == KeyEvent.KEYCODE_BUTTON_A;
    }

    private static int numero(int k) {
        return k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9 ? k - KeyEvent.KEYCODE_0
                : k >= KeyEvent.KEYCODE_NUMPAD_0 && k <= KeyEvent.KEYCODE_NUMPAD_9 ? k - KeyEvent.KEYCODE_NUMPAD_0 : -1;
    }

    // ---- Puntero de EShare o mouse

    @Override public boolean onTouchEvent(MotionEvent e) {
        int i = Pantalla.en(botones, e.getX() * Pantalla.ANCHO / getWidth(), e.getY() * Pantalla.ALTO / getHeight());
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                boolean estaba = marco;
                acciones.actividad();
                tocado = estaba ? -1 : i;
                if (tocado >= 0) { foco = i; invalidate(); postDelayed(toqueLargo, ViewConfiguration.getLongPressTimeout() + 200); }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (i != tocado) soltar();
                return true;
            case MotionEvent.ACTION_UP:
                boolean abrir = tocado >= 0 && i == tocado;
                soltar();
                if (abrir) acciones.abrir(botones.get(i));
                return true;
            default:
                soltar();
                return true;
        }
    }

    private void soltar() { removeCallbacks(toqueLargo); tocado = -1; }

    // ---- Lapiz

    private Paint relleno(int color) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(color); return p; }

    @Override public void caja(float x, float y, float w, float h, float radio, int color) {
        r.set(x, y, x + w, y + h);
        c.drawRoundRect(r, radio, radio, relleno(color));
    }

    @Override public void borde(float x, float y, float w, float h, float radio, float grosor, int color) {
        relleno(color).setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(grosor);
        r.set(x, y, x + w, y + h);
        c.drawRoundRect(r, radio, radio, p);
    }

    @Override public void trazo(String d, float x, float y, float escala, float grosor, int color) {
        Path t = trazos.get(d);
        if (t == null) {
            final Path n = t = new Path();
            Trazo.leer(d, new Trazo.Salida() {
                @Override public void mover(float a, float b) { n.moveTo(a, b); }
                @Override public void linea(float a, float b) { n.lineTo(a, b); }
                @Override public void curva(float a, float b, float e, float f, float g, float h) { n.cubicTo(a, b, e, f, g, h); }
                @Override public void cerrar() { n.close(); }
            });
            trazos.put(d, t);
        }
        relleno(color);
        if (grosor > 0) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(grosor);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
        }
        c.save();
        c.translate(x, y);
        c.scale(escala, escala);
        c.drawPath(t, p);
        c.restore();
    }

    @Override public void degradado(float x, float y, float w, float h, int desde, int hasta, boolean lado) {
        relleno(0xFF000000).setShader(new LinearGradient(x, y, lado ? x + w : x, lado ? y : y + h, desde, hasta, Shader.TileMode.CLAMP));
        c.drawRect(x, y, x + w, y + h, p);
        p.setShader(null);
    }

    @Override public void texto(String t, float x, float y, float tam, int peso, int alinear, int color) {
        relleno(color);
        preparar(tam, peso);
        p.setTextAlign(alinear == CENTRO ? Paint.Align.CENTER : alinear == DER ? Paint.Align.RIGHT : Paint.Align.LEFT);
        c.drawText(t, x, y, p);
    }

    @Override public float ancho(String t, float tam, int peso) {
        preparar(tam, peso);
        return p.measureText(t);
    }

    private void preparar(float tam, int peso) {
        p.setTypeface(letra(getContext(), peso));
        p.setTextSize(tam);
        p.setLetterSpacing(peso == TITULO ? -0.045f : 0);
    }

    @Override public void foto() {
        if (foto == null) return;
        float[] z = Pantalla.recorte(foto.getWidth(), foto.getHeight());
        recorte.set(0, 0, foto.getWidth(), foto.getHeight());
        r.set(z[0], z[1], z[0] + z[2], z[1] + z[3]);
        c.drawBitmap(foto, recorte, r, relleno(0xFFFFFFFF));
    }

    @Override public void vidrio(float x, float y, float w, float h, float radio) {
        if (foto == null || borrosa == null) return;
        BitmapShader s = new BitmapShader(borrosa, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setScale(Pantalla.ANCHO / (float) Pantalla.BW, Pantalla.ALTO / (float) Pantalla.BH);
        s.setLocalMatrix(m);
        relleno(0xFF000000).setShader(s);
        r.set(x, y, x + w, y + h);
        c.drawRoundRect(r, radio, radio, p);
        p.setShader(null);
    }

    @Override public boolean icono(String app, float x, float y, float tam) {
        Bitmap b = iconos.get(app);
        if (b == null) return false;
        recorte.set(0, 0, b.getWidth(), b.getHeight());
        r.set(x, y, x + tam, y + tam);
        c.drawBitmap(b, recorte, r, relleno(0xFFFFFFFF));
        return true;
    }
}
