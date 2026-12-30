package app.hub;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/** Dibuja en el PC las mismas pantallas que la TV: Previa <carpeta de salida> <carpeta del codigo> */
class Previa implements Lapiz {
    static Font[] letras = new Font[4];
    final BufferedImage im = new BufferedImage(1366, 768, BufferedImage.TYPE_INT_RGB);
    final Graphics2D g = im.createGraphics();
    BufferedImage foto, borrosa;
    boolean soloFondo; // sin textos ni iconos, para medir el contraste

    Previa() {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }
    private Font letra(float t, int p) {
        Map<java.awt.font.TextAttribute, Object> m = new HashMap<>();
        m.put(java.awt.font.TextAttribute.SIZE, t); if (p == TITULO) m.put(java.awt.font.TextAttribute.TRACKING, -0.045f);
        return letras[p].deriveFont(m);
    }
    private void c(int a) { g.setColor(new Color(a, true)); }
    public void caja(float x, float y, float w, float h, float r, int a) { c(a); g.fill(new RoundRectangle2D.Float(x, y, w, h, 2 * r, 2 * r)); }
    public void borde(float x, float y, float w, float h, float r, float s, int a) { c(a); g.setStroke(new BasicStroke(s)); g.draw(new RoundRectangle2D.Float(x, y, w, h, 2 * r, 2 * r)); }
    public void degradado(float x, float y, float w, float h, int a, int b, boolean lado) { g.setPaint(new GradientPaint(x, y, new Color(a, true), lado ? x + w : x, lado ? y : y + h, new Color(b, true))); g.fill(new Rectangle2D.Float(x, y, w, h)); }
    public void trazo(String d, float x, float y, float e, float s, int a) {
        if (soloFondo) return;
        final Path2D.Float p = new Path2D.Float();
        Trazo.leer(d, new Trazo.Salida() {
            public void mover(float a, float b) { p.moveTo(a, b); } public void linea(float a, float b) { p.lineTo(a, b); }
            public void curva(float a, float b, float c, float d, float e, float f) { p.curveTo(a, b, c, d, e, f); } public void cerrar() { p.closePath(); }
        });
        AffineTransform t = g.getTransform(); g.translate(x, y); g.scale(e, e); c(a);
        if (s > 0) { g.setStroke(new BasicStroke(s, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(p); } else g.fill(p);
        g.setTransform(t);
    }
    public float ancho(String t, float s, int p) { return (float) letra(s, p).getStringBounds(t, g.getFontRenderContext()).getWidth(); }
    public void texto(String t, float x, float y, float s, int p, int al, int a) { if (soloFondo) return; c(a); g.setFont(letra(s, p)); g.drawString(t, x - (al == CENTRO ? ancho(t, s, p) / 2 : al == DER ? ancho(t, s, p) : 0), y); }
    public void foto() { if (foto == null) return; float[] z = Pantalla.recorte(foto.getWidth(), foto.getHeight()); g.drawImage(foto, new AffineTransform(z[2] / foto.getWidth(), 0, 0, z[3] / foto.getHeight(), z[0], z[1]), null); }
    public void vidrio(float x, float y, float w, float h, float r) {
        if (foto == null) return;
        if (borrosa == null) { borrosa = new BufferedImage(Pantalla.BW, Pantalla.BH, 1); borrosa.setRGB(0, 0, Pantalla.BW, Pantalla.BH, Pantalla.borrosa((j, l) -> foto.getRGB(0, j, foto.getWidth(), 1, l, 0, foto.getWidth()), foto.getWidth(), foto.getHeight()), 0, Pantalla.BW); }
        BufferedImage g2 = new BufferedImage(1366, 768, 1); Graphics2D q = g2.createGraphics(); q.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR); q.drawImage(borrosa, 0, 0, 1366, 768, null);
        g.setPaint(new TexturePaint(g2, new Rectangle(0, 0, 1366, 768))); g.fill(new RoundRectangle2D.Float(x, y, w, h, 2 * r, 2 * r));
    }
    public boolean icono(String app, float x, float y, float t) { return false; }

    static float velo(BufferedImage b, boolean marco) { return Pantalla.velo(Pantalla.claridad((y, l) -> b.getRGB(0, y, b.getWidth(), 1, l, 0, b.getWidth()), b.getWidth(), b.getHeight(), marco), marco); }
    static double luz(int c) {
        double[] v = new double[3];
        for (int i = 0; i < 3; i++) { double x = ((c >> (16 - 8 * i)) & 255) / 255.0; v[i] = x <= 0.03928 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4); }
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }
    /** Contraste medio y peor (promedio de cuadros de 8 x 8) del blanco sobre una zona. */
    static double[] contraste(BufferedImage b, int x, int y, int w, int h) {
        double suma = 0, peor = 99; int n = 0;
        for (int j = y; j < y + h; j += 8) for (int i = x; i < x + w; i += 8) {
            double l = 0; for (int k = 0; k < 64; k++) l += luz(b.getRGB(i + k % 8, j + k / 8)) / 64;
            double c = 1.05 / (l + 0.05); suma += c; peor = Math.min(peor, c); n++;
        }
        return new double[]{suma / n, peor};
    }
    /** Foto vertical de mentira, muy clara, con una "cara" arriba. */
    static BufferedImage vertical() {
        int w = 1366, h = 1821; BufferedImage p = new BufferedImage(w, h, 1); Graphics2D q = p.createGraphics(); q.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        q.setPaint(new GradientPaint(0, 0, new Color(0xBFE3FF), 0, h, new Color(0xFFF3D6))); q.fillRect(0, 0, w, h);
        q.setColor(new Color(0xF1D9C0)); q.fillOval(533, 420, 300, 360); q.setColor(new Color(0xE9A15B)); q.fillRoundRect(433, 800, 500, 1100, 200, 200); return p;
    }
    static List<String[]> apps(String... n) { List<String[]> r = new ArrayList<>(); for (String s : n) r.add(new String[]{s.equals("Nuvio") ? "com.nuvio.tv.lite" : "x." + s.toLowerCase(), Pantalla.nombreApp("x", s)}); return r; }
    static String[] hora = {"21:05", "Mié 30 dic"};
    static Clima clima(int codigo, int dia) throws Exception { return Clima.leer("{\"utc_offset_seconds\":-10800,\"current\":{\"temperature_2m\":18.4,\"weather_code\":" + codigo + ",\"is_day\":" + dia + "}}"); }

