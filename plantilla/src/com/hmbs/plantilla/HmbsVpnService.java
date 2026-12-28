package com.hmbs.plantilla;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;
import android.widget.Toast;

/**
 * VPN local simple con VpnService y DNS 1.1.1.1 / 8.8.8.8.
 * Sin servidor VPN ni inyector: solo se enruta el trafico de esta
 * misma app (addAllowedApplication), para no cortar el internet
 * del telefono. No da internet gratis ni oculta la IP.
 * El servicio se declara en el manifest con BIND_VPN_SERVICE.
 */
public class HmbsVpnService extends VpnService {

    public static final String ACCION_PRENDER = "com.hmbs.plantilla.VPN_PRENDER";
    public static final String ACCION_APAGAR = "com.hmbs.plantilla.VPN_APAGAR";
    public static volatile boolean activa = false;

    private ParcelFileDescriptor tunel;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String accion = intent != null ? intent.getAction() : null;
        if (ACCION_APAGAR.equals(accion)) {
            apagar();
            stopSelf();
            return START_NOT_STICKY;
        }
        prender();
        return START_STICKY;
    }

    private void prender() {
        if (tunel != null) return;
        try {
            Builder b = new Builder();
            b.setSession("HMBS VPN local")
                    .setMtu(1500)
                    .addAddress("10.0.0.2", 32)
                    .addRoute("0.0.0.0", 0)
                    .addDnsServer("1.1.1.1")
                    .addDnsServer("8.8.8.8")
                    .setBlocking(false);
            try {
                // Solo esta app pasa por el tunel local.
                b.addAllowedApplication(getPackageName());
            } catch (PackageManager.NameNotFoundException ignored) { }
            tunel = b.establish();
            activa = tunel != null;
            Toast.makeText(this, activa
                    ? "VPN local PRENDIDA (DNS 1.1.1.1 / 8.8.8.8)"
                    : "No se pudo prender la VPN", Toast.LENGTH_LONG).show();
            if (!activa) stopSelf();
        } catch (Exception ex) {
            activa = false;
            Toast.makeText(this, "Error VPN: " + ex.getMessage(),
                    Toast.LENGTH_LONG).show();
            stopSelf();
        }
    }

    private void apagar() {
        activa = false;
        if (tunel != null) {
            try { tunel.close(); } catch (Exception ignored) { }
            tunel = null;
        }
    }

    @Override
    public void onRevoke() {
        apagar();
        stopSelf();
        super.onRevoke();
    }

    @Override
    public void onDestroy() {
        apagar();
        super.onDestroy();
    }
}
