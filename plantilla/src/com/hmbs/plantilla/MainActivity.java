package com.hmbs.plantilla;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.net.Uri;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/**
 * Interpreta la descripcion (R.string.descripcion) y arma la pantalla
 * segun palabras clave, sin librerias externas:
 *  boton rojo/verde/azul en medio, calculadora simple, linterna (flash),
 *  texto grande, contador con + y -, reloj, burbuja flotante, alarma,
 *  notas guardadas, convertidor, dado/moneda, cronometro y VPN local.
 * Al abrir pide los permisos que pida la descripcion: camara, microfono,
 * ubicacion, notificaciones, mostrarse sobre otras apps
 * (SYSTEM_ALERT_WINDOW), linterna, vibrar e internet (estos dos ultimos
 * no se piden en tiempo de ejecucion). build.sh declara en el manifest
 * solo los permisos correspondientes.
 */
public class MainActivity extends Activity {

    private static final int REQ_PERMISOS = 1001;
    private static final int REQ_OVERLAY = 1002;
    private static final int REQ_VPN = 1003;

    private String descripcion = "";
    private String d = ""; // descripcion normalizada (minusculas, sin acentos)
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    // Estado de cada funcion
    private TextView estadoBurbuja, estadoVpn;
    private Button botonVpn;
    private TextView calcPantalla;
    private String calcActual = "0", calcOperador = "";
    private double calcAcumulador = 0;
    private boolean calcNuevo = true;
    private int contador = 0;
    private boolean linternaOn = false;
    private String camaraFlash;
    private TextView relojTv, cronoTv;
    private long cronoInicio, cronoAcumulado;
    private boolean cronoCorriendo;
    private EditText notasEt;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        descripcion = getString(R.string.descripcion);
        d = normalizar(descripcion);

        boolean vpn = tiene("vpn");
        boolean burbuja = tiene("burbuja", "flotante", "sobre otras", "encima de otras");
        boolean boton = tiene("boton");
        boolean calculadora = tiene("calculadora", "calcular");
        boolean linterna = tiene("linterna", "flash");
        boolean contadorB = tiene("contador");
        boolean reloj = tiene("reloj");
        boolean alarma = tiene("alarma", "despertador", "recordatorio");
        boolean notas = tiene("nota", "notas", "apuntes");
        boolean convertidor = tiene("convertidor", "convertir", "conversor", "unidades");
        boolean dado = tiene("dado", "moneda", "cara o cruz", "azar");
        boolean cronometro = tiene("cronometro");
        boolean textoGrande = tiene("texto grande", "letra grande", "letras grandes");
        boolean algo = vpn || burbuja || boton || calculadora || linterna
                || contadorB || reloj || alarma || notas || convertidor
                || dado || cronometro || textoGrande;

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setGravity(Gravity.CENTER_HORIZONTAL);
        raiz.setPadding(dp(20), dp(24), dp(20), dp(24));
        raiz.setBackgroundColor(Color.WHITE);
        scroll.addView(raiz, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // Titulo solo cuando hay varias cosas o ninguna reconocida;
        // con un solo boton la pantalla queda limpia y centrada.
        if (!boton || !soloUna(vpn, burbuja, boton, calculadora, linterna,
                contadorB, reloj, alarma, notas, convertidor, dado,
                cronometro, textoGrande)) {
            TextView titulo = texto(getString(R.string.app_name), 26);
            titulo.setTextColor(Color.rgb(0, 105, 92));
            raiz.addView(titulo);
            TextView sub = texto(descripcion, 15);
            sub.setTextColor(Color.DKGRAY);
            raiz.addView(sub);
        }

        if (vpn) seccionVpn(raiz);
        if (burbuja) seccionBurbuja(raiz);
        if (boton) seccionBoton(raiz);
        if (calculadora) seccionCalculadora(raiz);
        if (linterna) seccionLinterna(raiz);
        if (contadorB) seccionContador(raiz);
        if (reloj) seccionReloj(raiz);
        if (alarma) seccionAlarma(raiz);
        if (notas) seccionNotas(raiz);
        if (convertidor) seccionConvertidor(raiz);
        if (dado) seccionDado(raiz);
        if (cronometro) seccionCronometro(raiz);
        if (textoGrande || !algo) {
            TextView grande = texto(descripcion, 42);
            grande.setPadding(0, dp(28), 0, dp(28));
            raiz.addView(grande);
        }
        setContentView(scroll);

        pedirPermisosAlAbrir(burbuja);
    }

