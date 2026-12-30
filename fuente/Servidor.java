package app.hub;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * Pagina de configuracion para el telefono. Solo vive mientras la TV muestra su direccion y su codigo.
 * El codigo viaja en una cabecera propia: otra pagina web abierta en la misma red no puede enviarla.
 */
final class Servidor {
    interface Aviso { void paso(String texto); }
    /** Miniaturas de los fondos que vienen en la app. */
    interface Incluidas { byte[] leer(String fondo) throws IOException; }

    static final int MAX_FOTO = 3 * 1024 * 1024, MAX_FOTOS = 40, MAX_ERRORES = 8;

    private final File carpeta, archivo;
    private final byte[] pagina;
    private final String codigo;
    private final Incluidas incluidas;
    private final Aviso aviso;
    private final ExecutorService hilos = Executors.newFixedThreadPool(4);
    private ServerSocket puerta;
    private int errores;

    Servidor(File carpeta, byte[] pagina, String codigo, Incluidas incluidas, Aviso aviso) {
        this.carpeta = carpeta;
        this.archivo = new File(carpeta, "hub.properties");
        this.pagina = pagina;
        this.codigo = codigo;
        this.incluidas = incluidas;
        this.aviso = aviso;
    }

    /**
     * Al reencuadrar, la imagen que muestra la TV pasa a ser solo el recorte; la completa queda guardada con este nombre
     * (y el recorte elegido, en un .txt), para poder cambiarlo despues sin perder nada.
     */
    static File completa(File carpeta, String foto) { return new File(carpeta, "completa-" + foto); }
    private static final String PARTE = "(0|1|0\\.\\d{1,6})";

    private boolean hay(String n) { return (esFoto(n) || n.equals(Config.ARCHIVO_MIA)) && new File(carpeta, n).isFile(); }

    private void olvidarCompleta(String foto) {
        completa(carpeta, foto).delete();
        new File(carpeta, "completa-" + foto + ".txt").delete();
    }

    static boolean esFoto(String n) { return n.matches("f\\d{1,16}\\.jpg"); }

    /** Fotos del salvapantalla, de la mas antigua a la mas nueva. */
    static File[] fotos(File carpeta) {
        File[] l = carpeta.listFiles((d, n) -> esFoto(n));
        if (l == null) return new File[0];
        Arrays.sort(l, (a, b) -> a.getName().length() != b.getName().length()
                ? a.getName().length() - b.getName().length() : a.getName().compareTo(b.getName()));
        return l;
    }

    /** Devuelve el puerto que quedo abierto. */
    int abrir(int desde) throws IOException {
        for (int p = desde; ; p++) {
            ServerSocket s = new ServerSocket();
            try {
                s.setReuseAddress(true);
                s.bind(new InetSocketAddress(p), 16);
                puerta = s;
                break;
            } catch (IOException e) {
                s.close();
                if (p >= desde + 9) throw e;
            }
        }
        Thread t = new Thread(this::aceptar, "hub-telefono");
        t.setDaemon(true);
        t.start();
        return puerta.getLocalPort();
    }

    void cerrar() {
        try { if (puerta != null) puerta.close(); } catch (IOException ignored) { }
        hilos.shutdown();
    }

    private void aceptar() {
        while (!puerta.isClosed()) {
            try {
                final Socket s = puerta.accept();
                try {
                    hilos.execute(() -> atender(s));
                } catch (RejectedExecutionException e) {
                    s.close();
                }
            } catch (IOException e) {
                if (puerta.isClosed()) return;
            }
        }
    }

    private void atender(Socket socket) {
        try (Socket s = socket) {
            s.setSoTimeout(15000);
            InputStream in = new BufferedInputStream(s.getInputStream());
            OutputStream out = s.getOutputStream();
            String[] pedido = linea(in).split(" ");
            Map<String, String> cab = new HashMap<>();
            for (String l; !(l = linea(in)).isEmpty(); ) {
                int i = l.indexOf(':');
                if (i > 0) cab.put(l.substring(0, i).trim().toLowerCase(Locale.ROOT), l.substring(i + 1).trim());
                if (cab.size() > 60) throw new IOException("Demasiadas cabeceras");
            }
            if (pedido.length < 2) { responder(out, 400, "text/plain", "Pedido invalido"); return; }
            String ruta = pedido[1].split("\\?")[0];
            boolean post = pedido[0].equals("POST");
            if (!post && !pedido[0].equals("GET")) { responder(out, 405, "text/plain", "No permitido"); return; }
            if (!post && ruta.equals("/")) { responder(out, 200, "text/html; charset=utf-8", pagina); return; }
            int largo = 0;
            if (post) {
                try { largo = Integer.parseInt(cab.get("content-length")); } catch (NumberFormatException e) { largo = -1; }
                if (largo < 0 || largo > MAX_FOTO) { responder(out, 413, "text/plain", "La foto es muy pesada"); return; }
            }
            int permiso = revisar(cab.get("x-codigo"));
            if (permiso != 200) {
                responder(out, permiso, "text/plain", permiso == 429
                        ? "Demasiados intentos. En la TV, sal de esta pantalla y vuelve a entrar para tener otro código." : "Código incorrecto");
                return;
            }
            byte[] cuerpo = new byte[largo];
            for (int n = 0, k; n < largo; n += k) if ((k = in.read(cuerpo, n, largo - n)) < 0) throw new IOException("Se corto el envio");
            if (post) recibir(out, ruta, cuerpo, cab.get("x-encuadre")); else entregar(out, ruta);
        } catch (IOException | RuntimeException ignored) {
            // El telefono se desconecto o mando algo mal formado: no afecta a la TV.
        }
    }

