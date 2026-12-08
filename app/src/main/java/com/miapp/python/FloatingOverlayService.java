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
    private View floatingView, crosshairView;
    private WindowManager.LayoutParams params, crosshairParams;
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
        String channelId = "autobot_floating_channel";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(channelId, "Panel Flotante AutoBot", NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
        Notification notif = new NotificationCompat.Builder(this, channelId)
                .setContentTitle("AutoBot Python Activo")
                .setContentText("Panel flotante en ejecucion")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .build();
        startForeground(101, notif);

        if (!Python.isStarted()) Python.start(new AndroidPlatform(this));

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        floatingView = LayoutInflater.from(this).inflate(R.layout.floating_panel, null);
        int flag = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                flag, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 40;
        params.y = 220;
        windowManager.addView(floatingView, params);

        txtNombreScript = floatingView.findViewById(R.id.txtNombreScript);
        txtEstadoFlotante = floatingView.findViewById(R.id.txtEstadoFlotante);
        btnPlayStop = floatingView.findViewById(R.id.btnPlayStop);
        btnCapturarCoord = floatingView.findViewById(R.id.btnCapturarCoord);
        contenidoPanel = floatingView.findViewById(R.id.contenidoPanel);

        floatingView.findViewById(R.id.barraArrastre).setOnTouchListener(new View.OnTouchListener() {
            private int ix, iy;
            private float tx, ty;
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) { ix = params.x; iy = params.y; tx = e.getRawX(); ty = e.getRawY(); return true; }
                if (e.getAction() == MotionEvent.ACTION_MOVE) { params.x = ix + (int)(e.getRawX() - tx); params.y = iy + (int)(e.getRawY() - ty); windowManager.updateViewLayout(floatingView, params); return true; }
                return false;
            }
        });

        TextView btnMin = floatingView.findViewById(R.id.btnMinimizar);
        btnMin.setOnClickListener(v -> {
            isMinimized = !isMinimized;
            contenidoPanel.setVisibility(isMinimized ? View.GONE : View.VISIBLE);
            btnMin.setText(isMinimized ? "+" : "-");
        });

        floatingView.findViewById(R.id.btnCerrarPanel).setOnClickListener(v -> { isRunning = false; stopSelf(); });
        floatingView.findViewById(R.id.btnAnteriorScript).setOnClickListener(v -> {
            if (scriptsArray.length() > 0) { currentIndex = (currentIndex - 1 + scriptsArray.length()) % scriptsArray.length(); actualizarNombre(); }
        });
        floatingView.findViewById(R.id.btnSiguienteScript).setOnClickListener(v -> {
            if (scriptsArray.length() > 0) { currentIndex = (currentIndex + 1) % scriptsArray.length(); actualizarNombre(); }
        });
        btnPlayStop.setOnClickListener(v -> { if (isRunning) { isRunning = false; txtEstadoFlotante.setText("Deteniendo..."); } else ejecutarScript(); });
        btnCapturarCoord.setOnClickListener(v -> toggleMira());

        try {
            PyObject mod = Python.getInstance().getModule("main");
            scriptsArray = new JSONArray(mod.callAttr("cargar_scripts").toString());
            actualizarNombre();
        } catch (Exception e) { txtEstadoFlotante.setText("Error JSON"); }
    }

    private void actualizarNombre() {
        try {
            if (scriptsArray.length() == 0) { txtNombreScript.setText("Sin scripts"); return; }
            txtNombreScript.setText((currentIndex + 1) + ". " + scriptsArray.getJSONObject(currentIndex).optString("nombre", "Script"));
        } catch (Exception ignored) {}
    }

    private void ejecutarScript() {
        if (AutoClickService.instance == null) {
            Toast.makeText(this, "Activa primero Accesibilidad", Toast.LENGTH_LONG).show();
            return;
        }
        if (scriptsArray.length() == 0) return;
        isRunning = true;
        btnPlayStop.setText("DETENER");
        btnPlayStop.setBackgroundColor(0xFFDA3633);

        new Thread(() -> {
            try {
                JSONObject script = scriptsArray.getJSONObject(currentIndex);
                int reps = Math.max(1, script.optInt("repeticiones", 1));
                JSONArray pasos = script.getJSONArray("pasos");
                for (int r = 1; r <= reps && isRunning; r++) {
                    for (int i = 0; i < pasos.length() && isRunning; i++) {
                        JSONObject p = pasos.getJSONObject(i);
                        String acc = p.optString("accion", "");
                        final String st = "Ciclo " + r + "/" + reps + " - Paso " + (i + 1);
                        uiHandler.post(() -> txtEstadoFlotante.setText(st));
                        AutoClickService srv = AutoClickService.instance;
                        if (srv == null) break;
                        switch (acc) {
                            case "clic_xy": srv.clickAt((float)p.optDouble("x", 500), (float)p.optDouble("y", 500)); break;
                            case "clic_texto": srv.clickByText(p.optString("texto", "")); break;
                            case "deslizar": srv.swipe((float)p.optDouble("x1", 500), (float)p.optDouble("y1", 1500), (float)p.optDouble("x2", 500), (float)p.optDouble("y2", 500), p.optLong("duracion", 350)); break;
                            case "esperar": Thread.sleep(Math.max(100, p.optLong("ms", 1000))); break;
                            case "atras": case "inicio": case "recientes": case "notificaciones": srv.accionGlobal(acc); break;
                            case "abrir_ajustes": srv.abrirConfiguracion(p.optString("destino", "general")); break;
                        }
                        if (!acc.equals("esperar")) Thread.sleep(300);
                    }
                }
            } catch (Exception e) {
                uiHandler.post(() -> txtEstadoFlotante.setText("Error: " + e.getMessage()));
            } finally {
                isRunning = false;
                uiHandler.post(() -> {
                    btnPlayStop.setText("EJECUTAR SCRIPT");
                    btnPlayStop.setBackgroundColor(0xFF238636);
                    txtEstadoFlotante.setText("Finalizado");
                });
            }
        }).start();
    }

    private void toggleMira() {
        if (crosshairView != null) {
            windowManager.removeView(crosshairView);
            crosshairView = null;
            btnCapturarCoord.setText("Medir Coordenada X,Y");
            return;
        }
        crosshairView = new View(this);
        crosshairView.setBackgroundResource(R.drawable.bg_target_crosshair);
        int flag = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
        crosshairParams = new WindowManager.LayoutParams(110, 110, flag, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        crosshairParams.gravity = Gravity.TOP | Gravity.START;
        crosshairParams.x = 450;
        crosshairParams.y = 900;
        crosshairView.setOnTouchListener(new View.OnTouchListener() {
            private int ix, iy;
            private float tx, ty;
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) { ix = crosshairParams.x; iy = crosshairParams.y; tx = e.getRawX(); ty = e.getRawY(); return true; }
                if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    crosshairParams.x = ix + (int)(e.getRawX() - tx);
                    crosshairParams.y = iy + (int)(e.getRawY() - ty);
                    windowManager.updateViewLayout(crosshairView, crosshairParams);
                    txtEstadoFlotante.setText("X:" + (crosshairParams.x + 55) + " Y:" + (crosshairParams.y + 55));
                    return true;
                }
                if (e.getAction() == MotionEvent.ACTION_UP) {
                    int cx = crosshairParams.x + 55, cy = crosshairParams.y + 55;
                    String json = "{\"accion\": \"clic_xy\", \"x\": " + cx + ", \"y\": " + cy + "}";
                    ClipboardManager cb = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cb != null) cb.setPrimaryClip(ClipData.newPlainText("Coord", json));
                    Toast.makeText(FloatingOverlayService.this, "Copiado X=" + cx + " Y=" + cy, Toast.LENGTH_SHORT).show();
                    return true;
                }
                return false;
            }
        });
        windowManager.addView(crosshairView, crosshairParams);
        btnCapturarCoord.setText("Ocultar Mira Roja");
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        isRunning = false;
        if (floatingView != null) windowManager.removeView(floatingView);
        if (crosshairView != null) windowManager.removeView(crosshairView);
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
