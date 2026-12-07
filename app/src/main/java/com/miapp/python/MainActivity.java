package com.miapp.python;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.chaquo.python.PyObject;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;

public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (!Python.isStarted()) {
            Python.start(new AndroidPlatform(this));
        }

        TextView txtResultado = findViewById(R.id.txtResultado);
        Button btnEjecutar = findViewById(R.id.btnEjecutar);

        btnEjecutar.setOnClickListener(v -> {
            Python py = Python.getInstance();
            PyObject modulo = py.getModule("main");
            PyObject respuesta = modulo.callAttr("ejecutar_tarea");
            txtResultado.setText(respuesta.toString());
        });
    }
}
