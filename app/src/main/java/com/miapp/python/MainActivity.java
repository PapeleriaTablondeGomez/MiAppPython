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

        findViewById(R.id.btnPermisoOverlay).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            } else {
                Toast.makeText(this, "Permiso de superposicion ya concedido", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btnPermisoAccesibilidad).setOnClickListener(v -> {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            Toast.makeText(this, "Activa AutoBot Python en Servicios descargados", Toast.LENGTH_LONG).show();
        });

        findViewById(R.id.btnIniciarFlotante).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Concede primero el permiso de Superposicion", Toast.LENGTH_SHORT).show();
                return;
            }
            guardarScriptsEnPython();
            Intent intent = new Intent(this, FloatingOverlayService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent);
            else startService(intent);
            txtLogConsola.setText("Panel flotante iniciado.");
        });

        findViewById(R.id.btnDetenerFlotante).setOnClickListener(v -> {
            stopService(new Intent(this, FloatingOverlayService.class));
            txtLogConsola.setText("Panel flotante detenido.");
        });

        findViewById(R.id.btnGuardarScripts).setOnClickListener(v -> guardarScriptsEnPython());

        findViewById(R.id.btnRestaurarEjemplo).setOnClickListener(v -> {
            PyObject mod = Python.getInstance().getModule("main");
            edtJsonScripts.setText(mod.callAttr("restaurar_ejemplos").toString());
            txtLogConsola.setText("Scripts de ejemplo restaurados.");
        });

        PyObject mod = Python.getInstance().getModule("main");
        edtJsonScripts.setText(mod.callAttr("cargar_scripts").toString());
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean overlayOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this);
        boolean accOk = (AutoClickService.instance != null);
        txtEstadoPermisos.setText("Superposicion flotante: " + (overlayOk ? "ACTIVO" : "FALTA ACTIVAR") + "\n"
                + "Servicio Accesibilidad: " + (accOk ? "ACTIVO" : "FALTA ACTIVAR"));
    }

    private void guardarScriptsEnPython() {
        PyObject mod = Python.getInstance().getModule("main");
        String res = mod.callAttr("guardar_scripts", edtJsonScripts.getText().toString()).toString();
        txtLogConsola.setText(res);
        Toast.makeText(this, res, Toast.LENGTH_SHORT).show();
    }
}
