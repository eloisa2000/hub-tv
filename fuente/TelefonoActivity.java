package app.hub;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.Locale;

/** Muestra la direccion y el codigo. La pagina solo existe mientras esta pantalla esta a la vista. */
public final class TelefonoActivity extends Activity {
    private Servidor servidor;
    private TextView direccion, codigo, estado;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setBackgroundColor(0xFF0A0A0A);
        texto(col, "Conecta el celular al mismo Wi-Fi y abre esta dirección en su navegador", 28, 0xD9FFFFFF);
        direccion = texto(col, "", 60, Color.WHITE);
        texto(col, "Código", 28, 0xD9FFFFFF);
        codigo = texto(col, "", 84, Color.WHITE);
        estado = texto(col, "", 26, 0xD9FFFFFF);
        setContentView(col);
    }

    @Override protected void onStart() {
        super.onStart();
        String ip = ip();
        if (ip == null) {
            direccion.setText("La TV no está conectada a la red");
            codigo.setText("—");
            estado.setText("Conéctala al Wi-Fi y vuelve a entrar aquí.");
            return;
        }
        String c = String.format(Locale.US, "%06d", new SecureRandom().nextInt(1000000));
        try {
            servidor = new Servidor(getFilesDir(), leer("pagina"), c, n -> leer("mini_" + n), t -> runOnUiThread(() -> estado.setText(t + ". Presiona Atrás cuando termines.")));
            direccion.setText("http://" + ip + ":" + servidor.abrir(8090));
            codigo.setText(c.substring(0, 3) + " " + c.substring(3));
            estado.setText("Presiona Atrás cuando termines.");
        } catch (Exception e) {
            direccion.setText("No pude abrir la página");
            codigo.setText("—");
            estado.setText("Detalle: " + e);
        }
    }

    @Override protected void onStop() {
        if (servidor != null) servidor.cerrar();
        servidor = null;
        super.onStop();
    }

    private byte[] leer(String nombre) throws IOException {
        try (InputStream in = getResources().openRawResource(getResources().getIdentifier(nombre, "raw", getPackageName()))) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
            return o.toByteArray();
        }
    }

    private static String ip() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback() || n.isPointToPoint() || n.getName().startsWith("p2p")) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses()))
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
            }
        } catch (Exception ignored) { }
        return null;
    }

    private TextView texto(LinearLayout col, String t, float tam, int color) {
        TextView v = new TextView(this);
        float u = getResources().getDisplayMetrics().widthPixels / 1366f;
        v.setText(t);
        v.setTextSize(0, tam * u);
        v.setTextColor(color);
        v.setTypeface(VistaHub.letra(this, tam > 40 ? Lapiz.GRUESA : Lapiz.MEDIA));
        v.setGravity(Gravity.CENTER);
        v.setPadding(Math.round(64 * u), 0, Math.round(64 * u), Math.round(20 * u));
        col.addView(v);
        return v;
    }
}
