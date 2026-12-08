package com.miapp.python;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.chaquo.python.PyObject;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;

public class MainActivity extends AppCompatActivity {

    private TextView txtEstadoPermisos, txtLogConsola;
    private EditText edtJsonScripts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (!Python.isStarted()) {
            Python.start(new AndroidPlatform(this));
        }

        txtEstadoPermisos = findViewById(R.id.txtEstadoPermisos);
        txtLogConsola = findViewById(R.id.txtLogConsola);
        edtJsonScripts = findViewById(R.id.edtJsonScripts);

        Button btnPermisoOverlay = findViewById(R.id.btnPermisoOverlay);
        Button btnPermisoAccesibilidad = findViewById(R.id.btnPermisoAccesibilidad);
        Button btnIniciarFlotante = findViewById(R.id.btnIniciarFlotante);
        Button btnDetenerFlotante = findViewById(R.id.btnDetenerFlotante);
        Button btnGuardarScripts = findViewById(R.id.btnGuardarScripts);
        Button btnRestaurarEjemplo = findViewById(R.id.btnRestaurarEjemplo);

        btnPermisoOverlay.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            } else {
                Toast.makeText(this, "Permiso de superposición ya concedido", Toast.LENGTH_SHORT).show();
            }
        });

        btnPermisoAccesibilidad.setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            startActivity(intent);
            Toast.makeText(this, "Busca 'AutoBot Python' en Servicios descargados y actívalo", Toast.LENGTH_LONG).show();
        });

        btnIniciarFlotante.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Primero concede el permiso de Superposición", Toast.LENGTH_SHORT).show();
                return;
            }
            guardarScriptsEnPython();
            Intent intent = new Intent(this, FloatingOverlayService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
            txtLogConsola.setText("Panel flotante iniciado encima de la pantalla.");
        });

        btnDetenerFlotante.setOnClickListener(v -> {
            stopService(new Intent(this, FloatingOverlayService.class));
            txtLogConsola.setText("Panel flotante detenido.");
        });

        btnGuardarScripts.setOnClickListener(v -> guardarScriptsEnPython());

        btnRestaurarEjemplo.setOnClickListener(v -> {
            Python py = Python.getInstance();
            PyObject mod = py.getModule("main");
            String ejemplos = mod.callAttr("restaurar_ejemplos").toString();
            edtJsonScripts.setText(ejemplos);
            txtLogConsola.setText("Scripts de ejemplo restaurados por Python.");
        });

        cargarScriptsEnEditor();
    }

    @Override
    protected void onResume() {
        super.onResume();
        actualizarEstadoPermisos();
    }

    private void actualizarEstadoPermisos() {
        boolean overlayOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this);
        boolean accOk = (AutoClickService.instance != null);

        String estado = "• Superposición flotante: " + (overlayOk ? "✅ ACTIVO" : "❌ FALTA ACTIVAR") + "\n"
                + "• Servicio Accesibilidad: " + (accOk ? "✅ ACTIVO" : "❌ FALTA ACTIVAR");
        txtEstadoPermisos.setText(estado);
    }

    private void cargarScriptsEnEditor() {
        Python py = Python.getInstance();
        PyObject mod = py.getModule("main");
        String json = mod.callAttr("cargar_scripts").toString();
        edtJsonScripts.setText(json);
    }

    private void guardarScriptsEnPython() {
        Python py = Python.getInstance();
        PyObject mod = py.getModule("main");
        String resultado = mod.callAttr("guardar_scripts", edtJsonScripts.getText().toString()).toString();
        txtLogConsola.setText(resultado);
        Toast.makeText(this, resultado, Toast.LENGTH_SHORT).show();
    }
}