    // ---------- utilidades ----------

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private static String normalizar(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s.toLowerCase(Locale.ROOT),
                Normalizer.Form.NFD);
        return n.replaceAll("\\p{M}", "");
    }

    private boolean tiene(String... claves) {
        for (String c : claves) if (d.contains(c)) return true;
        return false;
    }

    private static boolean soloUna(boolean... valores) {
        int n = 0;
        for (boolean v : valores) if (v) n++;
        return n <= 1;
    }

    private TextView texto(String t, int sp) {
        TextView tv = new TextView(this);
        tv.setText(t);
        tv.setTextSize(sp);
        tv.setGravity(Gravity.CENTER);
        tv.setTextColor(Color.BLACK);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(6), 0, dp(6));
        tv.setLayoutParams(lp);
        return tv;
    }

    private void tituloSeccion(LinearLayout raiz, String t) {
        TextView tv = texto(t, 22);
        tv.setTextColor(Color.rgb(0, 105, 92));
        tv.setPadding(0, dp(20), 0, 0);
        raiz.addView(tv);
    }

    private Button boton(LinearLayout raiz, String t, int color) {
        Button b = new Button(this);
        b.setText(t);
        b.setTextSize(19);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        GradientDrawable fondo = new GradientDrawable();
        fondo.setColor(color);
        fondo.setCornerRadius(dp(14));
        b.setBackground(fondo);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(60));
        lp.setMargins(0, dp(7), 0, dp(7));
        b.setLayoutParams(lp);
        raiz.addView(b);
        return b;
    }

    private void vibrar(long ms) {
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                v.vibrate(VibrationEffect.createOneShot(ms,
                        VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                v.vibrate(ms);
            }
        } catch (Exception ignored) { }
    }

    private void aviso(String t) {
        Toast.makeText(this, t, Toast.LENGTH_LONG).show();
    }

    // ---------- permisos segun descripcion, al abrir ----------

    private void pedirPermisosAlAbrir(boolean burbuja) {
        ArrayList<String> pedir = new ArrayList<String>();
        if (tiene("camara", "foto", "selfie", "linterna", "flash"))
            pedir.add(Manifest.permission.CAMERA);
        if (tiene("microfono", "grabar audio", "grabadora", "voz"))
            pedir.add(Manifest.permission.RECORD_AUDIO);
        if (tiene("ubicacion", "gps", "mapa", "localizacion")) {
            pedir.add(Manifest.permission.ACCESS_FINE_LOCATION);
            pedir.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        if (tiene("notificacion", "alarma", "despertador", "recordatorio")
                && Build.VERSION.SDK_INT >= 33)
            pedir.add(Manifest.permission.POST_NOTIFICATIONS);
        // vibrar e internet son permisos normales: se declaran en el
        // manifest (build.sh) y no se piden en tiempo de ejecucion.
        ArrayList<String> faltan = new ArrayList<String>();
        for (String p : pedir) {
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED)
                faltan.add(p);
        }
        if (!faltan.isEmpty()) {
            requestPermissions(faltan.toArray(new String[0]), REQ_PERMISOS);
        }
        // Mostrar sobre otras apps es un permiso especial: se manda a
        // Ajustes una sola vez al abrir; despues queda el boton.
        if (burbuja && !Settings.canDrawOverlays(this)) {
            SharedPreferences sp = getSharedPreferences("hmbs", MODE_PRIVATE);
            if (!sp.getBoolean("overlayPedido", false)) {
                sp.edit().putBoolean("overlayPedido", true).apply();
                abrirAjustesOverlay();
            }
        }
    }

    private void abrirAjustesOverlay() {
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(i, REQ_OVERLAY);
        } catch (Exception ex) {
            aviso("Abre Ajustes y permite mostrar sobre otras apps");
        }
    }

    // ---------- boton grande en medio ----------

    private void seccionBoton(LinearLayout raiz) {
        int color = Color.rgb(0, 121, 107);
        String nombre = "";
        if (tiene("rojo")) { color = Color.rgb(211, 47, 47); nombre = "rojo"; }
        else if (tiene("verde")) { color = Color.rgb(46, 125, 50); nombre = "verde"; }
        else if (tiene("azul")) { color = Color.rgb(21, 101, 192); nombre = "azul"; }
        else if (tiene("amarillo")) { color = Color.rgb(249, 168, 37); nombre = "amarillo"; }
        else if (tiene("morado", "violeta")) { color = Color.rgb(106, 27, 154); nombre = "morado"; }
        else if (tiene("rosa")) { color = Color.rgb(216, 27, 96); nombre = "rosa"; }
        else if (tiene("naranja")) { color = Color.rgb(230, 81, 0); nombre = "naranja"; }
        else if (tiene("negro")) { color = Color.BLACK; nombre = "negro"; }

        final TextView estado = texto("", 24);
        Button b = new Button(this);
        b.setText(nombre.isEmpty() ? "Púlsame" : "Botón " + nombre);
        b.setTextSize(30);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        GradientDrawable fondo = new GradientDrawable();
        fondo.setShape(GradientDrawable.OVAL);
        fondo.setColor(color);
        fondo.setStroke(dp(3), Color.WHITE);
        b.setBackground(fondo);
        b.setElevation(dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(260), dp(260));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.setMargins(0, dp(40), 0, dp(24));
        b.setLayoutParams(lp);
        final Button botonFinal = b;
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                botonFinal.setText("¡Pulsado!");
                estado.setText("¡Pulsado!");
                vibrar(60);
                aviso("¡Pulsado!");
            }
        });
        raiz.addView(b);
        raiz.addView(estado);
    }

    // ---------- calculadora simple ----------

    private void seccionCalculadora(LinearLayout raiz) {
        tituloSeccion(raiz, "Calculadora");
        calcPantalla = texto("0", 48);
        calcPantalla.setGravity(Gravity.END);
        raiz.addView(calcPantalla);
        String[][] filas = {
                {"7", "8", "9", "/"},
                {"4", "5", "6", "*"},
                {"1", "2", "3", "-"},
                {"C", "0", "=", "+"}};
        for (String[] fila : filas) {
            LinearLayout f = new LinearLayout(this);
            f.setOrientation(LinearLayout.HORIZONTAL);
            for (final String tecla : fila) {
                Button b = new Button(this);
                b.setText(tecla);
                b.setTextSize(24);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, dp(64), 1f);
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                b.setLayoutParams(lp);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { teclaCalc(tecla); }
                });
                f.addView(b);
            }
            raiz.addView(f);
        }
    }

    private void teclaCalc(String t) {
        if (t.equals("C")) {
            calcActual = "0"; calcAcumulador = 0;
            calcOperador = ""; calcNuevo = true;
        } else if (t.equals("=") || t.equals("+") || t.equals("-")
                || t.equals("*") || t.equals("/")) {
            double valor = parse(calcActual);
            if (calcOperador.equals("+")) calcAcumulador += valor;
            else if (calcOperador.equals("-")) calcAcumulador -= valor;
            else if (calcOperador.equals("*")) calcAcumulador *= valor;
            else if (calcOperador.equals("/"))
                calcAcumulador = valor == 0 ? 0 : calcAcumulador / valor;
            else calcAcumulador = valor;
            calcOperador = t.equals("=") ? "" : t;
            calcActual = fmt(calcAcumulador);
            calcNuevo = true;
        } else {
            calcActual = (calcNuevo || calcActual.equals("0")) ? t : calcActual + t;
            calcNuevo = false;
        }
        calcPantalla.setText(calcActual);
    }

    // ---------- linterna (flash) ----------

    private void seccionLinterna(final LinearLayout raiz) {
        tituloSeccion(raiz, "Linterna");
        final Button b = boton(raiz, "Prender linterna", Color.rgb(249, 168, 37));
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                linternaOn = !linternaOn;
                if (ponerFlash(linternaOn)) {
                    b.setText(linternaOn ? "Apagar linterna" : "Prender linterna");
                    raiz.setBackgroundColor(linternaOn
                            ? Color.rgb(255, 248, 225) : Color.WHITE);
                } else {
                    linternaOn = false;
                    aviso("Este teléfono no tiene flash o falta el permiso de cámara");
                }
            }
        });
    }

    private boolean ponerFlash(boolean on) {
        try {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return false;
            if (camaraFlash == null) {
                for (String id : cm.getCameraIdList()) {
                    Boolean flash = cm.getCameraCharacteristics(id).get(
                            CameraCharacteristics.FLASH_INFO_AVAILABLE);
                    if (flash != null && flash) { camaraFlash = id; break; }
                }
            }
            if (camaraFlash == null) return false;
            cm.setTorchMode(camaraFlash, on);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    // ---------- contador con + y - ----------

    private void seccionContador(LinearLayout raiz) {
        tituloSeccion(raiz, "Contador");
        final TextView numero = texto("0", 72);
        raiz.addView(numero);
        LinearLayout fila = new LinearLayout(this);
        fila.setOrientation(LinearLayout.HORIZONTAL);
        fila.setGravity(Gravity.CENTER);
        String[] etiquetas = {"-", "+"};
        for (final String e : etiquetas) {
            Button b = new Button(this);
            b.setText(e);
            b.setTextSize(36);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(120), dp(90));
            lp.setMargins(dp(10), dp(6), dp(10), dp(6));
            b.setLayoutParams(lp);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    contador += e.equals("+") ? 1 : -1;
                    numero.setText(String.valueOf(contador));
                }
            });
            fila.addView(b);
        }
        raiz.addView(fila);
        Button reiniciar = boton(raiz, "Reiniciar", Color.GRAY);
        reiniciar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                contador = 0;
                numero.setText("0");
            }
        });
    }

    // ---------- reloj ----------

    private void seccionReloj(LinearLayout raiz) {
        tituloSeccion(raiz, "Reloj");
        relojTv = texto("", 60);
        raiz.addView(relojTv);
        final TextView fecha = texto("", 20);
        raiz.addView(fecha);
        final SimpleDateFormat hora = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
        final SimpleDateFormat dia = new SimpleDateFormat("EEEE d MMMM yyyy",
                new Locale("es", "MX"));
        handler.post(new Runnable() {
            @Override public void run() {
                Date ahora = new Date();
                relojTv.setText(hora.format(ahora));
                fecha.setText(dia.format(ahora));
                handler.postDelayed(this, 500);
            }
        });
    }

    // ---------- burbuja flotante ----------

    private void seccionBurbuja(LinearLayout raiz) {
        tituloSeccion(raiz, "Burbuja flotante");
        raiz.addView(texto("La burbuja se muestra sobre otras apps. "
                + "Arrástrala para moverla, tócala para abrir la app "
                + "y mantenla presionada para quitarla.", 16));
        estadoBurbuja = texto("", 17);
        raiz.addView(estadoBurbuja);
        Button iniciar = boton(raiz, "Mostrar burbuja", Color.rgb(0, 121, 107));
        iniciar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!Settings.canDrawOverlays(MainActivity.this)) {
                    aviso("Primero permite mostrar sobre otras apps");
                    abrirAjustesOverlay();
                } else {
                    startService(new Intent(MainActivity.this, BubbleService.class));
                    aviso("Burbuja mostrada");
                    actualizarEstados();
                }
            }
        });
        Button quitar = boton(raiz, "Quitar burbuja", Color.GRAY);
        quitar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                stopService(new Intent(MainActivity.this, BubbleService.class));
                actualizarEstados();
            }
        });
    }

    // ---------- VPN local ----------

    private void seccionVpn(LinearLayout raiz) {
        tituloSeccion(raiz, "VPN");
        raiz.addView(texto("VPN local simple con DNS 1.1.1.1 y 8.8.8.8. "
                + "Sin servidor: no da internet gratis ni oculta tu IP; "
                + "solo enruta el tráfico de esta app.", 16));
        estadoVpn = texto("", 19);
        raiz.addView(estadoVpn);
        botonVpn = boton(raiz, "PRENDER", Color.rgb(46, 125, 50));
        botonVpn.setTextSize(26);
        botonVpn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (HmbsVpnService.activa) {
                    Intent i = new Intent(MainActivity.this, HmbsVpnService.class);
                    i.setAction(HmbsVpnService.ACCION_APAGAR);
                    startService(i);
                    handler.postDelayed(new Runnable() {
                        @Override public void run() { actualizarEstados(); }
                    }, 400);
                } else {
                    Intent permiso = VpnService.prepare(MainActivity.this);
                    if (permiso != null) {
                        startActivityForResult(permiso, REQ_VPN);
                    } else {
                        prenderVpn();
                    }
                }
            }
        });
    }

    private void prenderVpn() {
        Intent i = new Intent(this, HmbsVpnService.class);
        i.setAction(HmbsVpnService.ACCION_PRENDER);
        startService(i);
        handler.postDelayed(new Runnable() {
            @Override public void run() { actualizarEstados(); }
        }, 500);
    }

    @Override
    protected void onActivityResult(int req, int resultado, Intent datos) {
        super.onActivityResult(req, resultado, datos);
        if (req == REQ_VPN && resultado == RESULT_OK) prenderVpn();
        actualizarEstados();
    }

    private void actualizarEstados() {
        if (estadoBurbuja != null) {
            estadoBurbuja.setText(!Settings.canDrawOverlays(this)
                    ? "Permiso de mostrar sobre otras apps: NO concedido"
                    : BubbleService.activa ? "Burbuja: visible" : "Burbuja: oculta");
        }
        if (estadoVpn != null) {
            estadoVpn.setText(HmbsVpnService.activa
                    ? "VPN: PRENDIDA (DNS 1.1.1.1 / 8.8.8.8)" : "VPN: APAGADA");
        }
        if (botonVpn != null) botonVpn.setText(HmbsVpnService.activa ? "APAGAR" : "PRENDER");
    }

    // ---------- alarma ----------

    private void seccionAlarma(LinearLayout raiz) {
        tituloSeccion(raiz, "Alarma");
        final TimePicker picker = new TimePicker(this);
        picker.setIs24HourView(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        picker.setLayoutParams(lp);
        raiz.addView(picker);
        final TextView estado = texto("", 17);
        raiz.addView(estado);
        Button programar = boton(raiz, "Programar alarma", Color.rgb(230, 81, 0));
        programar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Calendar c = Calendar.getInstance();
                c.set(Calendar.HOUR_OF_DAY, picker.getHour());
                c.set(Calendar.MINUTE, picker.getMinute());
                c.set(Calendar.SECOND, 0);
                if (c.getTimeInMillis() <= System.currentTimeMillis())
                    c.add(Calendar.DAY_OF_YEAR, 1);
                AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
                if (am == null) return;
                PendingIntent pi = alarmaPendingIntent();
                boolean exacta = Build.VERSION.SDK_INT < 31
                        || am.canScheduleExactAlarms();
                if (exacta) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                            c.getTimeInMillis(), pi);
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                            c.getTimeInMillis(), pi);
                }
                String hora = new SimpleDateFormat("HH:mm", Locale.getDefault())
                        .format(c.getTime());
                estado.setText("Alarma programada para las " + hora);
                aviso("Alarma programada para las " + hora);
            }
        });
        Button cancelar = boton(raiz, "Cancelar alarma", Color.GRAY);
        cancelar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
                if (am != null) am.cancel(alarmaPendingIntent());
                estado.setText("Alarma cancelada");
            }
        });
    }

    private PendingIntent alarmaPendingIntent() {
        Intent i = new Intent(this, AlarmReceiver.class);
        return PendingIntent.getBroadcast(this, 42, i,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
    }

    // ---------- notas guardadas ----------

    private void seccionNotas(LinearLayout raiz) {
        tituloSeccion(raiz, "Notas");
        notasEt = new EditText(this);
        notasEt.setHint("Escribe tu nota…");
        notasEt.setTextSize(18);
        notasEt.setGravity(Gravity.TOP);
        notasEt.setMinLines(6);
        notasEt.setText(getSharedPreferences("hmbs", MODE_PRIVATE)
                .getString("nota", ""));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(8), 0, dp(8));
        notasEt.setLayoutParams(lp);
        raiz.addView(notasEt);
        final TextView estado = texto("", 15);
        raiz.addView(estado);
        Button guardar = boton(raiz, "Guardar nota", Color.rgb(21, 101, 192));
        guardar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                guardarNota();
                estado.setText("Nota guardada");
                aviso("Nota guardada");
            }
        });
    }

    private void guardarNota() {
        if (notasEt == null) return;
        getSharedPreferences("hmbs", MODE_PRIVATE).edit()
                .putString("nota", notasEt.getText().toString()).apply();
    }

    // ---------- convertidor ----------

    private void seccionConvertidor(LinearLayout raiz) {
        tituloSeccion(raiz, "Convertidor");
        final EditText entrada = new EditText(this);
        entrada.setHint("Cantidad");
        entrada.setTextSize(22);
        entrada.setGravity(Gravity.CENTER);
        entrada.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        raiz.addView(entrada);
        final TextView resultado = texto("", 21);
        raiz.addView(resultado);
        String[] nombres = {"km ↔ millas", "kg ↔ libras",
                "°C ↔ °F", "metros ↔ pies"};
        for (int i = 0; i < nombres.length; i++) {
            final int cual = i;
            Button b = boton(raiz, nombres[i], Color.rgb(0, 105, 92));
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    double x = parse(entrada.getText().toString());
                    String r;
                    if (cual == 0) r = fmt(x) + " km = " + fmt(x * 0.621371) + " millas\n"
                            + fmt(x) + " millas = " + fmt(x * 1.60934) + " km";
                    else if (cual == 1) r = fmt(x) + " kg = " + fmt(x * 2.20462) + " libras\n"
                            + fmt(x) + " libras = " + fmt(x * 0.453592) + " kg";
                    else if (cual == 2) r = fmt(x) + " °C = " + fmt(x * 9 / 5 + 32) + " °F\n"
                            + fmt(x) + " °F = " + fmt((x - 32) * 5 / 9) + " °C";
                    else r = fmt(x) + " m = " + fmt(x * 3.28084) + " pies\n"
                            + fmt(x) + " pies = " + fmt(x * 0.3048) + " m";
                    resultado.setText(r);
                }
            });
        }
    }

    // ---------- dado / moneda ----------

    private void seccionDado(LinearLayout raiz) {
        tituloSeccion(raiz, "Dado y moneda");
        final TextView resultado = texto("🎲", 64);
        raiz.addView(resultado);
        Button dado = boton(raiz, "Tirar dado", Color.rgb(106, 27, 154));
        dado.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String[] caras = {"⚀", "⚁", "⚂", "⚃", "⚄", "⚅"};
                int n = random.nextInt(6);
                resultado.setText(caras[n] + "  " + (n + 1));
                vibrar(50);
            }
        });
        Button moneda = boton(raiz, "Lanzar moneda", Color.rgb(249, 168, 37));
        moneda.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                resultado.setText(random.nextBoolean() ? "Cara" : "Cruz");
                vibrar(50);
            }
        });
    }

    // ---------- cronometro ----------

    private void seccionCronometro(LinearLayout raiz) {
        tituloSeccion(raiz, "Cronómetro");
        cronoTv = texto("00:00.0", 56);
        raiz.addView(cronoTv);
        final Button iniciar = boton(raiz, "Iniciar", Color.rgb(46, 125, 50));
        iniciar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (cronoCorriendo) {
                    cronoAcumulado += System.currentTimeMillis() - cronoInicio;
                    cronoCorriendo = false;
                    iniciar.setText("Continuar");
                } else {
                    cronoInicio = System.currentTimeMillis();
                    cronoCorriendo = true;
                    iniciar.setText("Pausar");
                    tickCrono();
                }
            }
        });
        Button reiniciar = boton(raiz, "Reiniciar", Color.GRAY);
        reiniciar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                cronoCorriendo = false;
                cronoAcumulado = 0;
                cronoTv.setText("00:00.0");
                iniciar.setText("Iniciar");
            }
        });
    }

    private void tickCrono() {
        if (!cronoCorriendo || cronoTv == null) return;
        long ms = cronoAcumulado + System.currentTimeMillis() - cronoInicio;
        long decimas = ms / 100;
        cronoTv.setText(String.format(Locale.ROOT, "%02d:%02d.%d",
                decimas / 600, (decimas / 10) % 60, decimas % 10));
        handler.postDelayed(new Runnable() {
            @Override public void run() { tickCrono(); }
        }, 100);
    }

    // ---------- numeros ----------

    private static double parse(String s) {
        try {
            return Double.parseDouble(s.trim().replace(',', '.'));
        } catch (Exception ex) {
            return 0;
        }
    }

    private static String fmt(double v) {
        if (v == Math.floor(v) && Math.abs(v) < 1e15)
            return String.valueOf((long) v);
        String s = String.format(Locale.ROOT, "%.4f", v);
        while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s;
    }

    // ---------- ciclo de vida ----------

    @Override
    protected void onResume() {
        super.onResume();
        actualizarEstados();
    }

    @Override
    protected void onPause() {
        guardarNota();
        if (linternaOn) {
            ponerFlash(false);
            linternaOn = false;
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
