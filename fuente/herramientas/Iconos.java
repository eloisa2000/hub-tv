import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Dibuja el icono y el banner: java Iconos.java <carpeta> <texto> <color hex> */
class Iconos {
    static void dibujar(File f, int w, int h, String t, Color c) throws Exception {
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, c, w, h, c.darker().darker()));
        if (w == h) g.fill(new RoundRectangle2D.Double(0, 0, w, h, w / 5.0, w / 5.0)); else g.fillRect(0, 0, w, h);
        g.setColor(Color.WHITE);
        double cx = w / 2.0, a = h * 0.34, y = h * 0.20, b = a * 0.62; // pantalla con pie
        g.setStroke(new BasicStroke(h / 28f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new RoundRectangle2D.Double(cx - a / 2 * 1.5, y, a * 1.5, b * 1.35, h / 20.0, h / 20.0));
        g.draw(new Line2D.Double(cx - a / 3, y + b * 1.35 + h / 14.0, cx + a / 3, y + b * 1.35 + h / 14.0));
        int tam = h / 4; FontMetrics m;
        do { g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, tam--)); m = g.getFontMetrics(); } while (m.stringWidth(t) > w * 0.86);
        g.drawString(t, (float) (cx - m.stringWidth(t) / 2.0), h * 0.86f);
        g.dispose();
        ImageIO.write(im, "png", f);
    }
    public static void main(String[] s) throws Exception {
        Color c = Color.decode(s[2]);
        dibujar(new File(s[0], "icono.png"), 192, 192, s[1], c);
        dibujar(new File(s[0], "banner.png"), 320, 180, s[1], c);
    }
}