    static void inicio(String f, BufferedImage foto, Config c, int foco, Clima cl, String ciudad, String... apps) throws Exception {
        Previa p = new Previa(), m = new Previa(); p.foto = m.foto = foto; m.soloFondo = true; float v = foto == null ? 0 : velo(foto, false);
        for (Previa q : new Previa[]{p, m}) Pantalla.inicio(q, Pantalla.botones(q, c, apps(apps)), foco, hora, cl, ciudad, v);
        ImageIO.write(p.im, "png", new File(f + ".png"));
        medir(f, v, m.im, new int[][]{{64, 40, 160, 32}, {1096, 40, 208, 32}, {92, 508, 170, 48}, {92, 576, 168, 24}, {514, 536, 170, 32}, {514, 576, 190, 24}, {88, 672, 160, 32}});
    }
    static void salva(String f, BufferedImage foto, Clima cl) throws Exception {
        Previa p = new Previa(), m = new Previa(); p.foto = m.foto = foto; m.soloFondo = true; float v = velo(foto, true);
        for (Previa q : new Previa[]{p, m}) Pantalla.marco(q, hora, cl, "Santiago", v);
        ImageIO.write(p.im, "png", new File(f + ".png"));
        int negros = 0; for (int y = 0; y < 768; y++) for (int x : new int[]{0, 1365}) if ((p.im.getRGB(x, y) & 0xFFFFFF) == 0) negros++;
        if (negros > 0) throw new IllegalStateException(f + ": bordes negros en " + negros + " puntos");
        medir(f, v, m.im, new int[][]{{64, 640, 144, 40}, {64, 696, 112, 24}, {1120, 688, 184, 32}});
    }
    static void medir(String f, float v, BufferedImage b, int[][] zonas) {
        StringBuilder s = new StringBuilder(new File(f).getName() + " velo " + String.format("%.2f", v) + " contraste medio/peor:");
        for (int[] z : zonas) { double[] c = contraste(b, z[0], z[1], z[2], z[3]); s.append(String.format("  %.1f/%.1f", c[0], c[1])); if (c[0] < 4.5) s.append(" BAJO"); }
        System.out.println(s);
    }

    public static void main(String[] a) throws Exception {
        String[] n = {"medium", "semibold", "bold", "extrabold"}; for (int i = 0; i < 4; i++) letras[i] = Font.createFont(Font.TRUETYPE_FONT, new File(a[1], "letras/archivo-" + n[i] + ".ttf"));
        Map<String, BufferedImage> r = new HashMap<>(); for (File f : new File(a[1], "recursos").listFiles()) r.put(f.getName().replace(".jpg", ""), ImageIO.read(f));
        Config de = new Config(); String d = a[0] + "/";
        inicio(d + "v2-1-inicio", r.get("fondo_lamina"), de, 0, clima(2, 1), "Santiago", "Nuvio");
        inicio(d + "v2-2-fuente", r.get("fondo_lamina"), de, 2, clima(0, 0), "Santiago", "Nuvio");
        inicio(d + "v2-3-cine", r.get("fondo_cine"), de, 0, clima(61, 1), "Santiago", "Nuvio");
        inicio(d + "v2-4-sala", r.get("fondo_sala"), de, 5, clima(95, 1), "Santiago", "Nuvio");
        Config w = new Config(); w.nombre(4, "Wii");
        inicio(d + "v5-A-inicio", r.get("fondo_lamina"), de, 0, clima(0, 0), "Santiago de Chile", "Nuvio", "SmartTube F-Droid");
        inicio(d + "v5-B-smarttube", r.get("fondo_lamina"), de, 1, clima(0, 0), "Santiago de Chile", "Nuvio", "SmartTube F-Droid");
        inicio(d + "v5-C-fuente", r.get("fondo_lamina"), w, 3, clima(0, 0), "Santiago de Chile", "Nuvio", "SmartTube F-Droid");
        inicio(d + "v5-D-sala", r.get("fondo_sala"), de, 0, clima(0, 0), "Santiago de Chile", "Nuvio", "SmartTube F-Droid");
        inicio(d + "v5-E-cine", r.get("fondo_cine"), de, 1, clima(0, 0), "Santiago de Chile", "Nuvio", "SmartTube F-Droid");
        Config c = new Config(); c.nombre(4, "Wii"); c.nombre(0, "Computador de la pieza");
        inicio(d + "v2-5-cargado", vertical(), c, 2, clima(3, 1), "San Pedro de la Paz", "Nuvio", "YouTube", "EShare", "Administrador de archivos");
        inicio(d + "v2-6-sin-nada", null, c, 0, null, "");
        for (int i = 1; i <= 3; i++) salva(d + "v2-7-salva-" + i, r.get("salva_" + i), clima(2, 0));
        salva(d + "v2-8-salva-vertical", vertical(), clima(71, 1));
    }
}
