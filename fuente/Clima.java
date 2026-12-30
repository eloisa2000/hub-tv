package app.hub;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Clima de Open-Meteo (gratis, sin cuenta). Solo se envia la ubicacion de la ciudad elegida. */
final class Clima {
    static final int SOL = 0, LUNA = 1, SOL_Y_NUBE = 2, LUNA_Y_NUBE = 3, NUBLADO = 4, NIEBLA = 5, LLUVIA = 6, NIEVE = 7, TORMENTA = 8;
    private static final String[] DIAS = {"Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb"};
    private static final String[] MESES = {"ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"};

    final int grados, tipo;
    /** Desfase horario de la ciudad y diferencia del reloj de la TV, para mostrar bien la hora. */
    final int zonaSeg;
    long ajusteMs;
    long pedido;

    private Clima(int grados, int codigo, boolean dia, int zonaSeg) {
        this.grados = grados;
        this.zonaSeg = zonaSeg;
        tipo = codigo <= 1 ? (dia ? SOL : LUNA) : codigo == 2 ? (dia ? SOL_Y_NUBE : LUNA_Y_NUBE) : codigo == 3 ? NUBLADO : codigo <= 48 ? NIEBLA
                : codigo >= 95 ? TORMENTA : (codigo >= 71 && codigo <= 77) || codigo == 85 || codigo == 86 ? NIEVE : LLUVIA;
    }

    static Clima leer(String json) throws IOException {
        int i = json.indexOf("\"current\":");
        if (i < 0) throw new IOException("Respuesta sin clima");
        String c = json.substring(i);
        return new Clima((int) Math.round(numero(c, "temperature_2m")), (int) numero(c, "weather_code"), numero(c, "is_day") != 0, (int) numero(json, "utc_offset_seconds"));
    }

    private static double numero(String json, String clave) throws IOException {
        Matcher m = Pattern.compile("\"" + clave + "\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)").matcher(json);
        if (!m.find()) throw new IOException("Falta " + clave);
        return Double.parseDouble(m.group(1));
    }

    static Clima pedir(double lat, double lon) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(String.format(Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f&current=temperature_2m,weather_code,is_day&timezone=auto",
                lat, lon)).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(10000);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[4096];
            for (int n; (n = in.read(b)) > 0 && o.size() < 65536; ) o.write(b, 0, n);
            Clima r = leer(o.toString("UTF-8"));
            r.pedido = System.currentTimeMillis();
            long d = c.getDate() == 0 ? 0 : c.getDate() - r.pedido;
            r.ajusteMs = Math.abs(d) > 60000 ? d : 0;
            return r;
        } finally {
            c.disconnect();
        }
    }

    /** {"21:05", "Mié 30 dic"}. Con clima usa la hora de la ciudad; sin el, la de la TV. */
    static String[] horaYFecha(long ahora, Clima c) {
        Calendar k = Calendar.getInstance(c == null ? TimeZone.getDefault() : TimeZone.getTimeZone("GMT"));
        k.setTimeInMillis(c == null ? ahora : ahora + c.ajusteMs + c.zonaSeg * 1000L);
        return new String[]{String.format(Locale.US, "%d:%02d", k.get(Calendar.HOUR_OF_DAY), k.get(Calendar.MINUTE)),
                DIAS[k.get(Calendar.DAY_OF_WEEK) - 1] + " " + k.get(Calendar.DAY_OF_MONTH) + " " + MESES[k.get(Calendar.MONTH)]};
    }
}
