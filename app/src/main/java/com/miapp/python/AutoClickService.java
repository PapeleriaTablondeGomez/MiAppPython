package com.miapp.python;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Build;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.List;

public class AutoClickService extends AccessibilityService {

    public static AutoClickService instance;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Disponible para escuchar cambios de ventana en tiempo real
    }

    @Override
    public void onInterrupt() {
        instance = null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        instance = null;
    }

    // Ejecuta un clic real en coordenadas exactas (X, Y)
    public boolean clickAt(float x, float y) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false;
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription.Builder builder = new GestureDescription.Builder();
        builder.addStroke(new GestureDescription.StrokeDescription(path, 0, 60));
        return dispatchGesture(builder.build(), null, null);
    }

    // Ejecuta un deslizamiento (swipe) desde (x1,y1) hasta (x2,y2)
    public boolean swipe(float x1, float y1, float x2, float y2, long durationMs) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false;
        Path path = new Path();
        path.moveTo(x1, y1);
        path.lineTo(x2, y2);
        GestureDescription.Builder builder = new GestureDescription.Builder();
        builder.addStroke(new GestureDescription.StrokeDescription(path, 0, Math.max(50, durationMs)));
        return dispatchGesture(builder.build(), null, null);
    }

    // Busca un botón o elemento en pantalla por su texto y hace clic
    public boolean clickByText(String textoBuscado) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || textoBuscado == null || textoBuscado.isEmpty()) return false;

        List<AccessibilityNodeInfo> nodos = root.findAccessibilityNodeInfosByText(textoBuscado);
        if (nodos != null && !nodos.isEmpty()) {
            for (AccessibilityNodeInfo nodo : nodos) {
                // 1. Intentar clic nativo en el nodo o en su contenedor padre clickable
                AccessibilityNodeInfo objetivo = nodo;
                while (objetivo != null) {
                    if (objetivo.isClickable()) {
                        if (objetivo.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                            return true;
                        }
                    }
                    objetivo = objetivo.getParent();
                }
                // 2. Respaldo: calcular el centro del elemento y tocar por gesto
                Rect rect = new Rect();
                nodo.getBoundsInScreen(rect);
                if (rect.width() > 0 && rect.height() > 0) {
                    return clickAt(rect.centerX(), rect.centerY());
                }
            }
        }
        return false;
    }

    // Ejecuta acciones globales del teléfono
    public void accionGlobal(String tipo) {
        switch (tipo.toLowerCase()) {
            case "atras":
                performGlobalAction(GLOBAL_ACTION_BACK);
                break;
            case "inicio":
                performGlobalAction(GLOBAL_ACTION_HOME);
                break;
            case "recientes":
                performGlobalAction(GLOBAL_ACTION_RECENTS);
                break;
            case "notificaciones":
                performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
                break;
        }
    }

    // Abre pantallas de configuración directamente
    public void abrirConfiguracion(String destino) {
        String action = Settings.ACTION_SETTINGS;
        switch (destino.toLowerCase()) {
            case "wifi":
                action = Settings.ACTION_WIFI_SETTINGS;
                break;
            case "bluetooth":
                action = Settings.ACTION_BLUETOOTH_SETTINGS;
                break;
            case "apps":
                action = Settings.ACTION_APPLICATION_SETTINGS;
                break;
            case "accesibilidad":
                action = Settings.ACTION_ACCESSIBILITY_SETTINGS;
                break;
            case "pantalla":
                action = Settings.ACTION_DISPLAY_SETTINGS;
                break;
            case "bateria":
                action = Settings.ACTION_BATTERY_SAVER_SETTINGS;
                break;
        }
        Intent intent = new Intent(action);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }
}
