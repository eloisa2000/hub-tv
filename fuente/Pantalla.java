package app.hub;

import java.util.ArrayList;
import java.util.List;

/** Distribucion, movimiento del foco y dibujo del inicio, en un lienzo fijo de 1366 x 768. */
final class Pantalla {
    static final int ANCHO = 1366, ALTO = 768;
    static final int PRINCIPAL = 0, APP = 1, FUENTE = 2, BARRA = 3;
    private static final int M = 64, BLANCO = 0xFFFFFFFF, NEGRO = 0xFF000000, SUAVE = 0xDBFFFFFF, PANEL = 0x8C000000, LINEA = 0x14FFFFFF;
    private static final int ORO = 0xFFFFC83D, AGUA = 0xFF8ECBF0;
    static final float Y_APP = 396, ALTO_APP = 232, Y_BARRA = 662, ALTO_BARRA = 52;
    /** Tamano de la copia desenfocada del fondo. */
    static final int BW = 342, BH = 192;

    static final class Boton {
        final String id, titulo;
        final int tipo, numero;
        final float x, y, w, h;

        Boton(String id, String titulo, int tipo, int numero, float x, float y, float w, float h) {
            this.id = id; this.titulo = titulo; this.tipo = tipo; this.numero = numero;
            this.x = x; this.y = y; this.w = w; this.h = h;
        }
    }

    private Pantalla() { }

    /**
     * apps: pares {identificador, nombre} de las favoritas que siguen instaladas (Config deja hasta cuatro, que caben en la fila).
     * Cada una tiene su propia tarjeta, para que ninguna parezca parte de otra; la primera es la grande.
     */
    static List<Boton> botones(Lapiz l, Config c, List<String[]> apps) {
        List<Boton> r = new ArrayList<>();
        if (apps.isEmpty()) r.add(new Boton("apps", "Apps", PRINCIPAL, 0, M, Y_APP, 400, ALTO_APP));
        for (int i = 0; i < apps.size(); i++)
            r.add(new Boton(apps.get(i)[0], apps.get(i)[1], i == 0 ? PRINCIPAL : APP, 0, i == 0 ? M : M + 422 + (i - 1) * 278, Y_APP, i == 0 ? 400 : 256, ALTO_APP));
        float wa = 70 + l.ancho("Apps", 19, Lapiz.GRUESA), wj = 72 + l.ancho("Ajustes", 19, Lapiz.GRUESA), xa = ANCHO - M - 6 - wj - 4 - wa;
        List<Integer> v = new ArrayList<>();
        for (int i = 0; i < c.nombres.length; i++) if (!c.nombres[i].isEmpty()) v.add(i);
        // Si los nombres son largos, se acortan todos al mismo maximo hasta que la barra quepa.
        float max = 400, total;
        do {
            max -= 4;
            total = 0;
            for (int i : v) total += 112 + Math.min(max, l.ancho(c.nombres[i], 19, Lapiz.GRUESA));
        } while (total > xa - 6 - 24 - M - 12 + 4 && max > 40);
        float x = M + 6;
        for (int i : v) {
            float w = 108 + Math.min(max, l.ancho(c.nombres[i], 19, Lapiz.GRUESA));
            r.add(new Boton(Config.DESTINOS[i], c.nombres[i], FUENTE, i + 1, x, Y_BARRA, w, ALTO_BARRA));
            x += w + 4;
        }
        r.add(new Boton("apps", "Apps", BARRA, 0, xa, Y_BARRA, wa, ALTO_BARRA));
        r.add(new Boton("ajustes", "Ajustes", BARRA, 0, xa + wa + 4, Y_BARRA, wj, ALTO_BARRA));
        return r;
    }

    /** Nombre para el inicio. */
    static String nombreApp(String id, String nombre) { return id.startsWith("com.nuvio") ? "Nuvio" : sinTienda(nombre); }

    /** "SmartTube F-Droid" es solo SmartTube: de donde se bajo no es parte del nombre. */
    static String sinTienda(String nombre) {
        return nombre.replaceFirst("(?i)(?<=\\S)[ (-]+f-droid\\)?$", "");
    }

    /** Nuevo foco al presionar una flecha; si no hay nada en esa direccion, se queda igual. */
    static int mover(List<Boton> l, int foco, int dx, int dy) {
        Boton a = l.get(foco);
        int mejor = foco;
        float menos = Float.MAX_VALUE;
        for (int i = 0; i < l.size(); i++) {
            Boton b = l.get(i);
            if (dx != 0 ? b.y != a.y || (b.x - a.x) * dx <= 0 : (b.y - a.y) * dy <= 0) continue;
            // Cuenta lo que hay que bajar y tambien lo que queda al lado: bajar no puede cruzar toda la pantalla.
            float d = Math.abs(b.y - a.y) + Math.abs(b.x + b.w / 2 - a.x - a.w / 2);
            if (d < menos) { menos = d; mejor = i; }
        }
        return mejor;
    }