    private synchronized int revisar(String c) {
        if (errores >= MAX_ERRORES) return 429;
        if (c != null && MessageDigest.isEqual(c.getBytes(), codigo.getBytes())) { errores = 0; return 200; }
        if (c != null && !c.isEmpty()) errores++;
        return errores >= MAX_ERRORES ? 429 : 403;
    }

    private void entregar(OutputStream out, String ruta) throws IOException {
        if (ruta.equals("/estado")) {
            responder(out, 200, "application/json; charset=utf-8", estado());
        } else if (ruta.startsWith("/incluida/") && Arrays.asList(Config.FONDOS).contains(ruta.substring(10))) {
            responder(out, 200, "image/jpeg", incluidas.leer(ruta.substring(10)));
        } else if (ruta.startsWith("/foto/") && hay(ruta.substring(6))) {
            responder(out, 200, "image/jpeg", leer(new File(carpeta, ruta.substring(6))));
        } else if (ruta.startsWith("/completa/") && hay(ruta.substring(10))) {
            File f = completa(carpeta, ruta.substring(10));
            responder(out, 200, "image/jpeg", leer(f.isFile() ? f : new File(carpeta, ruta.substring(10))));
        } else {
            responder(out, 404, "text/plain", "No existe");
        }
    }

    private static byte[] leer(File f) throws IOException {
        byte[] b = new byte[(int) f.length()];
        try (InputStream in = new FileInputStream(f)) {
            for (int n = 0, k; n < b.length && (k = in.read(b, n, b.length - n)) > 0; ) n += k;
        }
        return b;
    }

    private synchronized void recibir(OutputStream out, String ruta, byte[] cuerpo, String encuadre) throws IOException {
        Config c = Config.cargar(archivo);
        boolean fondo = ruta.equals("/mifondo"), recorte = ruta.startsWith("/encuadre/") && hay(ruta.substring(10));
        if (fondo || recorte || ruta.equals("/foto")) {
            boolean jpeg = cuerpo.length > 4 && (cuerpo[0] & 255) == 0xFF && (cuerpo[1] & 255) == 0xD8 && (cuerpo[2] & 255) == 0xFF;
            if (!jpeg) { responder(out, 415, "text/plain", "Eso no es una foto JPG"); return; }
            if (recorte && (encuadre == null || !encuadre.matches(PARTE + "," + PARTE + "," + PARTE))) { responder(out, 400, "text/plain", "Falta el encuadre"); return; }
            if (!fondo && !recorte && fotos(carpeta).length >= MAX_FOTOS) { responder(out, 409, "text/plain", "Ya hay " + MAX_FOTOS + " fotos. Borra alguna primero."); return; }
            if (carpeta.getUsableSpace() < 200L * 1024 * 1024) { responder(out, 507, "text/plain", "La TV tiene poco espacio libre"); return; }
            long id = System.currentTimeMillis();
            File f = new File(carpeta, recorte ? ruta.substring(10) : Config.ARCHIVO_MIA);
            while (!fondo && !recorte && (f = new File(carpeta, "f" + id + ".jpg")).exists()) id++;
            File t = new File(carpeta, "recibiendo.tmp");
            try (FileOutputStream o = new FileOutputStream(t)) { o.write(cuerpo); }
            if (recorte) {
                File toda = completa(carpeta, f.getName());
                if (!toda.isFile() && !f.renameTo(toda)) throw new IOException("No pude guardar la foto completa");
                try (FileOutputStream o = new FileOutputStream(toda.getPath() + ".txt")) { o.write(encuadre.getBytes("UTF-8")); }
            } else olvidarCompleta(f.getName());
            if (!t.renameTo(f) && !(f.delete() && t.renameTo(f))) throw new IOException("No pude guardar la foto");
            if (fondo) { c.fondo(Config.MIA); c.guardar(archivo); }
            aviso.paso(recorte ? "Encuadre guardado" : fondo ? "Fondo cambiado" : "Foto recibida");
        } else {
            Map<String, String> p = formulario(cuerpo);
            String foto = p.get("foto");
            if (ruta.equals("/guardar")) {
                for (int i = 0; i < Config.DESTINOS.length; i++) if (p.containsKey("nombre" + i)) c.nombre(i, p.get("nombre" + i));
                c.lugar(p.get("ciudad"), p.get("lat"), p.get("lon"));
                try { c.minutosMarco(Integer.parseInt(p.get("marco"))); } catch (NumberFormatException ignored) { }
                aviso.paso("Cambios guardados");
            } else if (ruta.equals("/fondo") && (!Config.MIA.equals(p.get("cual")) || new File(carpeta, Config.ARCHIVO_MIA).isFile()) && c.fondo(p.get("cual"))) {
                aviso.paso("Fondo cambiado");
            } else if (ruta.equals("/borrar") && foto != null && esFoto(foto)) {
                new File(carpeta, foto).delete();
                olvidarCompleta(foto);
                aviso.paso("Foto borrada");
            } else {
                responder(out, 404, "text/plain", "No existe");
                return;
            }
            c.guardar(archivo);
        }
        responder(out, 200, "application/json; charset=utf-8", estado());
    }

