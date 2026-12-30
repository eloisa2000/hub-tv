package app.hub;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Habla con el servicio de TV de las placas CVTE por reflexion (sus clases vienen en el firmware).
 * Nombres de metodos y campos tomados de dos proyectos publicos para el mismo chip (MT5510, Android 7):
 * dark-knight-soul/cvte-android-tv-launcher (MIT) y sacalu2202-a11y/starlight-smart-tv-debloat-upgrades (MIT).
 */
final class Cvte {
    static final class Fuente {
        final int id;
        final String nombre, categoria, estado;

        Fuente(int id, String nombre, String categoria, String estado) {
            this.id = id;
            this.nombre = nombre;
            this.categoria = categoria;
            this.estado = estado;
        }

        boolean esHdmi() {
            return categoria.contains("HDMI") || nombre.toUpperCase().contains("HDMI");
        }

        boolean esTv() {
            return Pattern.matches("INPUTSOURCE_(TV|ATV|DTV|DVBT|DVBC|DVBS|ATSC|DTMB|ISDB\\w*)", categoria)
                    || (categoria.isEmpty() && Pattern.matches("(?i)[AD]?TV", nombre.trim()));
        }

        boolean esAv() {
            return Pattern.matches("INPUTSOURCE_(AV|CVBS)_?\\d?", categoria)
                    || (categoria.isEmpty() && Pattern.matches("(?i)(AV|CVBS)\\s?\\d?", nombre.trim()));
        }

        /** Las que no son una entrada fisica (el propio Android) o el fabricante oculta. */
        boolean visible() {
            return id >= 0 && !estado.equals("INPUT_STATUS_HIDE")
                    && !categoria.equals("INPUTSOURCE_APP") && !categoria.equals("INPUTSOURCE_STORAGE");
        }

        String titulo() {
            if (!nombre.trim().isEmpty()) return nombre.trim();
            return categoria.isEmpty() ? "Entrada " + id : categoria.replace("INPUTSOURCE_", "");
        }

        @Override public String toString() {
            return titulo() + " [id " + id + ", " + categoria + "]";
        }
    }

    private Cvte() { }

    static List<Fuente> listar(Object api) throws Exception {
        Object lista = llamar(entradas(api), "eventSystemInputSourceGetList");
        List<Fuente> r = new ArrayList<>();
        if (!(lista instanceof List)) return r;
        for (Object e : (List<?>) lista) {
            if (e == null) continue;
            Fuente f = new Fuente(((Number) campo(e, "id")).intValue(), texto(e, "name"), texto(e, "category"), texto(e, "status"));
            if (f.visible()) r.add(f);
        }
        return r;
    }

    static void cambiar(Object api, int id) throws Exception {
        Object r = llamar(entradas(api), "eventSystemInputSourceSetInputSource", id);
        if (Boolean.FALSE.equals(r)) throw new IllegalStateException("La TV rechazo cambiar a la entrada " + id);
    }

    /** destino: "hdmi1", "hdmi2", "hdmi3", "tv" o "av". Devuelve null si la TV no tiene esa entrada. */
    static Fuente elegir(List<Fuente> todas, String destino) {
        if (destino.equals("tv")) {
            for (Fuente f : todas) if (f.esTv()) return f;
            return null;
        }
        if (destino.equals("av")) {
            for (Fuente f : todas) if (f.esAv()) return f;
            return null;
        }
        int n = Integer.parseInt(destino.substring("hdmi".length()));
        List<Fuente> hdmi = new ArrayList<>();
        for (Fuente f : todas) if (f.esHdmi()) hdmi.add(f);
        // Primero por el numero del nombre; si los nombres no traen numero, por orden de id.
        boolean numeradas = false;
        for (Fuente f : hdmi) {
            if (Pattern.compile("(?i)hdmi\\D{0,3}" + n + "(?!\\d)").matcher(f.nombre).find()) return f;
            numeradas |= Pattern.compile("(?i)hdmi\\D{0,3}\\d").matcher(f.nombre).find();
        }
        if (numeradas) return null;
        Collections.sort(hdmi, new Comparator<Fuente>() {
            @Override public int compare(Fuente a, Fuente b) { return Integer.compare(a.id, b.id); }
        });
        return n <= hdmi.size() ? hdmi.get(n - 1) : null;
    }

    private static Object entradas(Object api) throws Exception {
        Object r = llamar(api, "getTVApiSystemInputSource");
        if (r == null) throw new IllegalStateException("El servicio de TV no entrego el control de entradas");
        return r;
    }

    private static Object llamar(Object o, String metodo, Object... args) throws Exception {
        for (Method m : o.getClass().getMethods()) {
            if (!m.getName().equals(metodo) || m.getParameterTypes().length != args.length) continue;
            m.setAccessible(true);
            return m.invoke(o, args);
        }
        throw new NoSuchMethodException(metodo);
    }

    private static Object campo(Object o, String nombre) throws Exception {
        return o.getClass().getField(nombre).get(o);
    }

    private static String texto(Object o, String nombre) {
        try {
            Object v = campo(o, nombre);
            return v == null ? "" : v instanceof Enum ? ((Enum<?>) v).name() : v.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
