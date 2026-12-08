import json
import os

RUTA_ARCHIVO = "/sdcard/autobot_scripts.json"

PLANTILLA_INICIAL = [
    {
        "nombre": "Abrir Ajustes Wi-Fi",
        "repeticiones": 1,
        "pasos": [
            {"accion": "abrir_ajustes", "destino": "wifi"},
            {"accion": "esperar", "ms": 1500}
        ]
    },
    {
        "nombre": "Auto-Aceptar Boton",
        "repeticiones": 3,
        "pasos": [
            {"accion": "clic_texto", "texto": "Aceptar"},
            {"accion": "esperar", "ms": 1000},
            {"accion": "clic_texto", "texto": "Permitir"},
            {"accion": "esperar", "ms": 1000}
        ]
    },
    {
        "nombre": "Scroll y Clic X,Y",
        "repeticiones": 2,
        "pasos": [
            {"accion": "deslizar", "x1": 540, "y1": 1600, "x2": 540, "y2": 600, "duracion": 400},
            {"accion": "esperar", "ms": 1200},
            {"accion": "clic_xy", "x": 540, "y": 1100},
            {"accion": "esperar", "ms": 1000}
        ]
    }
]

def _ruta():
    try:
        if os.access("/sdcard", os.W_OK):
            return RUTA_ARCHIVO
    except Exception:
        pass
    return os.path.join(os.path.expanduser("~"), "autobot_scripts.json")

def cargar_scripts():
    r = _ruta()
    if os.path.exists(r):
        try:
            with open(r, "r", encoding="utf-8") as f:
                return json.dumps(json.load(f), indent=2, ensure_ascii=False)
        except Exception:
            pass
    return restaurar_ejemplos()

def guardar_scripts(texto_json):
    try:
        data = json.loads(texto_json)
        if not isinstance(data, list):
            return "Error: El JSON debe ser una lista [ ... ]"
        with open(_ruta(), "w", encoding="utf-8") as f:
            json.dump(data, f, indent=2, ensure_ascii=False)
        return f"Guardado OK ({len(data)} scripts activos)"
    except json.JSONDecodeError as e:
        return f"Error JSON linea {e.lineno}"
    except Exception as e:
        return f"Error: {str(e)}"

def restaurar_ejemplos():
    txt = json.dumps(PLANTILLA_INICIAL, indent=2, ensure_ascii=False)
    guardar_scripts(txt)
    return txt