    static int en(List<Boton> l, float x, float y) {
        for (int i = 0; i < l.size(); i++) {
            Boton b = l.get(i);
            if (x >= b.x && x <= b.x + b.w && y >= b.y && y <= b.y + b.h) return i;
        }
        return -1;
    }

    static void inicio(Lapiz l, List<Boton> botones, int foco, String[] hora, Clima clima, String ciudad, float velo) {
        l.caja(0, 0, ANCHO, ALTO, 0, NEGRO);
        l.foto();
        if (velo > 0) l.caja(0, 0, ANCHO, ALTO, 0, negro(velo));
        l.degradado(0, 0, 382, ALTO, negro(0.58f), negro(0.34f), true);
        l.degradado(382, 0, 328, ALTO, negro(0.34f), 0, true);
        l.degradado(0, 0, ANCHO, 76, negro(0.62f), negro(0.4f), false);
        l.degradado(0, 76, ANCHO, 94, negro(0.4f), 0, false);
        l.degradado(0, 548, ANCHO, 220, 0, negro(0.45f), false);
        l.texto(hora[0], M, 62.7f, 20, Lapiz.GRUESA, Lapiz.IZQ, BLANCO);
        l.texto(hora[1], M + l.ancho(hora[0], 20, Lapiz.GRUESA) + 14, 62.7f, 20, Lapiz.SEMI, Lapiz.IZQ, 0xD1FFFFFF);
        if (clima != null) clima(l, clima, ciudad, 56, 20, 38);
        if (botones.isEmpty()) return;
        panel(l, botones, FUENTE);
        panel(l, botones, BARRA);
        for (int i = 0; i < botones.size(); i++) {
            Boton b = botones.get(i);
            if (b.tipo == PRINCIPAL || b.tipo == APP) tarjeta(l, b, i == foco, velo); else boton(l, b, i == foco);
        }
    }

    /** Salvapantalla. */
    static void marco(Lapiz l, String[] hora, Clima clima, String ciudad, float velo) {
        l.caja(0, 0, ANCHO, ALTO, 0, NEGRO);
        l.foto();
        float y = velo > 0 ? 440 : 508;
        l.degradado(0, y, ANCHO, ALTO - y, 0, negro(Math.min(0.9f, 0.62f + velo)), false);
        l.texto(hora[0], M, 680, 54, Lapiz.TITULO, Lapiz.IZQ, BLANCO);
        l.texto(hora[1], M, 714, 21, Lapiz.SEMI, Lapiz.IZQ, SUAVE);
        if (clima != null) clima(l, clima, ciudad, 707, 21, 34);
    }

    /** Un velo negro extra, solo si la imagen es tan clara que las letras blancas no se leerian. */
    static float velo(float claridad, boolean marco) {
        return Math.max(0, 1 - 118 / (claridad * (marco ? 0.69f : 0.8f)));
    }

    /**
     * Lugar {x, y, ancho, alto} de una imagen para que llene la pantalla sin bordes, recortando lo que sobra.
     * De alto se corta menos arriba que abajo: en las fotos verticales ahi suelen estar las caras.
     */
    static float[] recorte(int w, int h) {
        float e = Math.max(ANCHO / (float) w, ALTO / (float) h);
        return new float[]{(ANCHO - w * e) / 2, (ALTO - h * e) * 0.35f, w * e, h * e};
    }

    interface Imagen { void fila(int y, int[] rgb); }

    /** Claridad (0 a 255) de la zona mas clara detras de los textos, segun como se recorta la imagen en pantalla. */
    static float claridad(Imagen im, int w, int h, boolean marco) {
        float[] z = recorte(w, h);
        float e = z[2] / w;
        float[] suma = new float[16 * 9];
        int[] n = new int[16 * 9], fila = new int[w];
        for (int y = 4; y < ALTO; y += 8) {
            im.fila(Math.min(h - 1, (int) ((y - z[1]) / e)), fila);
            for (int x = 4; x < ANCHO; x += 8) {
                int fx = Math.min(w - 1, (int) ((x - z[0]) / e)), i = y * 9 / ALTO * 16 + x * 16 / ANCHO;
                suma[i] += 0.2126f * (fila[fx] >> 16 & 255) + 0.7152f * (fila[fx] >> 8 & 255) + 0.0722f * (fila[fx] & 255);
                n[i]++;
            }
        }
        float r = 0;
        for (int i = 0; i < suma.length; i++) {
            int c = i % 16, f = i / 16;
            boolean texto = marco ? f >= 7 : f == 0 && (c < 3 || c > 11) || f >= 5 && f <= 7 && c < 9;
            if (texto && n[i] > 0) r = Math.max(r, suma[i] / n[i]);
        }
        return r;
    }

