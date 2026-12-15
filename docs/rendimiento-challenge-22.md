# Rendimiento del challenge 22

Análisis del código actual y de una ejecución real del challenge 22, realizado el
15 de diciembre de 2026. Se estudia la aplicación acumulada de P3, sus agentes,
comportamientos, entornos, API, representación del mapa y salida de consola.
No se comparan versiones anteriores ni se cambia la navegación.

## Resultado medido

Un perfil de Java Flight Recorder de 15 segundos registró **14,701 segundos de
esperas HTTP en el hilo Searcher: el 98,0 % de la muestra**. La consola de la
misma ejecución mostraba 3,82 pasos/s. El perfil observó 55 movimientos durante
su ventana, además de consultas de los pasos situados en sus extremos.

Los tiempos siguientes son las esperas de Searcher dentro del cliente HTTP,
no mediciones aisladas del backend. Incluyen la espera de la respuesta remota y
su entrega al hilo. No permiten separar exactamente red y procesamiento del
servidor. Son una muestra temporal, no una garantía de latencia futura.

| Operación por paso | Muestras | Espera media | Mediana | Percentil 95 |
| --- | ---: | ---: | ---: | ---: |
| Consultar estado | 56 | 4,31 ms | 3,22 ms | 7,58 ms |
| Leer posición antes de decidir | 56 | 33,85 ms | 20,41 ms | 77,35 ms |
| Leer objetivo de Rudolph | 56 | 30,74 ms | 19,76 ms | 77,02 ms |
| Leer bumpers | 56 | 40,08 ms | 23,57 ms | 123,83 ms |
| Ejecutar movimiento | 55 | 82,43 ms | 79,09 ms | 147,41 ms |
| Leer posición después de moverse | 55 | 27,75 ms | 20,45 ms | 63,83 ms |
| Leer energía | 55 | 46,16 ms | 21,27 ms | 116,33 ms |

Sumar las medias da **265,31 ms por paso**, equivalentes a **3,77 pasos/s**.
Esta estimación concuerda con la velocidad observada. Las siete consultas se
esperan en serie; compartir el cliente HTTP ya evita crear clientes e hilos por
petición, pero mantiene esas siete esperas.

El proceso tenía 47 hilos en total. El cliente HTTP compartido mantenía un
selector y tres hilos auxiliares. La acumulación de clientes ya no aparece.

## Cómo se forma el coste

En [BHGrid.action](../P3/comunicacion/src/Behaviours/BHGrid.java), cada iteración
consulta estado, posición, objetivo y bumpers antes de elegir una dirección.
El método `move` del comportamiento llama a `EnvironmentGrid.move`, que ejecuta
la acción y vuelve a consultar la posición. Después se consulta la energía.

La parte acumulada de rescate añade una consulta del objetivo en cada paso:
[EnviromentChristmasRescue.getTargetPos](../P3/comunicacion/src/entorno/EnviromentChristmasRescue.java)
llama a `getCurrentObjective`, aunque Rudolph ya ha comunicado el objetivo por
JADE al comenzar ese tramo. Según el contrato de la API, ese objetivo solo
cambia cuando Rudolph avanza la misión.

La lectura inicial de posición también repite la posición obtenida al terminar
el movimiento anterior. En esta aplicación solo el buscador mueve al participante
PRINCIPAL; Santa y Rudolph ejecutan acciones de misión.

La lectura de energía es especialmente costosa en la muestra: aproximadamente
el 17 % de la suma de esperas por paso. El contrato establece que cada movimiento
cardinal consume una unidad, mientras que las lecturas y acciones de misión no
consumen energía. En la consola observada, 808 pasos y 59.192 unidades restantes
sumaban un presupuesto inicial de 60.000.

## Optimizaciones prioritarias que conservan las decisiones

1. **Reutilizar objetivo y posición inicial.** Guardar el objetivo ya leído por
   Rudolph hasta el siguiente avance de misión. Reutilizar la posición confirmada
   al terminar el paso anterior. Invalidar esas lecturas al iniciar otra partida,
   ante un resultado incierto o cuando cambie la misión. Mantener el primer acceso
   real necesario a cada sensor.
