# Uso del programa

La aplicación de P3 funciona en la terminal, sin ventanas. Requiere Java 21 y
las variables de entorno `DBA_LAB_URL` (URL de la API) y `DBA_TOKEN` (token).

Desde la raíz del repositorio, arrancad el servidor JADE en otra terminal:

```sh
./ejecutar_servidor.sh
```

Dejadlo abierto y ejecutad el bot en otra terminal:

```sh
./ejecutar_bot.sh
```

Este script compila P3 y lanza la consola. Introducid el ID del challenge y pulsad
Intro: `1` para termostato, `2-19` para grid o `20-22` para rescate. No hace falta
configurar `DBA_CHALLENGE_ID`. Podéis escribir `salir` en la selección para salir.

Durante la ejecución se muestra la posición del bot en coordenadas
`(fila, columna)`, empezando en 1, el siguiente objetivo, su tipo y la energía
restante. En rescate también aparece el ID del objetivo (`REINDEER` o `CABIN`).
La misma línea incluye `Pasos` (movimientos confirmados por la API) y
`Pasos/s` (velocidad reciente, recalculada al transcurrir al menos un segundo).
Las lecturas de sensores y los intentos sin desplazamiento no cuentan como pasos.
El contador se inicia con el primer intento de movimiento, se mantiene entre
objetivos y se reinicia al comenzar una partida. No añade peticiones ni hilos.
La energía ilimitada se indica como `Ilimitada`. El termostato muestra la
temperatura actual y la temperatura objetivo; la energía no aplica a ese reto.

Al terminar, la consola muestra el estado final y cierra su contenedor de agentes.
Para interrumpir una ejecución, pulsad `Ctrl+C`: se solicita el cierre de la
partida activa. El servidor JADE permanece abierto para futuras ejecuciones.
Si JADE no está disponible en `localhost`, se cancela el inicio antes de crear
una partida en DBA Lab.

## Optimización HTTP

Las decisiones de los agentes se mantienen. En el recorrido normal se consulta
el sensor de obstáculos y se envía el movimiento: dos peticiones por casilla
nueva. En casillas con los cuatro vecinos conocidos solo hace falta mover.

El objetivo se conserva hasta que Rudolph avanza la misión. La posición y la
energía se actualizan con acciones `APPLIED` confirmadas, y se verifican cada
100 pasos o 10 segundos. El estado se obtiene del `control` de las respuestas;
tras una pausa se vuelve a consultar. Las cachés se reinician entre partidas.

Si se pierde una respuesta de movimiento, se consulta su resultado registrado
por participante, comprobando el ID y la petición. El movimiento no se vuelve
a enviar. Si no puede confirmarse el resultado, se solicita el cierre de la
partida. Las lecturas fallidas permiten un único reintento tras consultar el estado.

Pruebas locales, sin utilizar DBA Lab ni la plataforma JADE abierta por el usuario:

```sh
./P3/comunicacion/test/run.sh
python3 P3/comunicacion/test/http_integration.py
```
