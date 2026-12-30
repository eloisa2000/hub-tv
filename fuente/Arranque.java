package app.hub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * La TV termino de encender. Si partio en otro launcher, abre el hub encima. Recibe el aviso al final de la fila
 * (prioridad baja en el manifiesto) para quedar despues de los launchers que tambien se abren solos.
 */
public final class Arranque extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) || !Inicio.alEncender(c) || HubActivity.noInterrumpir()) return;
        c.startActivity(Inicio.casa().setClass(c, HubActivity.class));
    }
}
