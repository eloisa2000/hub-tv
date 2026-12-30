package app.hub;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

/** Aparatos de cada entrada, apps del inicio, ciudad, fondo y salvapantalla. Se guarda en un archivo propio de la app. */
final class Config {
    static final String[] DESTINOS = {"hdmi1", "hdmi2", "hdmi3", "tv", "av"};
    static final String[] ENTRADAS = {"HDMI 1", "HDMI 2", "HDMI 3", "TV", "AV"};
    /** AV (los cables amarillo, blanco y rojo) parte sin nombre: asi no aparece en el inicio. */
    static final String[] DE_FABRICA = {"Computador", "Wii U", "PlayStation 3", "TV", ""};
    static final String[] APARATOS = {"Computador", "Wii U", "PlayStation 3", "Switch", "Wii"};
    static final int AV = 4;
    static final String[] FONDOS = {"lamina", "cine", "sala"}, NOMBRES_FONDO = {"Lámina de planetas", "Lámina en el cine", "Sala de cine"};
    /** Fondo elegido por el usuario: una sola imagen, aparte de las fotos del salvapantalla. */
    static final String MIA = "mia", ARCHIVO_MIA = "fondo.jpg";
    static final int[] MINUTOS_MARCO = {0, 5, 10, 20};
    static final int MAX_FAVORITAS = 4, MAX_NOMBRE = 24;

    final String[] nombres = DE_FABRICA.clone();
    final List<String> favoritas = new ArrayList<>(Arrays.asList("com.nuvio.tv.lite"));
    String ciudad = "", fondo = FONDOS[0];
    double lat, lon;
    int marco = 5;

    static Config cargar(File f) {
        Config c = new Config();
        Properties p = new Properties();
        try (InputStream in = new FileInputStream(f)) {
            p.load(in);
        } catch (IOException | IllegalArgumentException e) {
            return c; // primera vez, o archivo danado: valores de fabrica
        }
        for (int i = 0; i < DESTINOS.length; i++) if (p.getProperty("aparato" + i) != null) c.nombre(i, p.getProperty("aparato" + i));
        String fav = p.getProperty("favoritas");
        if (fav != null) {
            c.favoritas.clear();
            for (String s : fav.split("\\|")) if (!s.isEmpty() && c.favoritas.size() < MAX_FAVORITAS) c.favoritas.add(s);
        }
        c.lugar(p.getProperty("ciudad"), p.getProperty("lat"), p.getProperty("lon"));
        c.minutosMarco(entero(p.getProperty("marco"), 5));
        c.fondo(p.getProperty("fondo"));
        return c;
    }

    /** Escribe aparte y luego reemplaza, para no quedar con un archivo a medias si se corta la luz. */
    void guardar(File f) throws IOException {
        Properties p = new Properties();
        for (int i = 0; i < DESTINOS.length; i++) p.setProperty("aparato" + i, nombres[i]);
        StringBuilder s = new StringBuilder();
        for (String a : favoritas) s.append(a).append('|');
        p.setProperty("favoritas", s.toString());
        p.setProperty("ciudad", ciudad);
        p.setProperty("lat", "" + lat);
        p.setProperty("lon", "" + lon);
        p.setProperty("marco", "" + marco);
        p.setProperty("fondo", fondo);
        File t = new File(f.getPath() + ".nuevo");
        try (FileOutputStream o = new FileOutputStream(t)) {
            p.store(o, null);
            o.getFD().sync();
        }
        if (!t.renameTo(f)) {
            f.delete();
            if (!t.renameTo(f)) throw new IOException("No pude guardar " + f.getName());
        }
    }

    /** Sin nombre, la entrada queda libre ("HDMI 2"); la de AV deja de mostrarse. */
    void nombre(int i, String n) {
        n = limpio(n, MAX_NOMBRE);
        nombres[i] = !n.isEmpty() || i == AV ? n : ENTRADAS[i];
    }

    void minutosMarco(int m) { for (int x : MINUTOS_MARCO) if (x == m) marco = m; }

    /** Devuelve false si no existe ese fondo; en ese caso queda el que estaba. */
    boolean fondo(String n) {
        if (n == null || !n.equals(MIA) && !Arrays.asList(FONDOS).contains(n)) return false;
        fondo = n;
        return true;
    }

    void lugar(String nombre, String la, String lo) {
        try {
            double a = Double.parseDouble(la), o = Double.parseDouble(lo);
            String n = limpio(nombre, 40);
            if (!n.isEmpty() && Math.abs(a) <= 90 && Math.abs(o) <= 180) { ciudad = n; lat = a; lon = o; return; }
        } catch (NumberFormatException | NullPointerException ignored) { }
        ciudad = "";
        lat = lon = 0;
    }

    /** Pone o saca una app del inicio. Devuelve false si ya no caben mas. */
    boolean alternar(String app) {
        return sacar(app) || favoritas.size() < MAX_FAVORITAS && favoritas.add(app);
    }

    /** Deja una app como la grande del inicio. Si no cabe, sale la ultima. */
    void principal(String app) {
        sacar(app);
        while (favoritas.size() >= MAX_FAVORITAS) favoritas.remove(favoritas.size() - 1);
        favoritas.add(0, app);
    }

    private boolean sacar(String app) {
        String paquete = app.split("/")[0];
        for (String f : favoritas) if (f.equals(app) || f.equals(paquete)) { favoritas.remove(f); return true; }
        return false;
    }

    /** Se desinstalo: que no siga ocupando un lugar del inicio. */
    boolean olvidar(String paquete) { return favoritas.removeIf(f -> f.split("/")[0].equals(paquete)); }

    boolean esFavorita(String app) { return favoritas.contains(app) || favoritas.contains(app.split("/")[0]); }

    static String limpio(String s, int max) {
        if (s == null) return "";
        s = s.replaceAll("[\\p{Cntrl}|]", " ").trim();
        if (s.length() > max) s = s.substring(0, Character.isHighSurrogate(s.charAt(max - 1)) ? max - 1 : max).trim();
        return s;
    }

    private static int entero(String s, int si) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return si; }
    }
}