    private String estado() {
        Config c = Config.cargar(archivo);
        StringBuilder s = new StringBuilder("{\"fuentes\":[");
        for (int i = 0; i < Config.DESTINOS.length; i++)
            s.append(i > 0 ? "," : "").append("{\"entrada\":").append(json(Config.ENTRADAS[i])).append(",\"nombre\":").append(json(c.nombres[i])).append('}');
        s.append("],\"aparatos\":[");
        for (int i = 0; i < Config.APARATOS.length; i++) s.append(i > 0 ? "," : "").append(json(Config.APARATOS[i]));
        s.append("],\"fondos\":[");
        for (int i = 0; i < Config.FONDOS.length; i++)
            s.append(i > 0 ? "," : "").append("[").append(json(Config.FONDOS[i])).append(',').append(json(Config.NOMBRES_FONDO[i])).append(']');
        s.append("],\"ciudad\":").append(json(c.ciudad)).append(",\"lat\":").append(c.lat).append(",\"lon\":").append(c.lon)
                .append(",\"marco\":").append(c.marco).append(",\"fondo\":").append(json(c.fondo))
                .append(",\"mia\":").append(new File(carpeta, Config.ARCHIVO_MIA).isFile()).append(",\"fotos\":[");
        File[] f = fotos(carpeta);
        for (int i = 0; i < f.length; i++) s.append(i > 0 ? "," : "").append(json(f[i].getName()));
        s.append("],\"encuadres\":{");
        String coma = "";
        for (int i = 0; i <= f.length; i++) {
            String n = i < f.length ? f[i].getName() : Config.ARCHIVO_MIA, e = "";
            File t = new File(carpeta, "completa-" + n + ".txt");
            try { if (t.isFile()) e = new String(leer(t), "UTF-8"); } catch (IOException ignored) { }
            if (!e.matches(PARTE + "," + PARTE + "," + PARTE)) continue;
            s.append(coma).append(json(n)).append(":[").append(e).append(']');
            coma = ",";
        }
        return s.append("}}").toString();
    }

    static String json(String t) {
        StringBuilder s = new StringBuilder("\"");
        for (char c : t.toCharArray()) {
            if (c == '"' || c == '\\') s.append('\\').append(c);
            else if (c < 32 || c == '<' || c == 0x2028 || c == 0x2029) s.append(String.format("\\u%04x", (int) c));
            else s.append(c);
        }
        return s.append('"').toString();
    }

    private static Map<String, String> formulario(byte[] cuerpo) throws IOException {
        Map<String, String> r = new HashMap<>();
        for (String par : new String(cuerpo, "UTF-8").split("&")) {
            int i = par.indexOf('=');
            if (i > 0) r.put(URLDecoder.decode(par.substring(0, i), "UTF-8"), URLDecoder.decode(par.substring(i + 1), "UTF-8"));
        }
        return r;
    }

    private static String linea(InputStream in) throws IOException {
        StringBuilder s = new StringBuilder();
        for (int c; (c = in.read()) != '\n'; ) {
            if (c < 0) throw new IOException("Fin inesperado");
            if (c != '\r') s.append((char) c);
            if (s.length() > 8192) throw new IOException("Linea muy larga");
        }
        return s.toString();
    }

    private static void responder(OutputStream out, int codigo, String tipo, String texto) throws IOException {
        responder(out, codigo, tipo.contains("charset") ? tipo : tipo + "; charset=utf-8", texto.getBytes("UTF-8"));
    }

    private static void responder(OutputStream out, int codigo, String tipo, byte[] b) throws IOException {
        out.write(("HTTP/1.1 " + codigo + (codigo == 200 ? " OK" : " Error") + "\r\nContent-Type: " + tipo + "\r\nContent-Length: " + b.length
                + "\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\nReferrer-Policy: no-referrer"
                + "\r\nConnection: close\r\n\r\n").getBytes("ISO-8859-1"));
        out.write(b);
        out.flush();
    }
}