    /** La imagen como queda en pantalla, de BW x BH y desenfocada. */
    static int[] borrosa(Imagen im, int w, int h) {
        float[] z = recorte(w, h);
        float e = z[2] / w;
        int[] r = new int[BW * BH], n = new int[BW * BH], fila = new int[w];
        for (int y = 1; y < ALTO; y += 2) for (int x = 1; x < ANCHO; x += 2) n[y * BH / ALTO * BW + x * BW / ANCHO]++;
        float[][] s = new float[3][BW * BH];
        for (int y = 1; y < ALTO; y += 2) {
            im.fila(Math.min(h - 1, (int) ((y - z[1]) / e)), fila);
            for (int x = 1; x < ANCHO; x += 2) {
                int p = fila[Math.min(w - 1, (int) ((x - z[0]) / e))], i = y * BH / ALTO * BW + x * BW / ANCHO;
                for (int k = 0; k < 3; k++) s[k][i] += (float) (p >> 16 - 8 * k & 255) / n[i];
            }
        }
        for (int k = 0; k < 3; k++) {
            for (int v = 0; v < 4; v++) s[k] = promedio(promedio(s[k], 1, 0), 0, 1);
            for (int i = 0; i < r.length; i++) r[i] |= 0xFF000000 | Math.min(255, Math.round(s[k][i])) << 16 - 8 * k;
        }
        return r;
    }

    /** Cada punto pasa a ser el promedio de tres vecinos en esa direccion. */
    private static float[] promedio(float[] a, int dx, int dy) {
        float[] r = new float[a.length];
        for (int y = 0; y < BH; y++) for (int x = 0; x < BW; x++) for (int d = -1; d <= 1; d++)
            r[y * BW + x] += a[Math.max(0, Math.min(BH - 1, y + d * dy)) * BW + Math.max(0, Math.min(BW - 1, x + d * dx))] / 3;
        return r;
    }

    private static void clima(Lapiz l, Clima c, String ciudad, float centro, float tam, float icono) {
        String g = c.grados + "°C";
        float x = ANCHO - M - l.ancho(g, tam, Lapiz.GRUESA), y = centro + tam * 0.334f;
        l.texto(g, x, y, tam, Lapiz.GRUESA, Lapiz.IZQ, BLANCO);
        String t = ajustar(l, ciudad, 420, tam, Lapiz.SEMI);
        x -= 12 + l.ancho(t, tam, Lapiz.SEMI);
        l.texto(t, x, y, tam, Lapiz.SEMI, Lapiz.IZQ, BLANCO);
        cielo(l, c.tipo, x - 12 - icono, centro - icono / 2, icono);
    }

    static void cielo(Lapiz l, int tipo, float x, float y, float tam) {
        String[] d = Dibujos.CIELO[tipo];
        if (!d[0].isEmpty()) l.trazo(d[0], x, y, tam / 24, 1.8f, BLANCO);
        if (!d[1].isEmpty()) l.trazo(d[1], x, y, tam / 24, 1.8f, tipo == Clima.LLUVIA || tipo == Clima.NIEVE ? AGUA : ORO);
    }

    /** Vidrio con borde claro, para que no se confunda con la barra negra de abajo. */
    private static void tarjeta(Lapiz l, Boton b, boolean foco, float velo) {
        boolean grande = b.tipo == PRINCIPAL;
        float x = b.x + 28, y = b.y + 26, max = b.w - 56, r = 30;
        l.vidrio(b.x, b.y, b.w, b.h, r);
        if (velo > 0) l.caja(b.x, b.y, b.w, b.h, r, negro(velo));
        l.caja(b.x, b.y, b.w, b.h, r, negro(0.26f));
        l.caja(b.x, b.y, b.w, b.h, r, 0x0FFFFFFF);
        if (foco) { // anillo blanco separado, para que se note de lejos
            l.borde(b.x - 2, b.y - 2, b.w + 4, b.h + 4, r + 2, 4, 0x73000000);
            l.borde(b.x - 6, b.y - 6, b.w + 12, b.h + 12, r + 6, 4, BLANCO);
        } else l.borde(b.x + 0.75f, b.y + 0.75f, b.w - 1.5f, b.h - 1.5f, r - 0.75f, 1.5f, 0x61FFFFFF);
        if (b.id.startsWith("com.nuvio")) l.trazo(Dibujos.NUVIO, x - 4, y, 46 / 24f, 0, BLANCO);
        else if (b.id.equals("apps")) l.trazo(Dibujos.APPS, x, y + 3, 2, 2, BLANCO);
        else if (b.id.matches(".*(smarttube|teamsmart|youtube).*")) l.trazo(Dibujos.VIDEO, x - 3.5f, y + 2, 42 / 24f, 0, BLANCO);
        else app(l, b, x, y, 48);
        if (grande) {
            float cx = b.x + b.w - 56, cy = b.y + 54;
            l.caja(cx - 28, cy - 28, 56, 56, 28, foco ? BLANCO : 0x29FFFFFF);
            l.trazo(Dibujos.ABRIR, cx - 6.5f, cy - 9, 1, 0, foco ? NEGRO : BLANCO);
        }
        String sub = describir(b.id);
        float s = grande ? 60 : 32, min = grande ? 34 : 24, base = b.y + (grande ? 161 : 169);
        while (s > min && l.ancho(b.titulo, s, Lapiz.TITULO) > max) s -= 1;
        l.texto(ajustar(l, b.titulo, max, s, Lapiz.TITULO), x, sub.isEmpty() ? b.y + 199 : base, s, Lapiz.TITULO, Lapiz.IZQ, BLANCO);
        if (!sub.isEmpty()) l.texto(sub, x, b.y + 201, grande ? 21 : 19, Lapiz.MEDIA, Lapiz.IZQ, SUAVE);
    }

