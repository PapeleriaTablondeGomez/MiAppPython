import datetime

def ejecutar_tarea():
    ahora = datetime.datetime.now().strftime("%H:%M:%S")
    return f"¡Hola desde Python nativo en Android!\nHora exacta: {ahora}"
