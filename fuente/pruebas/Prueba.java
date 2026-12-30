package app.hub;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;

/** Pruebas en el PC de todo lo que no depende de la TV. */
class Prueba {
    static int bien, mal;
    static void ver(String que, boolean ok) { if (ok) bien++; else { mal++; System.out.println("FALLA: " + que); } }

    static String[] http(int puerto, String metodo, String ruta, String codigo, byte[] cuerpo) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL("http://127.0.0.1:" + puerto + ruta).openConnection();
        c.setRequestMethod(metodo); c.setReadTimeout(5000);
        if (codigo != null) c.setRequestProperty("X-Codigo", codigo);
        if (cuerpo != null) { c.setDoOutput(true); c.setFixedLengthStreamingMode(cuerpo.length); c.getOutputStream().write(cuerpo); }
        int r = c.getResponseCode();
        InputStream in = r < 400 ? c.getInputStream() : c.getErrorStream();
        return new String[]{"" + r, in == null ? "" : new String(in.readAllBytes(), "UTF-8")};
    }
    static String[] encuadrar(int puerto, String foto, String codigo, String encuadre, byte[] cuerpo) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL("http://127.0.0.1:" + puerto + "/encuadre/" + foto).openConnection();
        c.setRequestMethod("POST"); c.setReadTimeout(5000); c.setDoOutput(true); c.setFixedLengthStreamingMode(cuerpo.length);
        if (codigo != null) c.setRequestProperty("X-Codigo", codigo);
        if (encuadre != null) c.setRequestProperty("X-Encuadre", encuadre);
        c.getOutputStream().write(cuerpo); int r = c.getResponseCode(); InputStream in = r < 400 ? c.getInputStream() : c.getErrorStream();
        return new String[]{"" + r, in == null ? "" : new String(in.readAllBytes(), "UTF-8")};
    }
    /** Mide textos con la letra real; no dibuja. */
    static class Regla implements Lapiz {
        final Font[] f = new Font[4]; final FontRenderContext x = new FontRenderContext(null, true, true);
        Regla(String carpeta) throws Exception { String[] n = {"medium", "semibold", "bold", "extrabold"}; for (int i = 0; i < 4; i++) f[i] = Font.createFont(Font.TRUETYPE_FONT, new File(carpeta, "letras/archivo-" + n[i] + ".ttf")); }
        public float ancho(String t, float s, int p) { return (float) f[p].deriveFont(s).getStringBounds(t, x).getWidth() - (p == TITULO ? 0.045f * s * t.length() : 0); }
        public void caja(float x, float y, float w, float h, float r, int c) { } public void borde(float x, float y, float w, float h, float r, float g, int c) { }
        public void degradado(float x, float y, float w, float h, int a, int b, boolean l) { } public void trazo(String d, float x, float y, float e, float g, int c) { }
        public void texto(String t, float x, float y, float s, int p, int a, int c) { } public void foto() { } public void vidrio(float x, float y, float w, float h, float r) { } public boolean icono(String a, float x, float y, float t) { return false; }
    }
    enum Cat { INPUTSOURCE_TV, INPUTSOURCE_AV, INPUTSOURCE_YPBPR, INPUTSOURCE_HDMI, INPUTSOURCE_APP }
    public static class Item { public int id; public String name; public Cat category; Item(int i, String n, Cat c) { id = i; name = n; category = c; } }
    public static class Lista { final List<Item> l; Lista(Item... i) { l = Arrays.asList(i); } public Object getTVApiSystemInputSource() { return this; } public List<Item> eventSystemInputSourceGetList() { return l; } }
    static Integer entrada(Object api, String d) throws Exception { Cvte.Fuente f = Cvte.elegir(Cvte.listar(api), d); return f == null ? null : f.id; }

    /** Puntos por donde pasa un dibujo, para saber si queda dentro de su cuadro. */
    static float[] caja(String d) {
        final float[] r = {99, 99, -99, -99};
        Trazo.leer(d, new Trazo.Salida() {
            float px, py;
            void p(float x, float y) { r[0] = Math.min(r[0], x); r[1] = Math.min(r[1], y); r[2] = Math.max(r[2], x); r[3] = Math.max(r[3], y); px = x; py = y; }
            public void mover(float x, float y) { p(x, y); } public void linea(float x, float y) { p(x, y); } public void cerrar() { }
            public void curva(float a, float b, float c, float e, float x, float y) { float ox = px, oy = py; for (int i = 1; i <= 8; i++) { float t = i / 8f, u = 1 - t; p(u * u * u * ox + 3 * u * u * t * a + 3 * u * t * t * c + t * t * t * x, u * u * u * oy + 3 * u * u * t * b + 3 * u * t * t * e + t * t * t * y); } }
        });
        return r;
    }

    public static void main(String[] a) throws Exception {
        File dir = Files.createTempDirectory("hub").toFile(), arch = new File(dir, "hub.properties");
        // Configuracion
        Config c = Config.cargar(arch);
        ver("de fabrica", String.join(",", c.nombres).equals("Computador,Wii U,PlayStation 3,TV,") && c.favoritas.size() == 1 && c.marco == 5 && c.fondo.equals("lamina"));
        c.nombre(0, "  Play|Station\n "); c.nombre(1, ""); c.nombre(2, "x".repeat(60)); c.nombre(4, "Wii"); c.lugar("Ñuñoa", "-33.45", "-70.60"); c.minutosMarco(10); c.minutosMarco(7);
        ver("limpia nombres", c.nombres[0].equals("Play Station") && c.nombres[1].equals("HDMI 2") && c.nombres[2].length() == 24);
        ver("cambia fondo", c.fondo("sala") && c.fondo.equals("sala") && !c.fondo("../../otro.jpg") && !c.fondo(null) && c.fondo.equals("sala"));
        c.guardar(arch); c.guardar(arch); Config d = Config.cargar(arch);
        ver("guarda y lee", d.nombres[0].equals("Play Station") && d.nombres[4].equals("Wii") && d.ciudad.equals("Ñuñoa") && d.lat == -33.45 && d.marco == 10 && d.fondo.equals("sala"));
        d.nombre(4, ""); d.guardar(arch); ver("AV vuelve a esconderse", Config.cargar(arch).nombres[4].isEmpty());
        d.lugar("X", "200", "0"); ver("lugar invalido", d.ciudad.isEmpty());
        ver("saca Nuvio por componente", d.esFavorita("com.nuvio.tv.lite/com.nuvio.Main") && d.alternar("com.nuvio.tv.lite/com.nuvio.Main") && d.favoritas.isEmpty());
        for (int i = 0; i < 4; i++) d.alternar("p" + i + "/c"); ver("tope de favoritas", !d.alternar("p9/c") && d.favoritas.size() == 4);
        ver("desinstalar libera su lugar", !d.olvidar("p") && d.olvidar("p2") && d.favoritas.toString().equals("[p0/c, p1/c, p3/c]") && d.alternar("p9/c") && d.olvidar("p9") && d.alternar("p2/c"));
        d.principal("p2/c"); ver("poner en grande", String.join(",", d.favoritas).equals("p2/c,p0/c,p1/c,p3/c"));
        d.principal("n/c"); ver("poner en grande con lista llena", String.join(",", d.favoritas).equals("n/c,p2/c,p0/c,p1/c"));
        d.favoritas.clear(); d.guardar(arch); ver("recuerda quedar sin favoritas", Config.cargar(arch).favoritas.isEmpty());
        Files.write(arch.toPath(), "nombre0=HDMI 1\ncolor0=3\nfondo=f123.jpg\nfavoritas=com.nuvio.tv.lite|\n".getBytes()); d = Config.cargar(arch);
        ver("lee la configuracion de la version anterior", d.nombres[0].equals("Computador") && d.fondo.equals("lamina") && d.favoritas.size() == 1);
        Files.write(arch.toPath(), new byte[]{'a', '=', '\\', 'u', 'Z', 'Z'}); ver("archivo danado no bota el inicio", Config.cargar(arch).nombres[0].equals("Computador"));
        Files.delete(arch.toPath());
        // Iconos segun el nombre
        String[][] ap = {{"PlayStation 3", Dibujos.MANDO}, {"ps2", Dibujos.MANDO}, {"Play", Dibujos.MANDO}, {"Wii U", Dibujos.WII_U}, {"WiiU", Dibujos.WII_U}, {"Wii", Dibujos.WII}, {"La wii normal", Dibujos.WII}, {"Switch", Dibujos.SWITCH},
                {"Computador", Dibujos.COMPUTADOR}, {"PC pieza", Dibujos.COMPUTADOR}, {"TV", Dibujos.TV}, {"HDMI 2", Dibujos.HDMI}, {"Algo", Dibujos.HDMI}};
        for (String[] x : ap) ver("icono de " + x[0], Dibujos.aparato(x[0]).equals(x[1]));
        List<String> dib = new ArrayList<>(); for (String[] x : ap) dib.add(x[1]); dib.add(Dibujos.NUVIO); dib.add(Dibujos.VIDEO); for (String[] x : Dibujos.CIELO) for (String y : x) if (!y.isEmpty()) dib.add(y);
        for (String x : dib) { float[] q = caja(x); ver("dibujo dentro de su cuadro " + x.substring(0, 12) + Arrays.toString(q), q[0] >= 0.9 && q[1] >= 0.9 && q[2] <= 23.1 && q[3] <= 23.1); }
        float[] cir = caja("M16 12a4 4 0 1 1-8 0 4 4 0 0 1 8 0z"); ver("arcos bien convertidos " + Arrays.toString(cir), Math.abs(cir[0] - 8) < .01 && Math.abs(cir[1] - 8) < .02 && Math.abs(cir[2] - 16) < .01 && Math.abs(cir[3] - 16) < .02);
        // Entradas de la TV
        Lista tv = new Lista(new Item(0, "TV", Cat.INPUTSOURCE_TV), new Item(1, "AV", Cat.INPUTSOURCE_AV), new Item(2, "YPbPr", Cat.INPUTSOURCE_YPBPR), new Item(4, "HDMI1", Cat.INPUTSOURCE_HDMI), new Item(5, "HDMI2", Cat.INPUTSOURCE_HDMI), new Item(6, "HDMI3", Cat.INPUTSOURCE_HDMI), new Item(7, "Android", Cat.INPUTSOURCE_APP));
        ver("entradas", entrada(tv, "hdmi1") == 4 && entrada(tv, "hdmi2") == 5 && entrada(tv, "hdmi3") == 6 && entrada(tv, "tv") == 0 && entrada(tv, "av") == 1);
        ver("TV sin AV", entrada(new Lista(new Item(0, "TV", Cat.INPUTSOURCE_TV), new Item(4, "HDMI1", Cat.INPUTSOURCE_HDMI)), "av") == null);
        // Fotos: siempre llenan la pantalla
        for (int[] x : new int[][]{{1366, 768}, {1366, 1821}, {1366, 2400}, {4000, 768}, {300, 200}, {640, 640}, {1920, 1080}, {1, 5000}}) {
            float[] z = Pantalla.recorte(x[0], x[1]);
            ver("sin bordes " + x[0] + "x" + x[1] + Arrays.toString(z), z[0] <= 0.01 && z[1] <= 0.01 && z[0] + z[2] >= 1365.99 && z[1] + z[3] >= 767.99 && Math.abs(z[2] / z[3] - x[0] / (float) x[1]) < 0.01 * z[2] / z[3]);
        }
        Pantalla.Imagen blanca = (y, q) -> Arrays.fill(q, -1), negra = (y, q) -> Arrays.fill(q, 0xFF000000);
        for (boolean m : new boolean[]{false, true}) ver("oscurece solo lo claro " + m, Pantalla.velo(Pantalla.claridad(blanca, 1366, 1821, m), m) > 0.2 && Pantalla.velo(Pantalla.claridad(negra, 300, 200, m), m) == 0);
        // Pantalla
        Regla regla = new Regla(a[0]); Config largo = new Config(); for (int i = 0; i < 5; i++) largo.nombre(i, "Computador de la pieza " + i); Config wii = new Config(); wii.nombre(4, "Wii");
        for (Config cc : new Config[]{new Config(), wii, largo}) for (int n = 0; n <= 4; n++) {
            List<String[]> f = new ArrayList<>(); for (int i = 0; i < n; i++) f.add(new String[]{"p" + i, i == 2 ? "Administrador de archivos" : "App " + i});
            List<Pantalla.Boton> l = Pantalla.botones(regla, cc, f); int nf = cc == wii || cc == largo ? 5 : 4;
            boolean dentro = true, choca = false; Set<Integer> llega = new HashSet<>(Collections.singleton(0)); Deque<Integer> cola = new ArrayDeque<>(llega);
            for (Pantalla.Boton b : l) { dentro &= b.x >= 64 && b.x + b.w <= 1302 && b.y + b.h <= 720; for (Pantalla.Boton o : l) choca |= o != b && b.x < o.x + o.w && o.x < b.x + b.w && b.y < o.y + o.h && o.y < b.y + b.h; }
            while (!cola.isEmpty()) { int i = cola.pop(); for (int[] v : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) { int j = Pantalla.mover(l, i, v[0], v[1]); if (llega.add(j)) cola.add(j); } }
            ver("botones dentro y sin chocar con " + nf + " fuentes y " + n + " apps", dentro && !choca && l.size() == nf + 2 + Math.max(1, n));
            ver("las flechas llegan a todo con " + n, llega.size() == l.size());
            ver("toque con " + n, Pantalla.en(l, l.get(1).x + 5, l.get(1).y + 5) == 1 && Pantalla.en(l, 2, 2) == -1);
            Pantalla.Boton bajo = l.get(Pantalla.mover(l, 0, 0, 1)), der = l.get(Pantalla.mover(l, 0, 1, 0));
            ver("cada app en su tarjeta con " + n, l.stream().filter(b -> b.y == Pantalla.Y_APP).count() == Math.max(1, n) && l.stream().filter(b -> b.y != Pantalla.Y_APP).allMatch(b -> b.y == Pantalla.Y_BARRA));
            if (n > 1) ver("tarjetas separadas con " + n, l.get(1).x - l.get(0).x - l.get(0).w >= 20);
            ver("abajo va a las fuentes con " + nf + "/" + n, bajo.tipo == Pantalla.FUENTE);
            ver("derecha va a las otras apps con " + nf + "/" + n, n > 1 ? der.id.equals("p1") : der == l.get(0));
            ver("arriba se vuelve con " + nf + "/" + n, Pantalla.mover(l, l.indexOf(bajo), 0, -1) == 0);
            ver("teclas 1 a " + nf, l.stream().filter(b -> b.tipo == Pantalla.FUENTE).allMatch(b -> b.id.equals(Config.DESTINOS[b.numero - 1])));
        }
        List<String[]> par = Arrays.asList(new String[]{"com.nuvio.tv.lite/x", Pantalla.nombreApp("com.nuvio.tv.lite/x", "NuvioTV Lite")}, new String[]{"app.smarttube.fdroid/x", Pantalla.nombreApp("app.smarttube.fdroid/x", "SmartTube F-Droid")});
        ver("nombres cortos", par.get(0)[1].equals("Nuvio") && par.get(1)[1].equals("SmartTube") && Pantalla.sinTienda("F-Droid").equals("F-Droid") && Pantalla.sinTienda("Aurora (F-Droid)").equals("Aurora") && Pantalla.sinTienda("YouTube").equals("YouTube"));
        ver("descripciones", Pantalla.describir(par.get(0)[0]).equals("Películas y series") && Pantalla.describir(par.get(1)[0]).equals("Alternativa a YouTube") && Pantalla.describir("com.google.android.youtube.tv/x").equals("Videos") && Pantalla.describir("otra/x").isEmpty());
        int[] bg = Pantalla.borrosa(blanca, 1366, 1821), gr = Pantalla.borrosa((y, q) -> { for (int i = 0; i < q.length; i++) q[i] = i % 2 == 0 ? 0xFFFF8000 : 0xFF000000; }, 2732, 1536);
        ver("desenfoque parejo", bg.length == Pantalla.BW * Pantalla.BH && Arrays.stream(bg).allMatch(x -> x == -1) && Pantalla.borrosa(negra, 9, 2000)[500] == 0xFF000000 && (gr[8000] >>> 24) == 255 && (gr[8000] & 255) == 0);
        List<Pantalla.Boton> l = Pantalla.botones(regla, new Config(), new ArrayList<>());
        ver("orillas", Pantalla.mover(l, 0, -1, 0) == 0 && Pantalla.mover(l, 0, 0, -1) == 0 && Pantalla.mover(l, l.size() - 1, 1, 0) == l.size() - 1);
        ver("sin apps elegidas ofrece todas", l.get(0).id.equals("apps") && l.get(0).tipo == Pantalla.PRINCIPAL);
        // Clima y hora
        Clima k = Clima.leer("{\"utc_offset_seconds\":-10800,\"current_units\":{\"temperature_2m\":\"C\",\"weather_code\":\"wmo\"},\"current\":{\"time\":\"x\",\"temperature_2m\":-0.4,\"weather_code\":61,\"is_day\":1}}");
        ver("lee clima", k.grados == 0 && k.tipo == Clima.LLUVIA && k.zonaSeg == -10800);
        String[] h = Clima.horaYFecha(1798585500000L, k); ver("hora de la ciudad " + h[0] + " " + h[1], h[0].matches("\\d{1,2}:\\d\\d") && h[1].matches("(Dom|Lun|Mar|Mié|Jue|Vie|Sáb) \\d{1,2} dic"));
        k.ajusteMs = 3600000; ver("corrige reloj de la TV", !Clima.horaYFecha(1798585500000L, k)[0].equals(h[0]));
        int[][] t = {{0, 0, 1}, {1, 0, 1}, {0, 1, 0}, {2, 2, 1}, {2, 3, 0}, {3, 4, 1}, {3, 4, 0}, {45, 5, 1}, {55, 6, 1}, {75, 7, 0}, {82, 6, 1}, {86, 7, 1}, {99, 8, 0}};
        for (int[] x : t) ver("codigo " + x[0], Clima.leer("{\"utc_offset_seconds\":0,\"current\":{\"temperature_2m\":1,\"weather_code\":" + x[0] + ",\"is_day\":" + x[2] + "}}").tipo == x[1]);
        try { Clima.leer("{\"error\":true}"); ver("respuesta mala", false); } catch (IOException e) { ver("respuesta mala", true); }
        // Servidor
        List<String> avisos = Collections.synchronizedList(new ArrayList<>());
        Servidor s = new Servidor(dir, "<h1>hola</h1>".getBytes(), "482913", n -> ("mini " + n).getBytes(), avisos::add); int p = s.abrir(18090);
        ver("pagina sin codigo", http(p, "GET", "/", null, null)[1].contains("hola"));
        ver("estado exige codigo", http(p, "GET", "/estado", null, null)[0].equals("403") && http(p, "GET", "/estado", "000000", null)[0].equals("403"));
        ver("guardar exige codigo", http(p, "POST", "/guardar", null, "nombre0=Pirata".getBytes())[0].equals("403") && !arch.exists());
        String[] r = http(p, "POST", "/guardar", "482913", "nombre0=Play+%22S%22&nombre3=Tele&nombre4=Wii&ciudad=Vi%C3%B1a&lat=-33.02&lon=-71.55&marco=20".getBytes());
        c = Config.cargar(arch); ver("guarda desde el telefono", r[0].equals("200") && c.nombres[0].equals("Play \"S\"") && c.nombres[1].equals("Wii U") && c.nombres[4].equals("Wii") && c.ciudad.equals("Viña") && c.marco == 20 && avisos.contains("Cambios guardados"));
        ver("json bien escapado", r[1].contains("\"nombre\":\"Play \\\"S\\\"\"") && Servidor.json("</script>").equals("\"\\u003c/script>\""));
        byte[] jpg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3};
        ver("rechaza lo que no es foto", http(p, "POST", "/foto", "482913", "hola mundo".getBytes())[0].equals("415"));
        ver("foto del salvapantalla no toca el fondo", http(p, "POST", "/foto", "482913", jpg)[0].equals("200") && Servidor.fotos(dir).length == 1 && Config.cargar(arch).fondo.equals("lamina"));
        ver("mi imagen antes de mandarla", http(p, "POST", "/fondo", "482913", "cual=mia".getBytes())[0].equals("404") && http(p, "GET", "/foto/fondo.jpg", "482913", null)[0].equals("404"));
        ver("fondo propio exige codigo", http(p, "POST", "/mifondo", null, jpg)[0].equals("403") && !new File(dir, "fondo.jpg").exists());
        ver("fondo propio no entra al salvapantalla", http(p, "POST", "/mifondo", "482913", jpg)[0].equals("200") && http(p, "POST", "/mifondo", "482913", jpg)[0].equals("200") && Servidor.fotos(dir).length == 1 && Config.cargar(arch).fondo.equals("mia") && http(p, "GET", "/foto/fondo.jpg", "482913", null)[0].equals("200"));
        ver("elige otro fondo y vuelve al propio", http(p, "POST", "/fondo", "482913", "cual=cine".getBytes())[0].equals("200") && Config.cargar(arch).fondo.equals("cine") && http(p, "POST", "/fondo", "482913", "cual=mia".getBytes())[1].contains("\"fondo\":\"mia\",\"mia\":true"));
        ver("fondo que no existe", http(p, "POST", "/fondo", "482913", "cual=..%2Fx".getBytes())[0].equals("404") && http(p, "POST", "/fondo", "482913", "".getBytes())[0].equals("404") && Config.cargar(arch).fondo.equals("mia"));
        ver("miniaturas", http(p, "GET", "/incluida/sala", "482913", null)[1].equals("mini sala") && http(p, "GET", "/incluida/sala", null, null)[0].equals("403") && http(p, "GET", "/incluida/mia", "482913", null)[0].equals("404") && http(p, "GET", "/incluida/../x", "482913", null)[0].equals("404"));
        String f = Servidor.fotos(dir)[0].getName();
        byte[] rec = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 9, 9}, rec2 = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 7, 7, 7, 7};
        ver("encuadre exige codigo", encuadrar(p, f, null, "0,0.25,1", rec)[0].equals("403") && !Servidor.completa(dir, f).exists());
        ver("encuadre malo", encuadrar(p, f, "482913", null, rec)[0].equals("400") && encuadrar(p, f, "482913", "0,0.2,1]}", rec)[0].equals("400") && encuadrar(p, f, "482913", "0,2,1", rec)[0].equals("400") && encuadrar(p, "f9.jpg", "482913", "0,0,1", rec)[0].equals("404") && encuadrar(p, "..%2Fhub.properties", "482913", "0,0,1", rec)[0].equals("404") && encuadrar(p, f, "482913", "0,0,1", "hola mundo".getBytes())[0].equals("415") && new File(dir, f).length() == jpg.length);
        String[] en = encuadrar(p, f, "482913", "0,0.25,1", rec);
        ver("reencuadra y guarda la completa", en[0].equals("200") && en[1].endsWith("\"encuadres\":{\"" + f + "\":[0,0.25,1]}}") && new File(dir, f).length() == rec.length && Servidor.completa(dir, f).length() == jpg.length && Servidor.fotos(dir).length == 1 && avisos.contains("Encuadre guardado"));
        en = encuadrar(p, f, "482913", "0.1,0.333333,0.5", rec2);
        ver("reencuadrar otra vez no pierde la completa", en[1].contains("[0.1,0.333333,0.5]") && new File(dir, f).length() == rec2.length && Servidor.completa(dir, f).length() == jpg.length);
        ver("entrega la completa", http(p, "GET", "/completa/" + f, null, null)[0].equals("403") && http(p, "GET", "/completa/" + f, "482913", null)[1].length() == new String(jpg, "UTF-8").length() && http(p, "GET", "/completa/fondo.jpg", "482913", null)[0].equals("200") && http(p, "GET", "/completa/../hub.properties", "482913", null)[0].equals("404") && http(p, "GET", "/foto/completa-" + f, "482913", null)[0].equals("404"));
        ver("encuadra el fondo", encuadrar(p, "fondo.jpg", "482913", "0,0,1", rec)[1].contains("\"fondo.jpg\":[0,0,1]") && Servidor.completa(dir, "fondo.jpg").exists());
        ver("un fondo nuevo olvida el encuadre anterior", !http(p, "POST", "/mifondo", "482913", jpg)[1].contains("\"fondo.jpg\":[") && !Servidor.completa(dir, "fondo.jpg").exists());
        ver("ver foto exige codigo", http(p, "GET", "/foto/" + f, null, null)[0].equals("403") && http(p, "GET", "/foto/" + f, "482913", null)[0].equals("200"));
        ver("no sale de la carpeta", http(p, "GET", "/foto/../hub.properties", "482913", null)[0].equals("404") && http(p, "POST", "/borrar", "482913", "foto=..%2Fhub.properties".getBytes())[0].equals("404") && arch.exists());
        ver("borra foto", http(p, "POST", "/borrar", "482913", ("foto=" + f).getBytes())[0].equals("200") && Servidor.fotos(dir).length == 0 && Config.cargar(arch).fondo.equals("mia") && Arrays.stream(dir.list()).noneMatch(x -> x.contains(f)));
        try (Socket x = new Socket("127.0.0.1", p)) { x.getOutputStream().write("POST /foto HTTP/1.1\r\nX-Codigo: 482913\r\nContent-Length: 99999999\r\n\r\n".getBytes()); x.setSoTimeout(4000); ver("foto gigante", new BufferedReader(new InputStreamReader(x.getInputStream())).readLine().contains("413")); }
        try (Socket x = new Socket("127.0.0.1", p)) { x.getOutputStream().write("basura\r\n\r\n".getBytes()); x.setSoTimeout(4000); ver("pedido mal formado", new BufferedReader(new InputStreamReader(x.getInputStream())).readLine().contains("400")); }
        Servidor s2 = new Servidor(dir, new byte[0], "1", n -> null, avisos::add); int p2 = s2.abrir(18090); ver("si el puerto esta ocupado usa otro", p2 != p); s2.cerrar();
        for (int i = 0; i < 8; i++) http(p, "GET", "/estado", "11111" + i, null);
        ver("bloquea tras 8 errores, aun con el codigo bueno", http(p, "GET", "/estado", "482913", null)[0].equals("429"));
        s.cerrar(); Thread.sleep(100);
        try { http(p, "GET", "/", null, null); ver("se cierra", false); } catch (IOException e) { ver("se cierra", true); }
        System.out.println(bien + " pruebas bien, " + mal + " fallas"); if (mal > 0) System.exit(1);
        System.exit(0);
    }
}