2. **Actualizar energía a partir de acciones confirmadas.** Leer el saldo inicial,
   descontar una unidad por movimiento confirmado y comprobarlo periódicamente.
   Los resultados inciertos requieren reconciliarse con la API. Una respuesta HTTP
   200 por sí sola no confirma el movimiento: hay que comprobar `actionStatus`,
   `control.runStatus` y el motivo de la respuesta.
3. **Aprovechar `control` para el estado.** Las acciones y percepciones ya devuelven
   el estado de la partida. La consulta específica de estado puede reservarse
   para sincronización y recuperación. Su ahorro es menor que el de los sensores
   anteriores: 4,31 ms por paso en esta muestra. No confiar indefinidamente en un
   estado guardado después de una pausa o un fallo de comunicación.
4. **Actualizar posición con un movimiento confirmado.** Con una posición inicial
   conocida y una acción cardinal aplicada correctamente, la siguiente posición
   se obtiene localmente. Conservar comprobaciones periódicas y recuperación ante
   incertidumbre. Hay que mutar el mismo objeto `Pair` de posición: el comportamiento
   mantiene una referencia a él y lo utiliza para decidir si ha llegado al objetivo.
5. **Reutilizar bumpers al volver a una casilla conocida.** El mapa guarda las
   casillas observadas. Si se conocen las cuatro adyacentes y el terreno es estático,
   se puede evitar otra lectura. No asumir que una casilla desconocida es libre.

Estas medidas afectan a adquisición y mantenimiento de datos, no a la elección
de direcciones ni a los protocolos JADE de los agentes. Antes de aplicarlas hay
que comprobar que una ejecución con las mismas respuestas produce la misma
secuencia de movimientos y conserva las condiciones de terminación.

### Ahorro orientativo con las medias de la muestra

| Escenario acumulativo | Peticiones habituales por paso | Espera estimada | Velocidad estimada |
| --- | ---: | ---: | ---: |
| Código actual | 7 | 265,31 ms | 3,77 pasos/s |
| Reutilizar objetivo y posición inicial | 5 | 200,72 ms | 4,98 pasos/s |
| Además, actualizar energía localmente | 4 | 154,56 ms | 6,47 pasos/s |
| Además, aprovechar `control` | 3 | 150,26 ms | 6,66 pasos/s |
| Además, actualizar posición localmente | 2 | 122,51 ms | 8,16 pasos/s |

Son cálculos de ahorro, **no resultados de una implementación optimizada**.
Excluyen comprobaciones periódicas, cambios de objetivo, errores y variación de
latencia. Con bumpers conocidos, un paso podría necesitar solo el movimiento;
sus 82,43 ms medios corresponderían a unos 12,13 pasos/s en esta muestra. Al
explorar terreno nuevo seguiría haciendo falta percibir los obstáculos.

## Otros puntos comprobados

- **Cálculo local.** Se ejecutó el `BHGrid` actual junto con el entorno de rescate,
  parseo real de JSON, mapa, contador y formato/sincronización de salida. Con una
  API simulada inmediata, un recorrido recto de 10.000 pasos tardó 0,271 segundos:
  0,027 ms por paso. Se calentó previamente con 5.000 pasos. La salida se descartó;
  no se midió el renderizado físico de la terminal ni el transporte HTTP real.
  Es una comprobación del coste local, no una prueba del challenge completo.
- **Consola y contador.** En el perfil real, todo el trabajo ajeno a las esperas
  HTTP ocupa aproximadamente el 2 % restante. No explica el límite observado.
  Reducir formato o mensajes tiene una prioridad muy inferior a evitar sensores.
- **Espera de 200 ms en Main.** Pertenece al hilo principal, que vigila el final de
  la partida. Searcher ejecuta su comportamiento en otro hilo. Esa espera no
  impone un límite de cinco pasos por segundo.