    static String describir(String id) {
        return id.startsWith("com.nuvio") ? "Películas y series" : id.matches(".*(smarttube|teamsmart).*") ? "Alternativa a YouTube" : id.contains("youtube") ? "Videos" : "";
    }

    private static void boton(Lapiz l, Boton b, boolean foco) {
        int c = foco ? NEGRO : BLANCO;
        float cy = b.y + b.h / 2, base = cy + 6.3f;
        if (foco) l.caja(b.x, b.y, b.w, b.h, b.h / 2, BLANCO);
        if (b.tipo == FUENTE) {
            l.trazo(Dibujos.aparato(b.titulo), b.x + 20, cy - 13, 26 / 24f, 1.8f, c);
            l.texto(ajustar(l, b.titulo, b.w - 107, 19, Lapiz.GRUESA), b.x + 56, base, 19, Lapiz.GRUESA, Lapiz.IZQ, c);
            float cx = b.x + b.w - 28; // la tecla del control que la abre
            l.caja(cx - 12, cy - 12, 24, 24, 12, foco ? 0x1A000000 : 0x29FFFFFF);
            l.texto("" + b.numero, cx, cy + 5, 15, Lapiz.GRUESA, Lapiz.CENTRO, foco ? 0xBF000000 : 0xE0FFFFFF);
        } else if (b.id.equals("apps")) {
            l.trazo(Dibujos.APPS, b.x + 20, cy - 10, 1, 2, c);
            l.texto(b.titulo, b.x + 50, base, 19, Lapiz.GRUESA, Lapiz.IZQ, c);
        } else {
            l.trazo(Dibujos.AJUSTES, b.x + 20, cy - 9, 1, 2, c);
            l.texto(b.titulo, b.x + 52, base, 19, Lapiz.GRUESA, Lapiz.IZQ, c);
        }
    }

    /** Fondo comun de los botones de la barra de ese tipo. */
    private static void panel(Lapiz l, List<Boton> botones, int tipo) {
        float a = Float.MAX_VALUE, b = 0;
        for (Boton t : botones) if (t.tipo == tipo) { a = Math.min(a, t.x); b = Math.max(b, t.x + t.w); }
        if (b == 0) return;
        l.caja(a - 6, Y_BARRA - 6, b - a + 12, ALTO_BARRA + 12, 32, PANEL);
        l.borde(a - 5.5f, Y_BARRA - 5.5f, b - a + 11, ALTO_BARRA + 11, 31.5f, 1, LINEA);
    }

    private static void app(Lapiz l, Boton b, float x, float y, float t) {
        if (l.icono(b.id, x, y, t)) return;
        l.caja(x, y, t, t, t / 4, 0xFF48484A);
        l.texto(b.titulo.substring(0, b.titulo.offsetByCodePoints(0, 1)).toUpperCase(), x + t / 2, y + t * 0.67f, t * 0.5f, Lapiz.GRUESA, Lapiz.CENTRO, BLANCO);
    }

    private static int negro(float a) { return Math.round(a * 255) << 24; }

    private static String ajustar(Lapiz l, String t, float max, float tam, int peso) {
        if (l.ancho(t, tam, peso) <= max) return t;
        int n = t.length();
        while (n > 1 && l.ancho(t.substring(0, n).trim() + "…", tam, peso) > max) n--;
        if (Character.isHighSurrogate(t.charAt(n - 1))) n--;
        return t.substring(0, n).trim() + "…";
    }
}
