package com.miapp.python;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.app.NotificationCompat;
import com.chaquo.python.PyObject;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;
import org.json.JSONArray;
import org.json.JSONObject;

public class FloatingOverlayService extends Service {

    private WindowManager windowManager;
    private View floatingView;
    private View crosshairView;
    private WindowManager.LayoutParams params;
    private WindowManager.LayoutParams crosshairParams;

    private JSONArray scriptsArray = new JSONArray();
    private int currentIndex = 0;
    private volatile boolean isRunning = false;
    private boolean isMinimized = false;
    private Handler uiHandler = new Handler(Looper.getMainLooper());

    private TextView txtNombreScript, txtEstadoFlotante;
    private Button btnPlayStop, btnCapturarCoord;
    private LinearLayout contenidoPanel;

    @Override
    public void onCreate() {
        super.onCreate();
        iniciarNotificacionForeground();

        if (!Python.isStarted()) {
            Python.start(new AndroidPlatform(this));
        }

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        floatingView = LayoutInflater.from(this).inflate(R.layout.floating_panel, null);

        int layoutFlag = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);

        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 40;
        params.y = 220;

        windowManager.addView(floatingView, params);
        inicializarVistas();
        cargarScriptsDesdePython();
    }

    private void iniciarNotificacionForeground() {
        String channelId = "autobot_floating_channel";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    channelId, "Panel Flotante AutoBot", NotificationManager.IMPORTANCE_LOW);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
        Notification notification = new NotificationCompat.Builder(this, channelId)
                .setContentTitle("AutoBot Python Activo")
                .setContentText("Panel flotante de automatización en ejecución")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .build();
        startForeground(101, notification);
    }

    private void inicializarVistas() {
        txtNombreScript = floatingView.findViewById(R.id.txtNombreScript);
        txtEstadoFlotante = floatingView.findViewById(R.id.txtEstadoFlotante);
        btnPlayStop = floatingView.findViewById(R.id.btnPlayStop);
        btnCapturarCoord = floatingView.findViewById(R.id.btnCapturarCoord);
        contenidoPanel = floatingView.findViewById(R.id.contenidoPanel);

        View barraArrastre = floatingView.findViewById(R.id.barraArrastre);
        TextView btnMinimizar = floatingView.findViewById(R.id.btnMinimizar);
        TextView btnCerrarPanel = floatingView.findViewById(R.id.btnCerrarPanel);
        TextView btnAnterior = floatingView.findViewById(R.id.btnAnteriorScript);
        TextView btnSiguiente = floatingView.findViewById(R.id.btnSiguienteScript);

        // Arrastrar ventana por toda la pantalla
        barraArrastre.setOnTouchListener(new View.OnTouchListener() {
            private int initialX, initialY;
            private float initialTouchX, initialTouchY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = params.x;
                        initialY = params.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        params.x = initialX + (int) (event.getRawX() - initialTouchX);
                        params.y = initialY + (int) (event.getRawY() - initialTouchY);
                        windowManager.updateViewLayout(floatingView, params);
                        return true;
                }
                return false;
            }
        });

        btnMinimizar.setOnClickListener(v -> {
            isMinimized = !isMinimized;
            contenidoPanel.setVisibility(isMinimized ? View.GONE : View.VISIBLE);
            btnMinimizar.setText(isMinimized ? "+" : "—");
        });

        btnCerrarPanel.setOnClickListener(v -> {
            isRunning = false;
            stopSelf();
        });

        btnAnterior.setOnClickListener(v -> {
            if (scriptsArray.length() > 0) {
                currentIndex = (currentIndex - 1 + scriptsArray.length()) % scriptsArray.length();
                actualizarNombreScript();
            }
        });

        btnSiguiente.setOnClickListener(v -> {
            if (scriptsArray.length() > 0) {
                currentIndex = (currentIndex + 1) % scriptsArray.length();
                actualizarNombreScript();
            }
        });

        btnPlayStop.setOnClickListener(v -> {
            if (isRunning) {
                isRunning = false;
                actualizarEstado("Deteniendo...");
            } else {
                ejecutarScriptActual();
            }
        });

        btnCapturarCoord.setOnClickListener(v -> toggleMiraCoordenadas());
    }

    private void cargarScriptsDesdePython() {
        try {
            Python py = Python.getInstance();
            PyObject mod = py.getModule("main");
            String jsonStr = mod.callAttr("cargar_scripts").toString();
            scriptsArray = new JSONArray(jsonStr);
            currentIndex = 0;
            actualizarNombreScript();
        } catch (Exception e) {
            actualizarEstado("Error cargando JSON");
        }
    }

    private void actualizarNombreScript() {
        try {
            if (scriptsArray.length() == 0) {
                txtNombreScript.setText("Sin scripts");
                return;
            }
            JSONObject obj = scriptsArray.getJSONObject(currentIndex);
            txtNombreScript.setText((currentIndex + 1) + ". " + obj.optString("nombre", "Script"));
        } catch (Exception ignored) {}
    }

    private void actualizarEstado(String msg) {
        uiHandler.post(() -> txtEstadoFlotante.setText(msg));
    }

    private void ejecutarScriptActual() {
        if (AutoClickService.instance == null) {
            Toast.makeText(this, "Activa primero el Servicio de Accesibilidad", Toast.LENGTH_LONG).show();
            actualizarEstado("Falta Accesibilidad");
            return;
        }
        if (scriptsArray.length() == 0) return;

        isRunning = true;
        btnPlayStop.setText("■ DETENER");
        btnPlayStop.setBackgroundColor(0xFFDA3633);

        new Thread(() -> {
            try {
                JSONObject script = scriptsArray.getJSONObject(currentIndex);
                int repeticiones = Math.max(1, script.optInt("repeticiones", 1));
                JSONArray pasos = script.getJSONArray("pasos");

                for (int rep = 1; rep <= repeticiones && isRunning; rep++) {
                    for (int i = 0; i < pasos.length() && isRunning; i++) {
                        JSONObject paso = pasos.getJSONObject(i);
                        String accion = paso.optString("accion", "");
                        actualizarEstado("Ciclo " + rep + "/" + repeticiones + " • Paso " + (i + 1));

                        AutoClickService srv = AutoClickService.instance;
                        if (srv == null) break;

                        switch (accion) {
                            case "clic_xy":
                                srv.clickAt((float) paso.optDouble("x", 500), (float) paso.optDouble("y", 500));
                                break;
                            case "clic_texto":
                                srv.clickByText(paso.optString("texto", ""));
                                break;
                            case "deslizar":
                                srv.swipe(
                                        (float) paso.optDouble("x1", 500),
                                        (float) paso.optDouble("y1", 1500),
                                        (float) paso.optDouble("x2", 500),
                                        (float) paso.optDouble("y2", 500),
                                        paso.optLong("duracion", 350));
                                break;
                            case "esperar":
                                Thread.sleep(Math.max(100, paso.optLong("ms", 1000)));
                                break;
                            case "atras":
                            case "inicio":
                            case "recientes":
                            case "notificaciones":
                                srv.accionGlobal(accion);
                                break;
                            case "abrir_ajustes":
                                srv.abrirConfiguracion(paso.optString("destino", "general"));
                                break;
                        }
                        // Pausa mínima de seguridad entre acciones
                        if (!accion.equals("esperar")) {
                            Thread.sleep(300);
                        }
                    }
                }
            } catch (Exception e) {
                actualizarEstado("Error: " + e.getMessage());
            } finally {
                isRunning = false;
                uiHandler.post(() -> {
                    btnPlayStop.setText("▶ EJECUTAR SCRIPT");
                    btnPlayStop.setBackgroundColor(0xFF238636);
                    txtEstadoFlotante.setText("Finalizado");
                });
            }
        }).start();
    }

    // Mira roja arrastrable para obtener coordenadas exactas X,Y de cualquier botón
    private void toggleMiraCoordenadas() {
        if (crosshairView != null) {
            windowManager.removeView(crosshairView);
            crosshairView = null;
            btnCapturarCoord.setText("🎯 Medir Coordenada X,Y");
            return;
        }

        crosshairView = new View(this);
        crosshairView.setBackgroundResource(R.drawable.bg_target_crosshair);

        int layoutFlag = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        crosshairParams = new WindowManager.LayoutParams(
                110, 110,
                layoutFlag,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        crosshairParams.gravity = Gravity.TOP | Gravity.START;
        crosshairParams.x = 450;
        crosshairParams.y = 900;

        crosshairView.setOnTouchListener(new View.OnTouchListener() {
            private int initialX, initialY;
            private float initialTouchX, initialTouchY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = crosshairParams.x;
                        initialY = crosshairParams.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        crosshairParams.x = initialX + (int) (event.getRawX() - initialTouchX);
                        crosshairParams.y = initialY + (int) (event.getRawY() - initialTouchY);
                        windowManager.updateViewLayout(crosshairView, crosshairParams);
                        int centerX = crosshairParams.x + 55;
                        int centerY = crosshairParams.y + 55;
                        actualizarEstado("X: " + centerX + " | Y: " + centerY);
                        return true;
                    case MotionEvent.ACTION_UP:
                        int cx = crosshairParams.x + 55;
                        int cy = crosshairParams.y + 55;
                        String coordJson = "{\"accion\": \"clic_xy\", \"x\": " + cx + ", \"y\": " + cy + "}";
                        ClipboardManager cb = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cb != null) {
                            cb.setPrimaryClip(ClipData.newPlainText("Coordenada", coordJson));
                        }
                        Toast.makeText(FloatingOverlayService.this,
                                "Copiado: X=" + cx + ", Y=" + cy, Toast.LENGTH_SHORT).show();
                        return true;
                }
                return false;
            }
        });

        windowManager.addView(crosshairView, crosshairParams);
        btnCapturarCoord.setText("✖ Ocultar Mira Roja");
        actualizarEstado("Arrastra el círculo rojo");
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        isRunning = false;
        if (floatingView != null) windowManager.removeView(floatingView);
        if (crosshairView != null) windowManager.removeView(crosshairView);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