- **JADE.** Santa, Rudolph y el elfo esperan mensajes durante el desplazamiento.
  Sus intercambios intervienen en el inicio, cambios de objetivo y entrega; no
  añaden un diálogo JADE completo a cada casilla recorrida.
- **Tamaño del mapa.** El cliente utiliza un mapa disperso de casillas observadas,
  no una matriz de 100 millones de casillas. Cada decisión examina cuatro vecinos.
  El tamaño afecta al número de pasos necesarios, pero no introduce un barrido
  de 10.000 × 10.000 en cada paso.
- **Hash de coordenadas.** `Pair.hashCode` usa `Objects.hash`, que para enteros
  produce `961 + 31*fila + columna`. Hay colisiones entre coordenadas distintas.
  Conviene mejorar su distribución si crece el mapa conocido, pero el perfil
  actual no lo identifica como un coste comparable al de las consultas HTTP.
- **TCP.** El JDK instalado ya activa `TCP_NODELAY` en el cliente HTTP. Activar
  esa opción de nuevo no constituye una mejora pendiente en este entorno.
- **Paralelismo.** Lanzar movimientos concurrentes cambiaría las dependencias del
  bot y puede provocar `RUN_BUSY` o incertidumbre. Reducir lecturas redundantes
  tiene prioridad sobre añadir hilos o ejecutar movimientos en paralelo.

## Optimización implementada después del análisis

Se han aplicado las cinco medidas descritas en el entorno Grid y de rescate,
con comprobaciones de posición y saldo cada 100 movimientos o 10 segundos.
Los agentes y sus comportamientos conservan exactamente su código. El cliente
HTTP añade las consultas de resultados por ID y de la última acción del
participante para recuperar respuestas inciertas sin repetir movimientos.

La validación contrastó las secuencias completas de 69.839 movimientos, destinos
y saldos en 80 mapas con obstáculos y hasta tres objetivos. Las secuencias de la
implementación inmediatamente anterior a esta optimización y la optimizada
fueron idénticas. Esto comprueba la conservación del comportamiento; no compara
implementaciones históricas de las prácticas.

Con una API simulada que reproduce las esperas medias de la medición real, el
ensayo de 20 pasos pasó de 140 consultas y 5,354 segundos (**3,74 pasos/s**) a
40 consultas y 2,483 segundos (**8,06 pasos/s**). Es una prueba controlada con
latencias simuladas.

La prueba real posterior del challenge 22 (run 5178) registró 227 pasos en
30,111 segundos: **7,54 pasos/s**, sin errores en el log. El saldo y el contador
mantuvieron el presupuesto de 60.000 unidades. La ejecución de prueba se cerró
al terminar, con estado remoto `INTERRUPTED` y motivo `STUDENT_ABANDONED`, para
permitir que el usuario arranque su propia partida.

Las pruebas incluyen rechazo de acciones, resultados `STARTED`, respuesta perdida
tras aplicar un movimiento, resultados antiguos o de otra petición, lecturas
fallidas, cambios de objetivo, sincronización periódica, energía ilimitada y estados
terminales. Se ejecutan mediante `P3/comunicacion/test/run.sh`. La integración
HTTP y JADE se prueba con `P3/comunicacion/test/http_integration.py`, utilizando
un servidor simulado y una plataforma JADE separada en un puerto libre.

## Alcance de las mediciones

El servidor DBA es externo al repositorio; su implementación y el desglose
interno de sus tiempos no están disponibles en este análisis.

El perfil se tomó con `jcmd <pid> JFR.start`, configuración `profile`, duración
de 15 segundos y eventos `jdk.ThreadPark` con umbral de 1 ms. Se clasificaron
las esperas por la pila de llamadas de Searcher. La grabación temporal es
`/tmp/clench-step-profile.jfr`; sus agregados son
`/tmp/clench-profile-summary.json`. El ensayo local está en
`/tmp/clench_local_step_benchmark.py`.
