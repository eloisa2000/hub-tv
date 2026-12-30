package app.hub;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lee un dibujo escrito como en SVG (M L H V C A Z, mayusculas o minusculas) y lo entrega como lineas y curvas. */
final class Trazo {
    interface Salida {
        void mover(float x, float y);
        void linea(float x, float y);
        void curva(float x1, float y1, float x2, float y2, float x, float y);
        void cerrar();
    }

    private static final Pattern PARTE = Pattern.compile("([A-Za-z])|(-?(?:\\d+(?:\\.\\d+)?|\\.\\d+))");

    private final Matcher m;
    private final Salida s;
    private boolean hay;
    private double x, y, ix, iy;

    private Trazo(String d, Salida s) { m = PARTE.matcher(d); this.s = s; }

    static void leer(String d, Salida s) { new Trazo(d, s).leer(); }

    private double n() {
        if (!hay || m.group(2) == null) throw new IllegalArgumentException("Dibujo mal escrito");
        double v = Double.parseDouble(m.group(2));
        hay = m.find();
        return v;
    }

    private void leer() {
        hay = m.find();
        char c = 0;
        while (hay) {
            if (m.group(1) != null) { c = m.group(1).charAt(0); hay = m.find(); }
            boolean rel = Character.isLowerCase(c);
            double ox = rel ? x : 0, oy = rel ? y : 0;
            switch (Character.toUpperCase(c)) {
                case 'M':
                    ix = x = ox + n(); iy = y = oy + n();
                    s.mover((float) x, (float) y);
                    c = rel ? 'l' : 'L';
                    break;
                case 'L': recta(ox + n(), oy + n()); break;
                case 'H': recta(ox + n(), y); break;
                case 'V': recta(x, oy + n()); break;
                case 'C': {
                    double a = ox + n(), b = oy + n(), e = ox + n(), f = oy + n();
                    x = ox + n(); y = oy + n();
                    s.curva((float) a, (float) b, (float) e, (float) f, (float) x, (float) y);
                    break;
                }
                case 'A': {
                    double rx = n(), ry = n();
                    n(); // giro del ovalo: ningun dibujo lo usa
                    boolean grande = n() != 0, horario = n() != 0;
                    arco(rx, ry, grande, horario, ox + n(), oy + n());
                    break;
                }
                case 'Z':
                    x = ix; y = iy;
                    s.cerrar();
                    break;
                default: throw new IllegalArgumentException("Dibujo mal escrito");
            }
        }
    }

    private void recta(double a, double b) { x = a; y = b; s.linea((float) x, (float) y); }

    /** Arco de SVG convertido a curvas de no mas de un cuarto de vuelta. */
    private void arco(double rx, double ry, boolean grande, boolean horario, double x2, double y2) {
        double dx = (x - x2) / 2, dy = (y - y2) / 2;
        double k = dx * dx / (rx * rx) + dy * dy / (ry * ry);
        if (k == 0) return;
        if (k > 1) { rx *= Math.sqrt(k); ry *= Math.sqrt(k); k = 1; }
        double f = Math.sqrt((1 - k) / k) * (grande == horario ? -1 : 1);
        double cx = f * rx * dy / ry + (x + x2) / 2, cy = -f * ry * dx / rx + (y + y2) / 2;
        double a = Math.atan2((y - cy) / ry, (x - cx) / rx), giro = Math.atan2((y2 - cy) / ry, (x2 - cx) / rx) - a;
        if (horario && giro < 0) giro += 2 * Math.PI;
        if (!horario && giro > 0) giro -= 2 * Math.PI;
        int partes = (int) Math.ceil(Math.abs(giro) / (Math.PI / 2) - 1e-6);
        double g = giro / partes, t = 4 / 3.0 * Math.tan(g / 4);
        for (int i = 0; i < partes; i++, a += g) {
            double c1 = Math.cos(a), s1 = Math.sin(a), c2 = Math.cos(a + g), s2 = Math.sin(a + g);
            s.curva((float) (cx + rx * (c1 - t * s1)), (float) (cy + ry * (s1 + t * c1)),
                    (float) (cx + rx * (c2 + t * s2)), (float) (cy + ry * (s2 - t * c2)), (float) (cx + rx * c2), (float) (cy + ry * s2));
        }
        x = x2;
        y = y2;
    }
}
