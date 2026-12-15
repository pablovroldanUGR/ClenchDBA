# Desglose del código de optimización: main frente a sin_gui


- **Rama original:** `main`, commit `c99cf07da909e151f4f811efdf7163f1a6357224`.
- **Rama actual:** `sin_gui`, commit `246aec27360c4a73a5a662d2dcf14f23141da221`.
- **Fuente del original:** `git show c99cf07da909e151f4f811efdf7163f1a6357224:ruta/del/archivo`.
- **Fuente del código nuevo:** archivos actuales del repositorio.


Este documento compara el código real de las dos ramas. Los métodos que se muestran contienen su firma y cuerpo completos y literales; una anotación `@Override` situada justo antes de la firma puede no repetirse en el bloque. Las declaraciones o bloques pequeños se identifican como tales. No se utilizan puntos suspensivos para ocultar partes del código ni se presenta pseudocódigo como si fuera una implementación.


**Alcance:** solo optimizaciones y el código auxiliar de coherencia/recuperación necesario para utilizarlas. No se atribuye ahorro a quitar la GUI, renombrar `printGUI`, cambiar la presentación, añadir `StepCounter`, los scripts de lanzamiento ni la configuración de NetBeans. Un método completo puede conservar alguna llamada de salida o del contador como contexto: eso no convierte esa línea en una optimización.


**Sobre “en qué fallaba el antiguo”:** varios métodos de `main` daban resultados correctos. Su problema era repetir viajes al servidor y crear recursos HTTP innecesarios. Cuando hay un fallo funcional o un cambio en el tratamiento de errores se señala de forma explícita, sin confundirlo con una mera ineficiencia.


**Cómo interpretar el ahorro de cada cambio.** Al inicio de cada apartado se indica el tiempo que evita o se aclara que no tiene un ahorro independiente. Las cifras en ms/paso son estimaciones basadas en las esperas HTTP medias medidas en el challenge 22, recogidas en [el análisis de rendimiento](rendimiento-challenge-22.md). No se cronometró cada cambio por separado ni se hizo una medición de rendimiento contra `main`: la comparación con `main` de este documento es de código. La muestra de tiempos ya utilizaba el cliente HTTP compartido. Los ahorros corresponden a consultas que efectivamente se evitan; las lecturas iniciales, las verificaciones y los errores reducen el ahorro neto. **No se deben sumar los apartados de soporte, los totales ni dos explicaciones de la misma consulta eliminada.**

## Índice


- [1. Mapa exacto de archivos y cambios](#mapa)

- [2. Cliente HTTP compartido](#http)

- [3. Nuevos campos, validez y caducidad](#campos)

- [4. Reutilización de control.runStatus](#estado)

- [5. Caché de posición](#posicion)

- [6. Movimiento confirmado y actualización local](#movimiento)

- [7. Caché y cálculo de energía](#energia)

- [8. Objetivo del Grid normal](#objetivo-grid)

- [9. Objetivo de Christmas y avance de misión](#objetivo-rescate)

- [10. getBumpers completo: caché y sensor](#bumpers)

- [11. Verificación cada 100 pasos o 10 segundos](#periodos)

- [12. Lecturas fallidas y validación de sensores](#lecturas)

- [13. Recuperación de movimientos sin repetirlos](#recuperacion)

- [14. Nuevos GET de resultados en ConexAPI](#resultado-http)

- [15. Nuevo input.actionCode en ResponseLAB](#parser)

- [16. Aborto y cierre de la partida](#cierre)

- [17. Reinicio de cachés e IDs desde cero](#reinicio)

- [18. synchronized y volatile](#concurrencia)

- [19. Validación de acciones de Santa y Rudolph](#mision)

- [20. Orden de lectura de energía en BHGrid](#orden)

- [21. Un paso completo antes y después](#recorrido)

- [22. Pruebas, medidas y límites de la comparación](#validacion)

- [Anexo A. Los ocho métodos HTTP: original y nuevo completos](#anexo-http)



<a id="mapa"></a>

## 1. Mapa exacto de archivos y cambios

**Ahorro de tiempo: No tiene ahorro propio: es el inventario de cambios. No debe sumarse a los apartados siguientes.**


| Archivo | Código de optimización o apoyo añadido/cambiado | Tipo de cambio |
| --- | --- | --- |
| `api/ConexAPI.java` | `HTTP_CLIENT`; envío con cliente compartido en ocho métodos. | Rendimiento y recursos. |
| `api/ConexAPI.java` | `getLastActionResult`, `getActionResult`, `readActionResult`. | Recuperación de resultados inciertos. |
| `api/ResponseLAB.java` | Campo `inputActionCode`, inicialización y parseo. | Correlación de resultados recuperados. |
| `entorno/EnvironmentGrid.java` | Campos de caché y seguimiento; `getPos`, `getEnergyLeft`, `getTargetPos`, `getBumpers`, `move`. | Menos percepciones HTTP y mantenimiento local. |
| `entorno/EnvironmentGrid.java` | `acceptControl`, sobrescritura de `checkStatus`. | Evitar GET de estado redundantes. |
| `entorno/EnvironmentGrid.java` | `syncDue`, `invalidateReadings`, ampliación de `resetEnvironment`. | Caducidad y ciclo de vida de los datos. |
| `entorno/EnvironmentGrid.java` | `adjacent`, `readSensor`, `sensorInt`, `resolveMovement`, `abortRun`, sobrescritura de `closeRun`. | Cálculo de coordenadas, validación y recuperación. |
| `entorno/EnviromentChristmasRescue.java` | `objectiveValid`, `getCurrentObjective`, invalidación en `FIRST`/`CONFIRM`. | Caché por objetivo de misión. |
| `entorno/EnviromentChristmasRescue.java` | Sobrescritura de `invalidateReadings`, `acceptMissionAction` y uso en acciones de misión. | Coherencia y tratamiento de errores. |
| Entornos Grid y rescate | Métodos seleccionados pasan a `synchronized`. | Exclusión mutua, no aceleración directa. |
| `entorno/Environment.java` | `runStatus` pasa a `volatile`. | Visibilidad entre hilos, no ahorro HTTP. |
| `Behaviours/BHGrid.java` | Lee energía después de mover, en vez de antes. | Coherencia con el saldo actualizado. |


`AgentSearcher.java` es idéntico al de `main`. No se ha sustituido la estrategia greedy, la distancia Manhattan, el seguimiento de paredes ni las reglas de giro. El `HashMap` del mapa ya existía en `main`; no es una conversión introducida por estas optimizaciones. `Pair.hashCode` tampoco se ha optimizado.


<a id="http"></a>

## 2. Cliente HTTP compartido

**Ahorro de tiempo: No cuantificado en ms/paso. Reutilizar `HttpClient` evita crear clientes, selectores e hilos por petición, pero no elimina ninguna consulta por sí solo. El perfil utilizado para cuantificar las demás mejoras ya tenía el cliente compartido; por tanto, no permite atribuirle un ahorro temporal separado.**


**Funcionalidad.** Enviar todas las peticiones del cliente DBA Lab.


**Qué ocurría en `main`.** Cada uno de ocho métodos ejecutaba `HttpClient.newHttpClient()` dentro de la llamada. Funcionalmente podía operar, pero no compartía el cliente ni sus recursos con la siguiente consulta. En la sesión analizada se observó una acumulación de miles de hilos HTTP.


**Por qué se cambió.** Para reutilizar el cliente, sus conexiones cuando el servidor las mantiene abiertas y sus recursos de E/S, en vez de construirlos de nuevo por operación.


**Cómo funciona ahora.**

1. La clase crea una sola instancia en `HTTP_CLIENT`.
2. `static` la comparte entre todas las instancias de `ConexAPI`.
3. `final` impide sustituir esa referencia; no significa que el cliente deje de administrar conexiones internamente.
4. Cada operación sigue creando su `HttpRequest` con su ruta, autorización y cuerpo, y lo envía con `HTTP_CLIENT.send`.


**Efecto concreto.** Reduce la creación de clientes e hilos. Esta mejora por sí sola no disminuye el número de peticiones HTTP.


**Condiciones y matices.** Compartir el cliente no equivale a reutilizar una misma petición para acciones distintas. Tampoco garantiza que una única conexión TCP permanezca abierta siempre: el servidor o la red pueden cerrarla. No se ha añadido un ejecutor de movimientos paralelos.


**Original: declaración local dentro de cada método, fragmento literal de `getSensor`.**


```java
        HttpClient http = HttpClient.newHttpClient();
```


**Nuevo: declaración a nivel de clase.**


```java
    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();
```


**Original: envío.**


```java
            HttpResponse<String> responseHTTP = http.send(request, HttpResponse.BodyHandlers.ofString());
```


**Nuevo: envío.**


```java
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
```


Los ocho métodos completos, con su código original y nuevo, están en el [anexo A](#anexo-http). Allí se conservan también las cabeceras, cuerpos y comprobaciones que no han cambiado por rendimiento.


<a id="campos"></a>

## 3. Nuevos campos, validez y caducidad

**Ahorro de tiempo: Sin ahorro directo independiente. Estos campos permiten las cachés; su beneficio ya se contabiliza en posición, energía, objetivo y estado.**


### Código original: estado del mundo guardado en Grid


```java
    protected Pair<Integer, Integer> position;
    protected Pair<Integer, Integer> current_target_pos;
    protected int energy_left;
```


### Código nuevo: estado y seguimiento de las cachés


```java
    protected Pair<Integer, Integer> position;
    protected Pair<Integer, Integer> current_target_pos;
    protected int energy_left;
    protected String energyMode;
    private final StepCounter stepCounter = new StepCounter();
    private static final int SYNC_STEPS = 100;
    private static final long SYNC_NANOS = 10_000_000_000L;
    private static final long STATUS_NANOS = 1_000_000_000L;
    private boolean positionValid;
    private boolean energyValid;
    private boolean targetValid;
    private int positionSteps;
    private int energySteps;
    private long positionSyncedAt;
    private long energySyncedAt;
    private long lastControlAt;
    // El servidor numera desde cero; -1 indica que todavía no se ha procesado ninguno.
    private int lastMovementActionId = -1;
```


`StepCounter` aparece dentro del bloque literal para no alterar el código mostrado, pero es instrumentación y queda fuera del ahorro de peticiones.


| Campo | Significado y quién lo modifica |
| --- | --- |
| `position` | El mismo `Pair` de coordenadas internas que ya existía. `getPos` lo contrasta y `move` lo actualiza tras confirmar la acción. |
| `energy_left` | Saldo guardado. `getEnergyLeft` lee el oficial y `move` resta una unidad cuando puede hacerlo con certeza. |
| `energyMode` | Modo leído de la API, o `UNAVAILABLE` si no hay sensor. Permite distinguir saldo finito e ilimitado. |
| `positionValid` | Autoriza a reutilizar posición; no significa que jamás vaya a releerse. |
| `energyValid` | Autoriza a utilizar el saldo/modo recibido y actualizarlo localmente. |
| `targetValid` | Objetivo fijo del Grid normal ya leído. Rescate usa además su propio `objectiveValid`. |
| `positionSteps`, `energySteps` | Movimientos desde la última sincronización de cada dato. Se reinician por separado al leer sus sensores. |
| `positionSyncedAt`, `energySyncedAt` | Instante monotónico de las últimas lecturas oficiales. |
| `lastControlAt` | Instante en que se aceptó un estado de API válido; permite evitar otro GET inmediato. |
| `SYNC_STEPS` | Máximo de 100 movimientos antes de exigir otra comprobación al acceder al dato. |
| `SYNC_NANOS` | Diez segundos; límite alternativo al número de pasos. |
| `STATUS_NANOS` | Un segundo; límite distinto para reutilizar `control`. |
| `lastMovementActionId` | ID del último movimiento procesado; `-1` representa que aún no hay ninguno. |


**Qué no hacía `main`:** guardaba posición y energía, pero no distinguía explícitamente si podía reutilizarlas ni su antigüedad. Por ello las volvía a consultar. Las marcas de validez nuevas permiten ahorrar HTTP sin suprimir todas las verificaciones.


<a id="estado"></a>

## 4. Reutilización de control.runStatus

**Ahorro de tiempo: ≈4,31 ms por paso en el que se evita el GET de estado. Es el menor ahorro HTTP cuantificado. El plazo de 1 segundo solo indica antigüedad de la observación: no garantiza que el estado remoto siga siendo el mismo. Además, una respuesta histórica de acciones puede contener un estado histórico aunque se reciba ahora; no debe interpretarse como una comprobación actual. Esta cifra describe el ahorro de la implementación, no una garantía de corrección de esa suposición.**


**Funcionalidad.** Comprobar si la partida sigue activa antes de que Grid continúe.


**Qué ocurría en `main`.** Grid heredaba `Environment.checkStatus`. Cada llamada hacía un GET de estado aunque el movimiento o sensor anterior acabara de devolver el mismo `control.runStatus`. La consulta funcionaba, pero repetía información disponible.


**Por qué se cambió.** Evitar un viaje HTTP por paso durante una ejecución continua, manteniendo una consulta real después de una pausa o cuando no se conserva un estado válido.


**Cómo funciona ahora.**

1. Si hay un estado aceptado hace menos de un segundo, `checkStatus` lo devuelve.
2. Si no, llama a `super.checkStatus`, que conserva la consulta y las validaciones del método base.
3. Marca el momento de la comprobación.
4. Ante una excepción no continúa indefinidamente con el estado anterior: invalida/aborta mediante `abortRun`.


**Efecto concreto.** Normalmente elimina `GET /runs/{runId}` de cada paso.


**Condiciones y matices.** Se reutiliza un estado recibido realmente de la API; no se supone siempre `ACTIVE`. El umbral es de un segundo desde el último `control` aceptado, no de un segundo desde el inicio del programa.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/entorno/Environment.java`, a partir de la línea 74.


Grid heredaba este método de `Environment`; no tenía todavía esta sobrescritura.


```java
    public RunStatus checkStatus() throws IOException, InterruptedException {
        
        if (this.runID == -1) {
            throw new IllegalStateException("No hay una run iniciada.");
        }

        ResponseLAB runInfo = api.getStatus(this.runID);

        if (runInfo == null || runInfo.runStatus == null) {
            throw new IOException("La respuesta no contiene un estado válido.");
        }

        if (runInfo.runId != -1 && runInfo.runId != this.runID) {
            throw new IOException("La API devolvió el estado de otra run.");
        }

        this.runStatus = runInfo.runStatus;
        
        
        if(this.runStatus == RunStatus.SUCCEEDED){
            Main.printGUI("[RUN][COMPLETED] Reto " + this.challengeID + " completado.");
        }
        
        return this.runStatus;
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 120.


```java
    public synchronized RunStatus checkStatus() throws IOException, InterruptedException {
        if (lastControlAt != 0 && System.nanoTime() - lastControlAt < STATUS_NANOS) {
            return runStatus;
        }
        try {
            RunStatus status = super.checkStatus();
            lastControlAt = System.nanoTime();
            return status;
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw abortRun("No se pudo confirmar el estado: " + e.getMessage());
        }
    }
```


### Nuevo método que actualiza la información de control


### `acceptControl` — método añadido


**Original en `main`:** no existía.


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 108.


```java
    protected boolean acceptControl(ResponseLAB response) {
        if (response == null || response.runStatus == null
                || (response.runId != -1 && response.runId != runID)) {
            lastControlAt = 0;
            return false;
        }
        runStatus = response.runStatus;
        lastControlAt = System.nanoTime();
        return true;
    }
```


Desglose: `null` y ausencia de `runStatus` invalidan la respuesta; si hay un `runId` distinto del de la partida, también se rechaza. Si `runId` vale `-1`, el código permite que falte ese dato. Al aceptar, actualiza `runStatus` y `lastControlAt`. Por tanto, no sería exacto decir que exige siempre un ID presente.


<a id="posicion"></a>

## 5. Caché de posición

**Ahorro de tiempo: ≈33,85 ms por paso al evitar la lectura de posición anterior a la decisión. La lectura posterior al movimiento aporta otros ≈27,75 ms en el apartado 6: ambas mejoras de posición suman ≈61,60 ms por paso. No sumar ese total otra vez. Las lecturas iniciales y las resincronizaciones reducen el ahorro neto.**


**Funcionalidad.** Obtener la posición que utiliza Grid para decidir y comprobar la llegada.


**Qué ocurría en `main`.** `getPos` enviaba una percepción en cada llamada. El comportamiento lo llamaba al comenzar el paso y `EnvironmentGrid.move` volvía a llamarlo al terminar. La primera lectura del paso siguiente repetía la posición que acababa de obtenerse.


**Por qué se cambió.** Conservar una posición confirmada entre movimientos y contrastarla periódicamente, en vez de leerla dos veces por paso.


**Cómo funciona ahora.**

1. Comprueba `positionValid` y los límites de `syncDue`.
2. Si puede reutilizar el dato, devuelve directamente el mismo `Pair`.
3. Si necesita comprobarlo, lee `grid.position` y valida `x` e `y` con `sensorInt`.
4. Convierte `y` en fila y `x` en columna, sumando uno como ya hacía `main`.
5. Si el valor oficial discrepa del guardado y se consideraba válido, invalida el resto de lecturas y el mapa observado.
6. Actualiza el `Pair`, marca la posición válida y reinicia su antigüedad y contador.


**Efecto concreto.** Elimina las lecturas repetidas de posición en la ruta normal; se mantienen lecturas iniciales, periódicas y de recuperación.


**Condiciones y matices.** La sincronización se hace cuando se llama al getter y se cumple el límite. No hay un hilo nuevo que se despierte cada diez segundos.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 72.


```java
    public Pair<Integer, Integer> getPos() {
        
        if (this.runID != -1) {

            ResponseLAB response = api.getSensor(this.runID, this.SENSOR_POSITION, super.agents.get(AGENT_ROLE_CODE).agentID);

            if (response != null) {

                this.runStatus = response.runStatus;
                this.position.setFirst(Integer.valueOf(response.value.get("y")) + 1);
                this.position.setSecond(Integer.valueOf(response.value.get("x")) + 1);
                
                this.setCell(this.position.getFirst(), this.position.getSecond(), CellType.AGENT);
                updateGridMap();
            }
        } else {
            Main.printGUI(this.envName + "[ERROR] No se puede leer la posición: no hay una run iniciada.");
        }

        return this.position;
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 200.


```java
    public synchronized Pair<Integer, Integer> getPos() {
        if (!positionValid || syncDue(positionSteps, positionSyncedAt)) {
            ResponseLAB response = readSensor(SENSOR_POSITION, agents.get(AGENT_ROLE_CODE).agentID);
            int row = sensorInt(response, "y") + 1;
            int col = sensorInt(response, "x") + 1;
            if (positionValid && (!position.getFirst().equals(row) || !position.getSecond().equals(col))) {
                // Una discrepancia obliga a volver a medir el saldo y los obstáculos.
                invalidateReadings();
            }
            position.setFirst(row);
            position.setSecond(col);
            positionValid = true;
            positionSteps = 0;
            positionSyncedAt = System.nanoTime();
            setCell(row, col, CellType.AGENT);
        }
        return position;
    }
```


**Ejemplo de coordenadas:** `x=4, y=2` de la API se guarda como `(fila=3, columna=5)`. Tras un movimiento norte confirmado pasa a `(2,5)`. Se conserva el objeto para que la referencia de posición que tiene `BHGrid` vea esos nuevos valores.


<a id="movimiento"></a>

## 6. Movimiento confirmado y actualización local

**Ahorro de tiempo: ≈27,75 ms por paso al sustituir la lectura de posición posterior al movimiento por la actualización local confirmada. Este método también permite descontar energía localmente, cuyo ahorro de ≈46,16 ms se cuenta exclusivamente en el apartado 7. El POST que ejecuta el movimiento sigue siendo necesario: sus ≈82,43 ms medios no se eliminan.**


**Funcionalidad.** Enviar la dirección elegida por el comportamiento y mantener el estado de ese paso.


**Qué ocurría en `main`.** El método enviaba la acción, asignaba el estado si recibía una respuesta no nula y consultaba otra vez la posición. Esa consulta era correcta pero costosa. La comprobación de respuesta no validaba en este método un ID nuevo ni distinguía explícitamente `APPLIED` de `REJECTED` para calcular estado local.


**Por qué se cambió.** Una acción cardinal confirmada determina la siguiente casilla y el consumo de una unidad. Aprovechar esa certeza permite evitar percepciones adicionales.


**Cómo funciona ahora.**

1. No envía acciones si el estado local ya no es `ACTIVE`.
2. Traduce la misma dirección a su código `grid.move.*`.
3. Obtiene una posición válida mediante `getPos` y calcula el vecino con `adjacent`.
4. Envía el POST de movimiento una sola vez.
5. Confirma o recupera su resultado con `resolveMovement` y guarda el ID procesado.
6. Solo con `APPLIED` y estado `ACTIVE` o `SUCCEEDED` calcula el desplazamiento.
7. Marca la casilla anterior como libre y modifica el mismo `Pair` de posición; no lo sustituye.
8. Avanza el contador de sincronización de posición si esa información era válida.
9. Si conoce un saldo finito válido, resta una unidad y avanza su contador.
10. Con un rechazo u otro resultado no inferible, invalida las lecturas. Si la partida terminó con fallo, marca el saldo como desconocido.
11. Si se ha invalidado la posición y la partida sigue activa, obtiene una lectura oficial antes de continuar.


**Efecto concreto.** El paso normal ya no necesita consultar `grid.position` después de cada movimiento ni `grid.energy` para conocer cada decremento.


**Condiciones y matices.** `APPLIED` con estado `FAILED` no se usa para inferir posición: puede tratarse de una colisión u otra condición terminal. `REJECTED` no suma un paso ni descuenta energía. Las llamadas a `StepCounter` dentro del método son medición, no reducción de HTTP. La elección de dirección sigue en el comportamiento.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 204.


```java
    public void move(Direction dir) {
        

        if (this.runID != -1) {
            String action = "";
            switch (dir) {
                case NORTH:
                    action = ACTION_MOVE_NORTH;
                    break;
                case EAST:
                    action = ACTION_MOVE_EAST;
                    break;
                case SOUTH:
                    action = ACTION_MOVE_SOUTH;
                    break;
                case WEST:
                    action = ACTION_MOVE_WEST;
                    break;
                default:
                    Main.printGUI(this.envName + "[ERROR] Dirección de movimiento no válida: " + dir);
                    return;
            };

            ResponseLAB response = api.executeAction(this.runID, action, super.agents.get(AGENT_ROLE_CODE).agentID);

            if (response != null) {
                this.runStatus = response.runStatus;
            }

            Integer oldRow = this.position.getFirst();
            Integer oldCol = this.position.getSecond();
            if (oldRow != null && oldCol != null && isValidGridPos(oldRow, oldCol)) {
                setCell(oldRow, oldCol, CellType.FREE);
            }

            getPos();

        } else {
            Main.printGUI(this.envName + "[ERROR] No se puede mover el agente: no hay una run iniciada.");
        }

    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 323.


```java
    public synchronized void move(Direction dir) {
        if (runStatus != RunStatus.ACTIVE) {
            return;
        }
        String action;
        switch (dir) {
            case NORTH: action = ACTION_MOVE_NORTH; break;
            case EAST: action = ACTION_MOVE_EAST; break;
            case WEST: action = ACTION_MOVE_WEST; break;
            case SOUTH: action = ACTION_MOVE_SOUTH; break;
            default: throw new IllegalArgumentException("Dirección de movimiento no válida: " + dir);
        }
        getPos();
        int oldRow = position.getFirst();
        int oldCol = position.getSecond();
        Pair<Integer, Integer> destination = adjacent(dir);
        stepCounter.start();
        ResponseLAB response = resolveMovement(action,
                api.executeAction(runID, action, agents.get(AGENT_ROLE_CODE).agentID));
        lastMovementActionId = response.actionId;
        if ("APPLIED".equals(response.actionStatus)
                && (runStatus == RunStatus.ACTIVE || runStatus == RunStatus.SUCCEEDED)) {
            setCell(oldRow, oldCol, CellType.FREE);
            // Mantener el objeto: BHGrid conserva una referencia a esta posición.
            position.setFirst(destination.getFirst());
            position.setSecond(destination.getSecond());
            if (positionValid) {
                positionSteps++;
            }
            setCell(position.getFirst(), position.getSecond(), CellType.AGENT);
            if (energyValid && "FINITE".equals(energyMode)) {
                energy_left = Math.max(0, energy_left - 1);
                energySteps++;
            }
            stepCounter.recordStep();
        } else {
            invalidateReadings();
            if (runStatus != RunStatus.ACTIVE) {
                energy_left = -1;
            }
        }
        if (!positionValid && runStatus == RunStatus.ACTIVE) {
            getPos();
        }
    }
```


### Cálculo del vecino


### `adjacent` — método añadido


**Original en `main`:** no existía.


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 219.


```java
    private Pair<Integer, Integer> adjacent(Direction dir) {
        int row = position.getFirst();
        int col = position.getSecond();
        switch (dir) {
            case NORTH: row--; break;
            case SOUTH: row++; break;
            case EAST: col++; break;
            case WEST: col--; break;
        }
        return new Pair<>(row, col);
    }
```


| Dirección | Cambio aplicado a las coordenadas internas |
| --- | --- |
| `NORTH` | Fila menos uno. |
| `SOUTH` | Fila más uno. |
| `EAST` | Columna más uno. |
| `WEST` | Columna menos uno. |

`adjacent` no decide qué movimiento conviene ni consulta sensores. Solo calcula la casilla correspondiente a una dirección ya elegida.


<a id="energia"></a>

## 7. Caché y cálculo de energía

**Ahorro de tiempo: ≈46,16 ms por paso al evitar la consulta habitual de energía: es la mayor eliminación de una consulta individual en la muestra. Se mantiene la lectura inicial y las verificaciones periódicas; por ello, el ahorro neto promedio será algo menor. No hay que sumarlo de nuevo como parte del apartado 6.**


**Funcionalidad.** Entregar el saldo restante al agente y a la salida de progreso.


**Qué ocurría en `main`.** `getEnergyLeft` consultaba el sensor en cada llamada. En energía finita almacenaba `remaining`, pero no aprovechaba la regla de consumo de una unidad por movimiento para calcular los saldos intermedios.


**Por qué se cambió.** Eliminar una lectura por paso manteniendo comprobaciones periódicas del saldo oficial.


**Cómo funciona ahora.**

1. Si el reto no anuncia el sensor, usa el modo `UNAVAILABLE` y no hace una petición a un código vacío.
2. Solo intenta leer energía cuando la partida sigue activa.
3. Lee cuando el modo/saldo no es válido o, siendo finito, toca sincronizar.
4. Para `FINITE`, obtiene `remaining` con `sensorInt`.
5. Para `UNLIMITED`, conserva el modo. Un modo distinto de esos dos provoca un aborto, no una suposición silenciosa.
6. Marca el dato como válido y reinicia el contador y el tiempo de su lectura.
7. Entre verificaciones devuelve el saldo que ya actualizó `move`.


**Efecto concreto.** La energía finita deja de costar una percepción por movimiento. El modo ilimitado puede conservarse sin repetir lecturas de saldo.


**Condiciones y matices.** La regla de una unidad se toma del contrato de los retos actuales: las lecturas y acciones de misión no gastan energía. No se aplica el descuento a movimientos inciertos o rechazados. El método no comprueba que todo entero recibido sea no negativo; no hay que atribuirle una validación de rango que el código no implementa.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 181.


```java
    public int getEnergyLeft() {
        
        if (this.runID != -1) {
            ResponseLAB response = api.getSensor(this.runID, this.SENSOR_ENERGY, super.agents.get(AGENT_ROLE_CODE).agentID);

            if (response != null) {
                this.runStatus = response.runStatus;
                
                if(response.value.get("mode").equals("FINITE")){
                    this.energy_left = Integer.parseInt(response.value.get("remaining"));
                }
                
                Main.updateInfo(this.toString());
            } else {
                Main.printGUI("Algo salio mal. Response = null (Grid.getEnergyLeft)");
            }
        } else {
            Main.printGUI(this.envName + "[ERROR] No se puede leer la energía: no hay una run iniciada.");
        }

        return energy_left;
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 273.


```java
    public synchronized int getEnergyLeft() {
        if (SENSOR_ENERGY.isEmpty()) {
            energyMode = "UNAVAILABLE";
        } else if (runStatus == RunStatus.ACTIVE
                && (!energyValid || ("FINITE".equals(energyMode) && syncDue(energySteps, energySyncedAt)))) {
            ResponseLAB response = readSensor(SENSOR_ENERGY, agents.get(AGENT_ROLE_CODE).agentID);
            energyMode = response.value.get("mode");
            if ("FINITE".equals(energyMode)) {
                energy_left = sensorInt(response, "remaining");
            } else if (!"UNLIMITED".equals(energyMode)) {
                throw abortRun("Modo de energía no válido: " + energyMode);
            }
            energyValid = true;
            energySteps = 0;
            energySyncedAt = System.nanoTime();
        }
        reportProgress();
        return energy_left;
    }
```


**Ejemplo:** con saldo oficial de 60.000, diez movimientos aplicados dejan 59.990 sin diez consultas intermedias. Al tocar la comprobación, `remaining` del servidor sustituye el valor calculado. El contador y la antigüedad de energía son independientes de los de posición.


<a id="objetivo-grid"></a>

## 8. Objetivo del Grid normal

**Ahorro de tiempo: Una consulta del objetivo evitada por paso después de la lectura inicial, mientras siga siendo válido. No hay una medición en ms específica del Grid normal. Los ≈30,74 ms del apartado 9 corresponden al objetivo de rescate y no demuestran la misma latencia en este tipo de challenge. Este caso y el apartado 9 son alternativas según el entorno, no dos ahorros acumulables en un mismo paso.**


**Funcionalidad.** Obtener la casilla final en los retos anteriores de tipo Grid.


**Qué ocurría en `main`.** `getTargetPos` leía `grid.target` cada vez que el comportamiento pedía el objetivo. Ese destino es fijo durante la partida, así que las lecturas repetidas no aportaban un objetivo nuevo.


**Por qué se cambió.** Conservar ese destino hasta que se reinicie la partida o se invalide la confianza en los datos.


**Cómo funciona ahora.**

1. Si `targetValid` es falso, consulta el sensor.
2. Valida y convierte las coordenadas.
3. Marca el objetivo como válido y la casilla como `GOAL`.
4. Las siguientes llamadas devuelven el objetivo guardado.


**Efecto concreto.** Evita una consulta de objetivo por cada paso del Grid normal.


**Condiciones y matices.** Este objetivo no caduca cada diez segundos: es fijo por contrato. Esos límites temporales se aplican a posición y energía. Los objetivos sucesivos de Christmas se resuelven en la sobrescritura de rescate, no con este mismo indicador.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 157.


```java
    public Pair<Integer, Integer> getTargetPos() {

        if (this.runID != -1) {

            ResponseLAB response = api.getSensor(this.runID, this.SENSOR_TAGET_POS);

            if (response != null) {

                this.runStatus = response.runStatus;
                this.current_target_pos.setFirst(Integer.valueOf(response.value.get("y")) + 1);
                this.current_target_pos.setSecond(Integer.valueOf(response.value.get("x")) + 1);

                if (!this.current_target_pos.equals(this.position)) {
                    this.setCell(this.current_target_pos.getFirst(), this.current_target_pos.getSecond(), CellType.GOAL);
                    updateGridMap();
                }
            }
        } else {
            Main.printGUI(this.envName + "[ERROR] No se puede leer el objetivo: no hay una run iniciada.");
        }

        return current_target_pos;
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 262.


```java
    public synchronized Pair<Integer, Integer> getTargetPos() {
        if (!targetValid) {
            ResponseLAB response = readSensor(SENSOR_TAGET_POS);
            current_target_pos.setFirst(sensorInt(response, "y") + 1);
            current_target_pos.setSecond(sensorInt(response, "x") + 1);
            targetValid = true;
            setCell(current_target_pos.getFirst(), current_target_pos.getSecond(), CellType.GOAL);
        }
        return current_target_pos;
    }
```


<a id="objetivo-rescate"></a>

## 9. Objetivo de Christmas y avance de misión

**Ahorro de tiempo: ≈30,74 ms por paso al evitar releer el objetivo de Rudolph durante el mismo tramo. Se mantiene la consulta inicial y la necesaria al cambiar de objetivo o invalidar la caché. La cifra corresponde al challenge 22; no incluye un ahorro adicional por las validaciones de las acciones de misión.**


**Funcionalidad.** Mantener el reno o la cabaña activa que comunica Rudolph.


**Qué ocurría en `main`.** `getCurrentObjective` leía el sensor de Rudolph en cada llamada. `getTargetPos` lo llamaba durante el recorrido, aunque el objetivo seguía siendo el mismo hasta avanzar la misión.


**Por qué se cambió.** Leer una vez por tramo y volver a leer cuando el propio protocolo ejecuta `FIRST` o `CONFIRM`.


**Cómo funciona ahora.**

1. El campo nuevo `objectiveValid` indica si ya se leyó el destino activo.
2. Cuando es falso, se consulta el sensor de Rudolph usando su `agentID`.
3. Se acepta un destino de tipo `REINDEER` o `CABIN`; otro tipo no se convierte en un destino ficticio.
4. Se validan ID y coordenadas, se actualizan `current_target` y `current_target_pos` y se marca la casilla `GOAL`.
5. Después de una lectura correcta, `objectiveValid` pasa a verdadero y el método devuelve el dato guardado.
6. Antes de enviar `FIRST` o `CONFIRM`, se pone a falso para que la siguiente lectura corresponda al objetivo nuevo.


**Efecto concreto.** Evita leer el mismo objetivo de misión en todos los pasos.


**Condiciones y matices.** El protocolo JADE de los agentes no se ha sustituido. Esta caché presupone que los avances de misión los ejecuta la aplicación a través de estas funciones. `getBumpers` y los métodos de objetivo siguen existiendo.


### `getCurrentObjective`


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/entorno/EnviromentChristmasRescue.java`, a partir de la línea 85.


```java
    public ChristmasObjective getCurrentObjective() {
        if (this.runID != -1) {

            ResponseLAB response = api.getSensor(runID, SENSOR_GET_OBJECTIVE, super.agents.get(ROL_RUDOLPH).agentID);
            if (response != null) {

                this.runStatus = response.runStatus;

                String kind = response.value.get("kind");
                Pair<Integer, Integer> objectivePos = new Pair<>(Integer.parseInt(response.value.get("y")) + 1, Integer.parseInt(response.value.get("x")) + 1);
                int id = Integer.parseInt(response.value.get("id"));

                this.current_target = new ChristmasObjective(kind, objectivePos, id);
                this.current_target_pos = this.current_target.pos;
                
                this.setCell(objectivePos.getFirst(), objectivePos.getSecond(), CellType.GOAL);
            } else {
                Main.printGUI(this.envName + "[ERROR] Algo salio mal buscando el objetivo (RUDOLPH). Response = null ");
            }
        } else {
            Main.printGUI(this.envName + "[ERROR] No se puede leer el objetivo: no hay una run iniciada.");
        }

        return this.current_target;
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnviromentChristmasRescue.java`, a partir de la línea 101.


```java
    public synchronized ChristmasObjective getCurrentObjective() {
        if (!objectiveValid) {
            ResponseLAB response = readSensor(SENSOR_GET_OBJECTIVE, agents.get(ROL_RUDOLPH).agentID);
            String kind = response.value.get("kind");
            if (!"REINDEER".equals(kind) && !"CABIN".equals(kind)) {
                throw abortRun("No hay un objetivo de misión válido: " + kind);
            }
            Pair<Integer, Integer> objectivePos = new Pair<>(sensorInt(response, "y") + 1,
                    sensorInt(response, "x") + 1);
            current_target = new ChristmasObjective(kind, objectivePos, sensorInt(response, "id"));
            current_target_pos = current_target.pos;
            objectiveValid = true;
            setCell(objectivePos.getFirst(), objectivePos.getSecond(), CellType.GOAL);
            reportProgress();
        }
        return current_target;
    }
```


### `getTargetPos` se conserva en rescate

Sigue llamando a `getCurrentObjective`; el ahorro está dentro de este último. La firma añade `synchronized`.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/entorno/EnviromentChristmasRescue.java`, a partir de la línea 112.


```java
    public Pair<Integer, Integer> getTargetPos() {
        if (this.runID != -1) {

            this.getCurrentObjective();

            if (this.current_target == null || this.current_target.pos == null
                    || this.current_target.pos.getFirst() == null
                    || this.current_target.pos.getSecond() == null) {
                return null;
            }

        } else {
            Main.printGUI(this.envName + "[ERROR] No se puede leer el objetivo: no hay una run iniciada.");
            return null;
        }

        return this.current_target.pos;
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnviromentChristmasRescue.java`, a partir de la línea 120.


```java
    public synchronized Pair<Integer, Integer> getTargetPos() {
        if (this.runID != -1) {

            this.getCurrentObjective();

            if (this.current_target == null || this.current_target.pos == null
                    || this.current_target.pos.getFirst() == null
                    || this.current_target.pos.getSecond() == null) {
                return null;
            }

        } else {
            Main.printConsole(this.envName + "[ERROR] No se puede leer el objetivo: no hay una run iniciada.");
            return null;
        }

        return this.current_target.pos;
    }
```


### `getFirstObjective`: invalidación antes de FIRST


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/entorno/EnviromentChristmasRescue.java`, a partir de la línea 48.


```java
    public void getFirstObjective() {
        
        if (this.runID != -1) {

            ResponseLAB response = api.executeAction(runID, super.agents.get(ROL_RUDOLPH).agentID, ACTION_NEXT_OBJECTIVE, "FIRST");
            if (response != null) {
                this.runStatus = response.runStatus;
            }
        } else {
            Main.printGUI(this.envName + "[ERROR] No se pudo confirmar el primer objetivo: no hay una run iniciada.");
        }
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnviromentChristmasRescue.java`, a partir de la línea 64.


```java
    public synchronized void getFirstObjective() {
        
        if (this.runID != -1) {

            objectiveValid = false;
            ResponseLAB response = api.executeAction(runID, super.agents.get(ROL_RUDOLPH).agentID, ACTION_NEXT_OBJECTIVE, "FIRST");
            acceptMissionAction(response);
        } else {
            Main.printConsole(this.envName + "[ERROR] No se pudo confirmar el primer objetivo: no hay una run iniciada.");
        }
    }
```


### `confirmRescue`: invalidación antes de CONFIRM


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/entorno/EnviromentChristmasRescue.java`, a partir de la línea 61.


```java
    public RunStatus confirmRescue(int objectiveId) {
        
        if (this.runID != -1) {
            ResponseLAB response = api.executeAction(runID, super.agents.get(ROL_RUDOLPH).agentID, ACTION_NEXT_OBJECTIVE, "CONFIRM", objectiveId);
            if (response != null) {
                this.runStatus = response.runStatus;
                
                if(this.runStatus != RunStatus.ACTIVE){
                    try{
                        closeRun();
                    }
                    catch (Exception e){
                        Main.printGUI("[CHRISTMAS RESCUE][ERROR] " + e.getMessage());
                    }
                }
            }
        } else {
            Main.printGUI(this.envName + "[ERROR] No se pudo confirmar el rescate del reno: no hay una run iniciada.");
        }
        
        return this.runStatus;
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnviromentChristmasRescue.java`, a partir de la línea 76.


```java
    public synchronized RunStatus confirmRescue(int objectiveId) {
        
        if (this.runID != -1) {
            objectiveValid = false;
            ResponseLAB response = api.executeAction(runID, super.agents.get(ROL_RUDOLPH).agentID, ACTION_NEXT_OBJECTIVE, "CONFIRM", objectiveId);
            acceptMissionAction(response);
            if (response != null) {
                
                if(this.runStatus != RunStatus.ACTIVE){
                    try{
                        closeRun();
                    }
                    catch (Exception e){
                        Main.printConsole("[CHRISTMAS RESCUE][ERROR] " + e.getMessage());
                    }
                }
            }
        } else {
            Main.printConsole(this.envName + "[ERROR] No se pudo confirmar el rescate del reno: no hay una run iniciada.");
        }
        
        return this.runStatus;
    }
```


**Diferencia entre los dos indicadores:** `targetValid` pertenece al objetivo fijo del Grid base. `objectiveValid` pertenece a la misión de rescate y se invalida con sus avances. No son un único objetivo global que se reutilice indebidamente entre tipos de challenge.


<a id="bumpers"></a>

## 10. getBumpers completo: caché y sensor

**Ahorro de tiempo: ≈40,08 ms por cada paso en el que las cuatro casillas adyacentes ya están conocidas y se evita el sensor; 0 ms de ahorro HTTP cuando hay que leer los bumpers. Si la proporción de pasos que reutilizan el mapa es p, la contribución media estimada es 40,08 × p ms/paso. El efecto adicional de usar `EnumMap` no se ha medido por separado.**


**Funcionalidad.** Devolver el tipo de casilla de las cuatro direcciones adyacentes.


**Qué ocurría en `main`.** Siempre consultaba `grid.bumpers` y actualizaba el mapa. El mapa ya contenía observaciones previas, pero no se usaban para evitar otra lectura cuando todos los vecinos eran conocidos.


**Por qué se cambió.** Aprovechar el terreno observado al volver a zonas conocidas, conservando la percepción para cualquier vecino desconocido.


**Cómo funciona ahora.**

1. Crea un `EnumMap` porque las claves son valores de `Direction`.
2. Inicializa `complete=true` y examina las cuatro direcciones.
3. Calcula la casilla vecina con `adjacent` y recupera su `CellType` del mapa.
4. Si alguna es `UNKNOWN`, marca el resultado incompleto y deja de intentar resolverlo solo con caché.
5. Si las cuatro son conocidas, devuelve los cuatro bumpers sin HTTP.
6. Si faltaba información, vacía el resultado parcial y consulta el sensor.
7. Exige que cada valor sea un booleano representado por `true` o `false`.
8. `true` se convierte en `WALL`. Para `false` conserva `GOAL` si la casilla ya era un destino y, en caso contrario, usa `FREE`.
9. Guarda el resultado completo y las observaciones en el mapa.


**Efecto concreto.** En casillas con cuatro vecinos conocidos el paso puede necesitar solo la petición de movimiento; en terreno nuevo mantiene la percepción de obstáculos.


**Condiciones y matices.** El método no se ha eliminado ni renombrado. `BHGrid` sigue llamando a `grid.getBumpers()`. El mapa ya era disperso y usaba `HashMap` en `main`. La optimización principal es el ahorro HTTP; `EnumMap` es una mejora adicional pequeña. Se presupone terreno estático y se elimina lo observado al invalidar o iniciar otra partida.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 94.


```java
    public Map<Direction, CellType> getBumpers() {
        
        Map<Direction, CellType> bumpers = new HashMap<>();
        
        if (this.runID != -1) {

            ResponseLAB response = api.getSensor(this.runID, SENSOR_BUMPERS, super.agents.get(AGENT_ROLE_CODE).agentID);

            if (response != null) {
                
                this.runStatus = response.runStatus;
                boolean mapChanged = false;
                for (Map.Entry<String, String> value : response.value.entrySet()) {

                    int adjRow = position.getFirst();
                    int adjCol = position.getSecond();

                    Direction dir = Direction.valueOf(value.getKey().toUpperCase());

                    switch (dir) {
                        case NORTH:
                            adjRow -= 1;
                            break; // 0 = NORTH (Fila anterior)
                        case EAST:
                            adjCol += 1;
                            break; // 1 = EAST  (Columna siguiente)
                        case SOUTH:
                            adjRow += 1;
                            break; // 2 = SOUTH (Fila siguiente)
                        case WEST:
                            adjCol -= 1;
                            break; // 3 = WEST  (Columna anterior)
                        default:
                            Main.printGUI("[ERROR | GETBUMPERS]: Valor de bumper no coincide");
                            return null;
                    }

                    if (isValidGridPos(adjRow, adjCol)) {
                        CellType type = CellType.FREE;
                        if (Boolean.valueOf(value.getValue())) {
                            type = CellType.WALL;
                        } else if (getCell(adjRow, adjCol) == CellType.GOAL) {
                            type = CellType.GOAL;
                        }

                        bumpers.put(dir, type);
                        setCell(adjRow, adjCol, type);
                        mapChanged = true;
                    }
                }

                if (mapChanged) {
                    Main.updateMap(grid_map, this.position);
                    Main.updateInfo(this.toString());
                }
            }
        } else {
            Main.printGUI(this.envName + "[ERROR] No se pueden leer los bumpers: no hay una run iniciada.");
        }

        return bumpers;
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 231.


```java
    public synchronized Map<Direction, CellType> getBumpers() {
        Map<Direction, CellType> bumpers = new EnumMap<>(Direction.class);
        boolean complete = true;
        for (Direction dir : Direction.values()) {
            Pair<Integer, Integer> cell = adjacent(dir);
            CellType type = getCell(cell.getFirst(), cell.getSecond());
            if (type == CellType.UNKNOWN) {
                complete = false;
                break;
            }
            bumpers.put(dir, type == CellType.AGENT ? CellType.FREE : type);
        }
        if (complete) {
            return bumpers;
        }
        bumpers.clear();
        ResponseLAB response = readSensor(SENSOR_BUMPERS, agents.get(AGENT_ROLE_CODE).agentID);
        for (Direction dir : Direction.values()) {
            String value = response.value.get(dir.name().toLowerCase(Locale.ROOT));
            if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
                throw abortRun("Lectura de obstáculos incompleta: " + dir);
            }
            Pair<Integer, Integer> cell = adjacent(dir);
            CellType type = Boolean.parseBoolean(value) ? CellType.WALL
                    : getCell(cell.getFirst(), cell.getSecond()) == CellType.GOAL ? CellType.GOAL : CellType.FREE;
            bumpers.put(dir, type);
            setCell(cell.getFirst(), cell.getSecond(), type);
        }
        return bumpers;
    }
```


**Detalles importantes:** una casilla `UNKNOWN` nunca se asume libre; obliga a consultar. La marca `AGENT` se devuelve como `FREE` porque representa una casilla ocupada por el propio buscador, no una pared estática. Se devuelve un resultado de cuatro direcciones. En `main`, `Boolean.valueOf` convertiría un texto no reconocido en `false`; el código nuevo rechaza valores que no sean booleanos, en vez de considerar libre una lectura mal formada. Ese último punto es validación, no velocidad.


<a id="periodos"></a>

## 11. Verificación cada 100 pasos o 10 segundos

**Ahorro de tiempo: Sin ahorro adicional independiente. La verificación consume consultas de posición y energía que reducen ligeramente los ahorros de los apartados 5–7. En régimen estable, si la comprobación se activa cada 100 movimientos, el coste orientativo amortizado de esas dos lecturas es ≈0,74–0,80 ms/paso, usando las medias observadas de posición y energía. El límite de 10 segundos, las invalidaciones y la fase de lectura pueden cambiar esa frecuencia; no es una medida directa del verificador.**


**Funcionalidad.** Decidir cuándo contrastar de nuevo un dato calculado localmente.


**Qué ocurría en `main`.** No existía `syncDue`, porque posición y energía se leían repetidamente en vez de utilizarse entre verificaciones.


**Por qué se cambió.** Evitar ambos extremos: consultar todo en cada paso o conservar indefinidamente un cálculo local sin contrastarlo.


**Cómo funciona ahora.**

1. Cada dato mantiene sus propios pasos desde lectura y su instante de sincronización.
2. Se cumple la condición al llegar a 100 movimientos o superar diez segundos.
3. La condición se evalúa al acceder al getter; no ejecuta consultas por su cuenta.
4. Tras una lectura oficial se reinician los pasos de ese dato y se guarda el nuevo instante.


**Efecto concreto.** Añade verificaciones espaciadas sin recuperar el coste de una percepción por paso.


**Condiciones y matices.** El operador es OR: basta cualquiera de los dos límites. Un `nanoTime` no es una fecha; sirve para medir diferencias de tiempo monotónico. La comprobación de estado usa otro umbral, de un segundo.


### `syncDue` — método añadido


**Original en `main`:** no existía.


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 196.


```java
    private boolean syncDue(int steps, long syncedAt) {
        return steps >= SYNC_STEPS || System.nanoTime() - syncedAt >= SYNC_NANOS;
    }
```


**Ejemplos:** con `steps=100` se sincroniza aunque hayan transcurrido solo cinco segundos; con `steps=40` también se sincroniza si han pasado diez segundos. Si el bot está parado y nadie llama a los getters, esta función no genera tráfico en segundo plano.


<a id="lecturas"></a>

## 12. Lecturas fallidas y validación de sensores

**Ahorro de tiempo: Sin ahorro directo en una ejecución sin errores. Ante fallos puede añadir una consulta de estado y un reintento de sensor. Su función es validar y recuperar lecturas; no se le atribuye una mejora de pasos/s.**


**Funcionalidad.** Leer percepciones sin devolver silenciosamente un dato antiguo ante una respuesta fallida.


**Qué ocurría en `main`.** Muchos getters solo actualizaban el dato si `response != null` y luego devolvían el valor que conservaran. Si la respuesta se perdía, podían devolver la posición o saldo anterior sin una indicación explícita de que la lectura había fallado.


**Por qué se cambió.** Al introducir datos calculados y guardados, es necesario invalidarlos y recuperar una lectura fiable cuando falla una percepción.


**Cómo funciona ahora.**

1. Envía una lectura mediante `api.getSensor`.
2. Acepta una respuesta con control válido y un mapa `value` no vacío.
3. Si falla, invalida las lecturas y usa `super.checkStatus`, saltándose la caché de estado.
4. Si el estado real ya no es activo, aborta sin otra percepción.
5. Si sigue activo, permite un único reintento de esa lectura.
6. Si el segundo intento sigue siendo inválido, solicita detener/cerrar la partida.
7. Los getters validan después los campos concretos: enteros, modo de energía, tipo de objetivo o cuatro booleanos.


**Efecto concreto.** En el caso normal añade comprobaciones locales, no más HTTP que la lectura necesaria. En errores puede añadir una consulta de estado y un reintento.


**Condiciones y matices.** Una lectura se puede reintentar porque no mueve al agente ni consume energía en estos retos; este permiso no se aplica a movimientos. El método no garantiza por sí solo todos los campos de `value`: esa validación corresponde también al getter que lo usa.


### `readSensor` — método añadido


**Original en `main`:** no existía.


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 163.


```java
    protected ResponseLAB readSensor(String sensor, int... agentId) {
        ResponseLAB response = api.getSensor(runID, sensor, agentId);
        if (acceptControl(response) && !response.value.isEmpty()) {
            return response;
        }
        invalidateReadings();
        try {
            super.checkStatus();
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw abortRun("No se pudo recuperar el sensor " + sensor);
        }
        if (runStatus != RunStatus.ACTIVE) {
            throw abortRun("La partida ha terminado: " + runStatus);
        }
        // Las lecturas no modifican el mundo; se permite un único reintento.
        response = api.getSensor(runID, sensor, agentId);
        if (!acceptControl(response) || response.value.isEmpty()) {
            throw abortRun("No se pudo leer el sensor " + sensor);
        }
        return response;
    }
```


### `sensorInt` — método añadido


**Original en `main`:** no existía.


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 188.


```java
    protected int sensorInt(ResponseLAB response, String key) {
        try {
            return Integer.parseInt(response.value.get(key));
        } catch (NumberFormatException e) {
            throw abortRun("Valor no válido en el sensor: " + key);
        }
    }
```


En `sensorInt`, una cadena ausente, no numérica o que no cabe en `int` provoca `NumberFormatException` y conduce a `abortRun`. No se añade aquí una validación de rango de coordenadas. Las excepciones de interrupción restauran la marca del hilo antes de detener el procesamiento.


<a id="recuperacion"></a>

## 13. Recuperación de movimientos sin repetirlos

**Ahorro de tiempo: Sin ahorro directo en la ruta normal: si la respuesta confirma el movimiento, no hay consultas de recuperación. Si es incierta, se añaden GET y esperas entre intentos. Evita repetir una acción cuya ejecución se desconoce, pero no hay una medición separada de tiempo ahorrado en ese caso.**


**Funcionalidad.** Resolver si un POST de movimiento realmente se aplicó cuando su respuesta no es concluyente.


**Qué ocurría en `main`.** No existía `resolveMovement`. `move` asignaba el estado si recibía una respuesta y consultaba la posición. No había en este método una correlación de resultados con la acción pendiente por ID y código. En el recorrido normal esto podía funcionar, pero no proporciona la confirmación necesaria para actualizar posición y energía solo a partir de acciones.


**Por qué se cambió.** Impedir que una respuesta perdida obligue a reenviar el movimiento o que se use como confirmación el resultado de otro movimiento anterior.


**Cómo funciona ahora.**

1. La ruta rápida exige `control` válido, ID mayor que el último procesado y estado `APPLIED` o `REJECTED`.
2. Una respuesta síncrona válida corresponde al POST que se acaba de enviar; en esa ruta no exige el campo `input`.
3. Si falta certeza, invalida los datos calculados.
4. Si conoce un ID posterior al ya procesado, consulta esa acción; si no, consulta la última acción del participante PRINCIPAL.
5. Para un resultado recuperado exige un ID nuevo y que `input.actionCode` coincida con el movimiento solicitado.
6. Si el resultado es definitivo (`APPLIED` o `REJECTED`), lo devuelve al método `move`.
7. Si sigue pendiente o no se puede validar, hace hasta cuatro consultas de resultados. Entre consultas espera 50 ms.
8. Si no se confirma, aborta. Ninguna de esas consultas reenvía el POST de movimiento.


**Efecto concreto.** No reduce las peticiones del camino de error; permite ahorrar percepciones en el camino normal sin duplicar movimientos ante pérdidas de respuesta.


**Condiciones y matices.** El ID tiene que ser posterior, no consecutivo: los IDs se asignan a todo el run y pueden existir acciones de Santa/Rudolph entre dos movimientos. Los 50 ms solo se ejecutan en recuperación. Los cuatro intentos no garantizan resolver una acción que tarde más en quedar confirmada. El tiempo total no se limita a las pausas de 50 ms: incluye lo que tarde cada consulta HTTP. Esta optimización no ha añadido un timeout explícito a los `send` ya existentes.


### `resolveMovement` — método añadido


**Original en `main`:** no existía.


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 293.


```java
    private ResponseLAB resolveMovement(String action, ResponseLAB initial) {
        ResponseLAB result = initial;
        if (acceptControl(result) && result.actionId > lastMovementActionId
                && ("APPLIED".equals(result.actionStatus) || "REJECTED".equals(result.actionStatus))) {
            return result;
        }
        // Una respuesta perdida nunca autoriza a repetir el movimiento.
        invalidateReadings();
        for (int attempt = 0; attempt < 4; attempt++) {
            result = result != null && result.actionId > lastMovementActionId
                    ? api.getActionResult(runID, agents.get(AGENT_ROLE_CODE).agentID, result.actionId)
                    : api.getLastActionResult(runID, agents.get(AGENT_ROLE_CODE).agentID);
            if (acceptControl(result) && result.actionId > lastMovementActionId
                    && action.equals(result.inputActionCode)) {
                if ("APPLIED".equals(result.actionStatus) || "REJECTED".equals(result.actionStatus)) {
                    return result;
                }
            }
            if (attempt < 3) {
                try {
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw abortRun("Interrumpida la recuperación del movimiento.");
                }
            }
        }
        throw abortRun("No se pudo confirmar el movimiento; no se ha repetido la acción.");
    }
```


**Ejemplos:**

- Último movimiento procesado `12`; Rudolph ejecuta la acción `13`; movimiento nuevo `14`: se acepta `14 > 12`.
- La respuesta del movimiento `14` se pierde y `/last` devuelve ese `14` con el código correcto: se procesa una vez, sin reenviar el movimiento.
- `/last` devuelve el viejo `12`, incluso con la misma dirección: no confirma un movimiento nuevo.
- `/last` devuelve un ID nuevo pero `grid.move.west` cuando se solicitó `grid.move.east`: tampoco confirma la petición pendiente.
- Si devuelve `STARTED`, se vuelve a consultar su registro; no se mueve por segunda vez.


<a id="resultado-http"></a>

## 14. Nuevos GET de resultados en ConexAPI

**Ahorro de tiempo: Sin ahorro directo independiente. Estos GET solo permiten recuperar resultados inciertos y añaden tiempo cuando se usan; no eliminan una espera habitual por paso. El beneficio funcional de no repetir movimientos pertenece al apartado 13.**


**Funcionalidad.** Consultar un resultado de acción ya registrado en el servidor.


**Qué ocurría en `main`.** Estos tres métodos no existían en `main`. El cliente tenía las operaciones de enviar acciones, leer sensores, estado e información de agentes, pero no estos accesos de recuperación.


**Por qué se cambió.** Para recuperar un resultado sin realizar de nuevo la acción que modifica el mundo.


**Cómo funciona ahora.**

1. `getLastActionResult` pasa el sufijo `last` a la función común.
2. `getActionResult` transforma el ID numérico en el sufijo de la acción.
3. `readActionResult` construye la ruta del run y del participante, añade autorización y hace GET.
4. Utiliza `HTTP_CLIENT`, valida el código HTTP y parsea el JSON mediante `ResponseLAB`.
5. Ante una interrupción conserva la marca del hilo; ante un fallo devuelve `null` para que la recuperación decida si puede continuar.


**Efecto concreto.** Aporta recuperación por consulta. No se ejecutan estas llamadas en cada paso normal.


**Condiciones y matices.** La ruta lleva `agentId`: no debe confundirse el último movimiento del buscador con una acción de otro participante.


### `getLastActionResult` — método añadido


**Original en `main`:** no existía.


Procedencia: `sin_gui:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 303.


```java
    public ResponseLAB getLastActionResult(int runID, int agentId) {
        return readActionResult(runID, agentId, "last");
    }
```


### `getActionResult` — método añadido


**Original en `main`:** no existía.


Procedencia: `sin_gui:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 307.


```java
    public ResponseLAB getActionResult(int runID, int agentId, int actionId) {
        return readActionResult(runID, agentId, Integer.toString(actionId));
    }
```


### `readActionResult` — método añadido


**Original en `main`:** no existía.


Procedencia: `sin_gui:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 311.


```java
    private ResponseLAB readActionResult(int runID, int agentId, String action) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(api + "/runs/" + runID + "/agents/" + agentId + "/actions/" + action))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        try {
            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            validateResponse(response);
            return new ResponseLAB(response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Main.printConsole("[API][ERROR] Consulta de acción interrumpida.");
            return null;
        } catch (Exception e) {
            Main.printConsole("[API][ERROR] No se pudo recuperar el resultado de la acción: " + e.getMessage());
            return null;
        }
    }
```


Las rutas resultantes son `GET /runs/{runId}/agents/{agentId}/actions/last` y `GET /runs/{runId}/agents/{agentId}/actions/{actionId}`. El método común no repite acciones y no cambia sus códigos ni sus cuerpos.


<a id="parser"></a>

## 15. Nuevo input.actionCode en ResponseLAB

**Ahorro de tiempo: Sin ahorro de peticiones ni ahorro temporal medido. El parseo de `input.actionCode` añade una comprobación local para correlacionar el resultado recuperado con la acción solicitada.**


**Funcionalidad.** Saber a qué acción corresponde el resultado recuperado.


**Qué ocurría en `main`.** Ya se guardaban `actionId`, `actionStatus` y el control, pero no se almacenaba `input.actionCode`. Sin ese campo no se puede correlacionar el código de una petición incierta con el registro que devuelve el servidor.


**Por qué se cambió.** Para comprobar a la vez que el resultado es nuevo y que corresponde a la dirección pendiente.


**Cómo funciona ahora.**

1. Se añade el campo `inputActionCode`.
2. Su valor inicial es `null`: no se inventa una dirección cuando la respuesta no la incluye.
3. Si `input` existe y es un objeto JSON, busca `actionCode`.
4. Si ese valor existe y no es nulo, lo guarda.
5. `resolveMovement` lo exige en la ruta de recuperación; si falta no trata ese registro como una confirmación segura.


**Efecto concreto.** Validación local del resultado; no añade consultas ni cambia la representación de los sensores.


**Condiciones y matices.** El campo se añade para la recuperación. El resto del parseo de control, valor de sensores y estado de acciones no se reescribe por esta optimización.


### Declaraciones originales de acciones en main


```java
    public int actionId;
    public String actionStatus;
    public String reasonCodeAction;
```


### Declaraciones nuevas


```java
    public int actionId;
    public String actionStatus;
    public String reasonCodeAction;
    public String inputActionCode;
```


### Constructores original y nuevo


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/api/ResponseLAB.java`, a partir de la línea 34.


```java
    public ResponseLAB(){
        // Sensores
        this.sensorId = "";
        this.value = new HashMap<>();
        
        // Acciones
        this.actionId = -1;
        this.actionStatus = "";
        this.reasonCodeAction = "";
        
        // Control
        this.runId = -1;
        this.runStatus = null;
        this.isAlive = false;
        this.objectivePhase = "";
        this.remainingObjectives = -1;
        this.reasonCode = "";
        
        // Agentes
        this.agents = new HashMap<>();
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/api/ResponseLAB.java`, a partir de la línea 37.


```java
    public ResponseLAB(){
        // Sensores
        this.sensorId = "";
        this.value = new HashMap<>();
        
        // Acciones
        this.actionId = -1;
        this.actionStatus = "";
        this.reasonCodeAction = "";
        this.inputActionCode = null;
        
        // Control
        this.runId = -1;
        this.runStatus = null;
        this.isAlive = false;
        this.objectivePhase = "";
        this.remainingObjectives = -1;
        this.reasonCode = "";
        
        // Agentes
        this.agents = new HashMap<>();
    }
```


### Bloque nuevo del parser

**Original en main:** no existía un bloque equivalente que leyera `input.actionCode`.


```java
            if (json.has("input") && json.get("input").isJsonObject()) {
                JsonObject input = json.getAsJsonObject("input");
                if (input.has("actionCode") && !input.get("actionCode").isJsonNull()) {
                    this.inputActionCode = input.get("actionCode").getAsString();
                }
            }
```


<a id="cierre"></a>

## 16. Aborto y cierre de la partida

**Ahorro de tiempo: Sin ahorro directo de tiempo por paso. Gestiona el cierre y el aborto ante resultados no fiables; puede añadir la petición de cierre. No se contabiliza como aceleración.**


**Funcionalidad.** Detener la ejecución cuando los datos o el resultado de una acción no pueden confirmarse.


**Qué ocurría en `main`.** Grid heredaba directamente `Environment.closeRun`. No existían `abortRun` ni la invalidación de cachés porque tampoco existía ese seguimiento local. Con la optimización no basta con dejar los datos guardados después de un error.


**Por qué se cambió.** Evitar que una excepción o cierre deje autorizadas lecturas locales de una partida anterior o de una acción no confirmada.


**Cómo funciona ahora.**

1. `abortRun` invalida las lecturas.
2. Si la partida sigue activa, intenta `closeRun`.
3. Si el cierre no puede confirmarse por una excepción, usa `UNINITALIZED` como estado local y registra el problema.
4. Devuelve una `IllegalStateException` que sus llamadores lanzan para detener el procesamiento.
5. La sobrescritura de `closeRun` delega el cierre al método original y, en un `finally`, invalida los datos y borra `lastControlAt`.


**Efecto concreto.** Es coherencia y parada ante fallos, no reducción directa de latencia.


**Condiciones y matices.** Aquí sí cambia el tratamiento de errores. Si la red impide confirmar el cierre, el código no puede garantizar que el servidor ya cerró la partida; `UNINITALIZED` no es una confirmación remota de cancelación.


### `abortRun` — método añadido


**Original en `main`:** no existía.


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 146.


```java
    protected IllegalStateException abortRun(String message) {
        invalidateReadings();
        if (runStatus == RunStatus.ACTIVE) {
            try {
                closeRun();
            } catch (IOException | InterruptedException e) {
                // Detener el bot; no afirmar un estado remoto que no se ha confirmado.
                runStatus = RunStatus.UNINITALIZED;
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                Main.printConsole(envName + "[ERROR] No se pudo confirmar el cierre: " + e.getMessage());
            }
        }
        return new IllegalStateException(message);
    }
```


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/entorno/Environment.java`, a partir de la línea 108.


Grid heredaba este método de `Environment`; no tenía todavía esta sobrescritura.


```java
    public RunStatus closeRun() throws IOException, InterruptedException {
        
        if (this.runID == -1) {
            Main.printGUI("[RUN][ERROR] No hay una run iniciada.");
            throw new IllegalStateException("No hay una run iniciada.");
        }
        
        ResponseLAB responseInfo = api.closeChallenge(this.runID);
        
        if (responseInfo == null || responseInfo.runStatus == null) {
            throw new IOException("La respuesta de cierre no contiene un estado válido.");
        }

        this.runStatus = responseInfo.runStatus;
        Main.printGUI("[RUN][CLOSED] Run " + this.runID + " cerrada con estado " + this.runStatus + ".");

        return this.runStatus;
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 137.


```java
    public synchronized RunStatus closeRun() throws IOException, InterruptedException {
        try {
            return super.closeRun();
        } finally {
            invalidateReadings();
            lastControlAt = 0;
        }
    }
```


<a id="reinicio"></a>

## 17. Reinicio de cachés e IDs desde cero

**Ahorro de tiempo: Sin ahorro directo de tiempo por paso. Evita reutilizar datos de otra partida y admite IDs de acción desde cero. Las lecturas que se repiten al reiniciar son necesarias; no constituyen una mejora de velocidad.**


**Funcionalidad.** Preparar el entorno para una partida nueva e invalidar información que ya no es fiable.


**Qué ocurría en `main`.** El reinicio borraba posición, objetivo, energía y mapa. Eso bastaba para el estado antiguo, pero no para los nuevos indicadores, tiempos e IDs de caché, que no existían en main.


**Por qué se cambió.** Para no reutilizar datos ni identificadores procesados de otro run.


**Cómo funciona ahora.**

1. `resetEnvironment` vacía los `Pair` y reinicia saldo y modo.
2. Llama a `invalidateReadings`, que deja a falso los indicadores de validez y vacía las observaciones del mapa.
3. Reinicia los pasos desde sincronización y la marca del último control.
4. Reinicia `lastMovementActionId` a `-1`.
5. En rescate, la sobrescritura de `invalidateReadings` también deja `objectiveValid=false`.
6. El código de reinicio de rescate sigue creando un objetivo inicial nuevo después de llamar al reinicio de Grid.


**Efecto concreto.** Permite utilizar la optimización en runs nuevos y recuperaciones sin heredar cachés antiguas.


**Condiciones y matices.** `invalidateReadings` borra la confianza en los datos y el mapa; por sí solo no vacía el objeto de posición ni todos los valores numéricos. Los getters consultan sus indicadores. El vaciado de coordenadas está en el reinicio completo.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 46.


```java
    protected void resetEnvironment() {
        this.position.clear();
        this.current_target_pos.clear();

        this.energy_left = -1;
        grid_map.clear();
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 67.


```java
    protected synchronized void resetEnvironment() {
        this.position.clear();
        this.current_target_pos.clear();

        this.energy_left = -1;
        this.energyMode = null;
        stepCounter.reset();
        invalidateReadings();
        positionSteps = 0;
        energySteps = 0;
        lastControlAt = 0;
        lastMovementActionId = -1;
        grid_map.clear();
    }
```


### `invalidateReadings` — método añadido


**Original en `main`:** no existía.


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnvironmentGrid.java`, a partir de la línea 101.


```java
    protected synchronized void invalidateReadings() {
        positionValid = false;
        energyValid = false;
        targetValid = false;
        grid_map.clear();
    }
```


### `invalidateReadings` — método añadido


**Original en `main`:** no existía.


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnviromentChristmasRescue.java`, a partir de la línea 42.


```java
    protected synchronized void invalidateReadings() {
        super.invalidateReadings();
        objectiveValid = false;
    }
```


### La corrección del ID cero

En `main` no existía `lastMovementActionId`. Al introducirlo cometí inicialmente el error de iniciarlo a cero. La API puede numerar la primera acción de un Grid normal con ID `0`, por lo que `0 > 0` era falso y el cliente terminaba abortando. Esto no era un fallo original de main: era una regresión intermedia de la optimización, ya corregida.

En Christmas quedaba oculto porque Santa y Rudolph ejecutan acciones antes del primer movimiento del buscador. El código final utiliza `-1` tanto en la declaración como en el reinicio; `0 > -1` acepta la primera acción. Después de procesarla, otro resultado viejo con ID `0` ya no se acepta como movimiento nuevo.


```java
    private int lastMovementActionId = -1;
```


```java
        lastMovementActionId = -1;
```


Las pruebas ahora cubren también `STARTED` con ID cero, pérdida de su respuesta, reinicio de la numeración y los IDs de participantes del Grid normal, termostato y rescate.


<a id="concurrencia"></a>

## 18. synchronized y volatile

**Ahorro de tiempo: Sin ahorro directo cuantificado. `synchronized` y `volatile` aportan exclusión mutua y visibilidad entre hilos; no eliminan HTTP y pueden añadir un pequeño coste local que no se ha aislado en las medidas.**


**Funcionalidad.** Coordinar la información compartida entre agentes y el hilo que observa el estado de la partida.


**Qué ocurría en `main`.** Los métodos correspondientes no tenían estas firmas sincronizadas y `runStatus` era un campo ordinario. La ausencia de cachés reducía lo que se mantenía localmente, pero no ofrecía esta coordinación explícita para las actualizaciones nuevas.


**Por qué se cambió.** Para que una actualización del entorno compartido no se mezcle con otra llamada que use datos parcialmente modificados.


**Cómo funciona ahora.**

1. Los métodos marcados `synchronized` usan el monitor de la misma instancia del entorno.
2. Dos llamadas sincronizadas sobre ese objeto no modifican a la vez la secuencia de estado protegida.
3. `volatile` en `runStatus` da visibilidad de sus cambios a lectores que no toman ese monitor.
4. No se crean hilos adicionales ni se convierten los movimientos en operaciones paralelas.


**Efecto concreto.** Apoyo de coherencia. No reduce peticiones por sí mismo y no es una técnica para aumentar paralelismo.


**Condiciones y matices.** `volatile` no vuelve atómicos todos los campos de la caché ni sustituye una sección crítica. `synchronized` tampoco hace que cualquier acceso no sincronizado quede automáticamente protegido.


### Campo de estado: original


```java
    public RunStatus runStatus;
```


### Campo de estado: nuevo


```java
    public volatile RunStatus runStatus;
```


### Ejemplo de firma: original


```java
    public Pair<Integer, Integer> getPos() {
```


### Ejemplo de firma: nuevo


```java
    public synchronized Pair<Integer, Integer> getPos() {
```


| Clase | Métodos de main cuya firma añade synchronized |
| --- | --- |
| `EnvironmentGrid` | `resetEnvironment`, `getPos`, `getBumpers`, `getTargetPos`, `getEnergyLeft`, `move`. |
| `EnviromentChristmasRescue` | `getFirstObjective`, `confirmRescue`, `getCurrentObjective`, `getTargetPos`, `searcherValidation`, `deliverValidation`. |

Los métodos añadidos `checkStatus`, `closeRun` e `invalidateReadings` del entorno Grid también están sincronizados; la invalidación de rescate también. Sus cuerpos y firmas completos están en las secciones correspondientes.


<a id="mision"></a>

## 19. Validación de acciones de Santa y Rudolph

**Ahorro de tiempo: Sin ahorro directo independiente. Validar las acciones de Santa y Rudolph protege la coherencia de la misión. Los ≈30,74 ms/paso de reutilizar el objetivo ya están contados en el apartado 9.**


**Funcionalidad.** Comprobar que una acción de misión realmente se ha confirmado antes de continuar con el estado local.


**Qué ocurría en `main`.** Los métodos de misión asignaban el estado si la respuesta no era nula. Una respuesta ausente podía dejar el estado anterior y no se exigía aquí `APPLIED` para una acción con partida aún activa.


**Por qué se cambió.** Para no conservar un objetivo o estado de misión como si un avance no confirmado se hubiera aplicado correctamente.


**Cómo funciona ahora.**

1. `acceptMissionAction` exige un `control` aceptable.
2. Si la partida sigue activa, exige además que la acción esté `APPLIED`.
3. Ante incertidumbre no repite la acción de misión: aborta.
4. `searcherValidation` y `deliverValidation` utilizan el mismo validador que las acciones de Rudolph.
5. Las condiciones de los protocolos JADE y la elección de las direcciones no se reescriben.


**Efecto concreto.** Correctitud asociada a la caché del objetivo, no ahorro directo de peticiones.


**Condiciones y matices.** Las acciones de misión inciertas no utilizan la recuperación de movimientos por `/last` implementada para PRINCIPAL: en estos métodos se solicita abortar si no se confirman. No se debe afirmar que todos los roles tengan la misma política de recuperación.


### `acceptMissionAction` — método añadido


**Original en `main`:** no existía.


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnviromentChristmasRescue.java`, a partir de la línea 47.


```java
    private void acceptMissionAction(ResponseLAB response) {
        if (!acceptControl(response)) {
            throw abortRun("No se pudo confirmar la acción de misión; no se ha repetido.");
        }
        if (runStatus == RunStatus.ACTIVE && !"APPLIED".equals(response.actionStatus)) {
            throw abortRun("La acción de misión no se ha aplicado: " + response.actionStatus);
        }
    }
```


### Validación del buscador


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/entorno/EnviromentChristmasRescue.java`, a partir de la línea 135.


```java
    public void searcherValidation(){
        
        if (this.runID != -1) {
            ResponseLAB response = api.executeAction(runID, ACTION_VALIDATE, super.agents.get(ROL_SANTA).agentID);
            if (response != null) {
                this.runStatus = response.runStatus;
            }
            if(this.runStatus == RunStatus.FAILED){
                try{
                    closeRun();
                }
                catch (Exception e){
                    Main.printGUI("[CHRISTMAS RESCUE][ERROR] " + e.getMessage());
                }
            }
            
        } else {
            Main.printGUI(this.envName + "[ERROR] No se pudo validar candidato: no hay una run iniciada.");
        }
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnviromentChristmasRescue.java`, a partir de la línea 143.


```java
    public synchronized void searcherValidation(){
        
        if (this.runID != -1) {
            ResponseLAB response = api.executeAction(runID, ACTION_VALIDATE, super.agents.get(ROL_SANTA).agentID);
            acceptMissionAction(response);
            if(this.runStatus == RunStatus.FAILED){
                try{
                    closeRun();
                }
                catch (Exception e){
                    Main.printConsole("[CHRISTMAS RESCUE][ERROR] " + e.getMessage());
                }
            }
            
        } else {
            Main.printConsole(this.envName + "[ERROR] No se pudo validar candidato: no hay una run iniciada.");
        }
    }
```


### Entrega


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/entorno/EnviromentChristmasRescue.java`, a partir de la línea 156.


```java
    public void deliverValidation() {
        
        if (this.runID != -1) {
            ResponseLAB response = api.executeAction(runID, ACTION_DELIVER, super.agents.get(ROL_SANTA).agentID);
            if (response != null) {
                this.runStatus = response.runStatus;
            }
        } else {
            Main.printGUI(this.envName + "[ERROR] No se pudo validar entrega final: no hay una run iniciada.");
        }
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/entorno/EnviromentChristmasRescue.java`, a partir de la línea 162.


```java
    public synchronized void deliverValidation() {
        
        if (this.runID != -1) {
            ResponseLAB response = api.executeAction(runID, ACTION_DELIVER, super.agents.get(ROL_SANTA).agentID);
            acceptMissionAction(response);
        } else {
            Main.printConsole(this.envName + "[ERROR] No se pudo validar entrega final: no hay una run iniciada.");
        }
    }
```


<a id="orden"></a>

## 20. Orden de lectura de energía en BHGrid

**Ahorro de tiempo: Sin ahorro directo por cambiar el orden de estas llamadas: se mantiene el número de llamadas Java. El ahorro de la consulta HTTP de energía procede de la caché y del descuento local de los apartados 6–7, y no se vuelve a contar aquí.**


**Funcionalidad.** Actualizar el campo `energy` del agente alrededor de un movimiento.


**Qué ocurría en `main`.** La lectura se hacía antes de mover. Eso no es incorrecto si se quiere conocer el saldo anterior, pero no representa el saldo posterior al paso.


**Por qué se cambió.** Con la actualización local del saldo dentro de `EnvironmentGrid.move`, leer después hace que el agente reciba la energía ya descontada.


**Cómo funciona ahora.**

1. Se conserva `direction = nextDirection`.
2. Primero se ejecuta `grid.move(direction)`.
3. Después se asigna `energy = grid.getEnergyLeft()`.
4. Se conserva la actualización de `last_move`.


**Efecto concreto.** Coherencia del saldo observado. El cambio de orden por sí solo no reduce el número de llamadas.


**Condiciones y matices.** El valor de la dirección y el algoritmo que la eligió no cambian. Las otras diferencias de impresión y `reportProgress` dentro del comportamiento pertenecen a la salida y están fuera de la optimización explicada.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/Behaviours/BHGrid.java`, a partir de la línea 207.


```java
    private void move(Direction nextDirection) {

        direction = nextDirection;
        ((AgentGrid) myAgent).energy = grid.getEnergyLeft();
        grid.move(direction);
        last_move = direction;
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/Behaviours/BHGrid.java`, a partir de la línea 208.


```java
    private void move(Direction nextDirection) {

        direction = nextDirection;
        grid.move(direction);
        ((AgentGrid) myAgent).energy = grid.getEnergyLeft();
        last_move = direction;
    }
```


<a id="recorrido"></a>

## 21. Un paso completo antes y después

**Ahorro de tiempo: ≈142,80 ms por paso habitual de rescate al evitar cinco consultas: de ≈265,31 a ≈122,51 ms/paso (≈53,8 % menos espera HTTP). Con las cuatro casillas vecinas conocidas, se evitan otros ≈40,08 ms: ahorro total ≈182,88 ms/paso y espera restante ≈82,43 ms (≈68,9 % menos). Son totales de los apartados anteriores, no ahorros adicionales; excluyen lecturas iniciales, verificaciones, cambios de misión y errores.**


### En main: siete peticiones por paso con movimiento

1. `BHGrid.action` llama a `checkStatus`: GET de estado.
2. Llama a `getPos`: percepción de posición.
3. Llama a `getTargetPos`: percepción del objetivo fijo o del objetivo de Rudolph.
4. Llama a `getBumpers`: percepción de obstáculos.
5. `BHGrid.move` llama a `getEnergyLeft`: percepción de energía.
6. `EnvironmentGrid.move` envía el POST de movimiento.
7. `EnvironmentGrid.move` llama a `getPos`: otra percepción de posición.


### En esta rama: dos peticiones habituales en una casilla nueva

1. `checkStatus` devuelve el control reciente; no hace GET en ese caso.
2. `getPos` devuelve la posición válida guardada.
3. `getTargetPos` devuelve el objetivo guardado.
4. `getBumpers` consulta los obstáculos si los vecinos no son todos conocidos: primera petición.
5. `move` envía el movimiento: segunda petición.
6. Tras confirmar `APPLIED`, actualiza posición y energía localmente.
7. `getEnergyLeft` devuelve el saldo actualizado y lo verifica si toca sincronizar.


| Situación | HTTP habitual durante el desplazamiento | Qué queda local |
| --- | ---: | --- |
| Main, paso normal | 7 | Elección de dirección y almacenamiento de lecturas. |
| Rama actual, casilla nueva y datos válidos | 2 | Estado reciente, posición, objetivo y saldo. |
| Rama actual, cuatro vecinos conocidos | 1 | Además, los bumpers. |
| Inicio, sincronización, cambio de objetivo o recuperación | Más consultas según el caso | Solo se reutilizan datos que el código considera válidos. |


No todos los pasos hacen exactamente dos peticiones: hacen falta lecturas iniciales, avances de misión, verificaciones y consultas de recuperación. El ahorro procede de que las mismas llamadas Java ya no siempre se convierten en HTTP. No se ha eliminado `getBumpers` ni se han eliminado las llamadas del comportamiento a los getters.


<a id="validacion"></a>

## 22. Pruebas, medidas y límites de la comparación

**Ahorro de tiempo: Las pruebas y la documentación no aportan ahorro en producción. La medición real posterior fue de 7,54 pasos/s; la muestra previa a las cachés mostraba 3,82 pasos/s. Son ejecuciones distintas, no una prueba aislada de cada cambio ni una comparación de velocidad contra la GUI de `main`. Las cifras anteriores estiman el coste de las consultas evitadas a partir del perfil, no un tiempo garantizado.**


### Pruebas añadidas

Estos archivos no existían en `main`. Son validación de la optimización, no código que acelere el bot en producción:

- [HttpCachingTest.java](../P3/comunicacion/test/entorno/HttpCachingTest.java): cachés, posición y saldo, sincronización por pasos y tiempo, alias del `Pair`, objetivo de misión, reinicios, acción cero, energía ilimitada, rechazos, respuestas perdidas, `STARTED`, registros antiguos o incorrectos, errores de lectura y estados terminales.
- [HttpIntegrationProbe.java](../P3/comunicacion/test/entorno/HttpIntegrationProbe.java): ejecuta los agentes en una plataforma JADE aislada.
- [http_integration.py](../P3/comunicacion/test/http_integration.py): servidor HTTP simulado e integración de termostato, Grid y rescate; incluye pérdida de la primera respuesta de movimiento y numeración desde cero.
- [run.sh](../P3/comunicacion/test/run.sh): compila y ejecuta las pruebas locales sin utilizar el laboratorio.


```sh
./P3/comunicacion/test/run.sh
python3 P3/comunicacion/test/http_integration.py
```


Se contrastaron 69.839 movimientos en 80 mapas con obstáculos y hasta tres objetivos frente al estado inmediatamente anterior a introducir las cachés. Las secuencias de direcciones, destinos y saldos coincidieron. Esa prueba comprueba conservación de la navegación; no pretende demostrar que el algoritmo encuentre siempre el camino mínimo.


### Qué se midió realmente

En una muestra de la ejecución anterior a las cachés, Searcher pasó 14,701 de 15 segundos esperando HTTP. La suma de medias de las siete operaciones fue 265,31 ms por paso, compatible con unos 3,77 pasos/s. Una prueba real posterior, con las optimizaciones, registró 227 pasos en 30,111 segundos: 7,54 pasos/s. La velocidad depende del terreno, la red y el servidor.

Estas medidas no son un benchmark directo entre la GUI de `main` y esta rama: la primera medición se tomó cuando ya se usaba la consola. **La comparación de código de este documento sí usa exclusivamente `main` como origen.** No se atribuye aquí a la caché una mejora de GUI que no se midió de forma aislada.


### Qué no se ha cambiado por estas optimizaciones

- El protocolo HTTP de movimiento sigue solicitando una casilla cardinal por acción.
- Los movimientos siguen siendo secuenciales.
- El código de `AgentSearcher` coincide con `main`.
- La elección greedy, Manhattan, seguimiento de paredes y giros no se sustituye.
- El mapa ya era disperso en `main`; no se ha transformado una matriz en un mapa como parte de esta comparación.
- No se ha cambiado `Pair.hashCode`.
- `StepCounter` mide; no es la razón de pasar de siete a dos peticiones.
- Los cambios de GUI, impresión, arranque en terminal y NetBeans no se contabilizan como ahorro de estas consultas.


### Supuestos que permiten el ahorro

El terreno de estos retos es estático; solo el buscador mueve al participante PRINCIPAL; el objetivo de Grid es fijo y el de rescate avanza mediante las acciones de misión de la aplicación; cada movimiento aplicado consume una unidad si la energía es finita. La inferencia local se basa en esos contratos, no en asumir que cualquier petición enviada tuvo éxito.


### Comprobación reproducible del código


```sh
git show main:P3/comunicacion/src/entorno/EnvironmentGrid.java
git diff main -- P3/comunicacion/src/entorno/EnvironmentGrid.java
git diff main -- P3/comunicacion/src/entorno/EnviromentChristmasRescue.java
git diff main -- P3/comunicacion/src/api/ConexAPI.java
git diff main -- P3/comunicacion/src/api/ResponseLAB.java
```


Un diff sin filtrar también muestra renombres de impresión y contexto de salida. No todos sus renglones son optimizaciones. En este documento se conserva el código de los métodos completos para poder verificarlo, pero cada explicación identifica el motivo real del cambio.


<a id="anexo-http"></a>

## Anexo A. Los ocho métodos HTTP: original y nuevo completos

**Ahorro de tiempo: no cuantificado por método. Los ocho cambios reutilizan el mismo cliente del apartado 2; no son ocho ahorros medidos adicionales.**


En los ocho pares siguientes, la modificación de rendimiento común es retirar la creación local de `HttpClient` y enviar mediante `HTTP_CLIENT`. Las diferencias de `printGUI`/`printConsole` son de salida y no forman parte del ahorro. Se muestran completos para especificar todas las ubicaciones afectadas, no solo un ejemplo representativo.


### A.1. `getChallenges`

**Ahorro de tiempo: No cuantificado. Afecta a la consulta de challenges, no a cada movimiento; es la reutilización del cliente del apartado 2.**

Lista los challenges disponibles; realiza GET de descubrimiento.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 33.


```java
    public ArrayList<Pair<Integer, String>> getChallenges(){
        
        HttpClient http = HttpClient.newHttpClient();

        HttpRequest discovery = HttpRequest.newBuilder()
                .uri(URI.create(this.api + "/challenges"))
                .header("Authorization", "Bearer " + this.token)
                .GET()
                .build();
        
        try{
            HttpResponse<String> responseHTTP = http.send(discovery, HttpResponse.BodyHandlers.ofString());
            
            // Comprobar que la respuesta HTTP es válida
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printGUI("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();
            JsonObject json = JsonParser.parseString(responseString).getAsJsonObject();
            JsonArray challengesArray = json.getAsJsonArray("challenges");

            ArrayList<Pair<Integer, String>> listaParejas = new ArrayList<>();

            for (JsonElement elem : challengesArray) {
                JsonObject obj = elem.getAsJsonObject();
                int id = obj.get("id").getAsInt();
                String name = obj.get("name").getAsString();

                listaParejas.add(new Pair<>(id, name));
            }

            return listaParejas;
        }
        catch (Exception e){
            Main.printGUI("[API][ERROR] No se pudieron obtener los retos: " + e.getMessage());
            return null;
        }
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 35.


```java
    public ArrayList<Pair<Integer, String>> getChallenges(){
        
        HttpRequest discovery = HttpRequest.newBuilder()
                .uri(URI.create(this.api + "/challenges"))
                .header("Authorization", "Bearer " + this.token)
                .GET()
                .build();
        
        try{
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(discovery, HttpResponse.BodyHandlers.ofString());
            
            // Comprobar que la respuesta HTTP es válida
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printConsole("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();
            JsonObject json = JsonParser.parseString(responseString).getAsJsonObject();
            JsonArray challengesArray = json.getAsJsonArray("challenges");

            ArrayList<Pair<Integer, String>> listaParejas = new ArrayList<>();

            for (JsonElement elem : challengesArray) {
                JsonObject obj = elem.getAsJsonObject();
                int id = obj.get("id").getAsInt();
                String name = obj.get("name").getAsString();

                listaParejas.add(new Pair<>(id, name));
            }

            return listaParejas;
        }
        catch (Exception e){
            Main.printConsole("[API][ERROR] No se pudieron obtener los retos: " + e.getMessage());
            return null;
        }
    }
```


### A.2. `getStatus`

**Ahorro de tiempo: No cuantificado para reutilizar el cliente. Los ≈4,31 ms/paso del apartado 4 proceden de evitar la llamada completa, no de este cambio de transporte; no se suman aquí.**

Consulta el control de una run por GET. La caché está en el entorno Grid, no en este método HTTP.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 77.


```java
    public ResponseLAB getStatus(int runID){
        
        HttpClient http = HttpClient.newHttpClient();

        HttpRequest statusRequest = HttpRequest.newBuilder()
                .uri(URI.create(this.api + "/runs/" + String.valueOf(runID)))
                .header("Authorization", "Bearer " + this.token)
                .GET()
                .build();
        
        try{
            HttpResponse<String> responseHTTP = http.send(statusRequest, HttpResponse.BodyHandlers.ofString());
        
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printGUI("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            return new ResponseLAB(responseString);
        }
        catch (Exception e){
            Main.printGUI("[API][ERROR] No se pudo obtener el estado de la run: " + e.getMessage());
            return null;
        }
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 77.


```java
    public ResponseLAB getStatus(int runID){
        
        HttpRequest statusRequest = HttpRequest.newBuilder()
                .uri(URI.create(this.api + "/runs/" + String.valueOf(runID)))
                .header("Authorization", "Bearer " + this.token)
                .GET()
                .build();
        
        try{
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(statusRequest, HttpResponse.BodyHandlers.ofString());
        
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printConsole("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            return new ResponseLAB(responseString);
        }
        catch (Exception e){
            Main.printConsole("[API][ERROR] No se pudo obtener el estado de la run: " + e.getMessage());
            return null;
        }
    }
```


### A.3. `startChallenge`

**Ahorro de tiempo: No cuantificado. Afecta al inicio de la partida; no hay una reducción medida del tiempo por paso.**

Envía el POST de creación de run y obtiene los participantes. No se han suprimido esas operaciones iniciales.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 108.


```java
    public ResponseLAB startChallenge(int challengeId){
        
        HttpClient http = HttpClient.newHttpClient();
        String body = "{\"challengeId\":" + challengeId + "}";

        HttpRequest start = HttpRequest.newBuilder()
                .uri(URI.create(this.api + "/runs"))
                .header("Authorization", "Bearer " + this.token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        
        try{
            HttpResponse<String> responseHTTP = http.send(start, HttpResponse.BodyHandlers.ofString());
            
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printGUI("[API][ERROR] " + e.getMessage());
                return null;
            }
            
            ResponseLAB agents = getAgentInfo(challengeId);
            
            String responseString = responseHTTP.body();
            ResponseLAB response = new ResponseLAB(responseString);
            
            if (agents != null) {
                response.agents = agents.agents;
            }
            
            return response;
        }
        catch (Exception e){
            Main.printGUI("[API][ERROR] No se pudo iniciar el reto " + challengeId + ": " + e.getMessage());
            return null;
        }
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 106.


```java
    public ResponseLAB startChallenge(int challengeId){
        
        String body = "{\"challengeId\":" + challengeId + "}";

        HttpRequest start = HttpRequest.newBuilder()
                .uri(URI.create(this.api + "/runs"))
                .header("Authorization", "Bearer " + this.token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        
        try{
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(start, HttpResponse.BodyHandlers.ofString());
            
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printConsole("[API][ERROR] " + e.getMessage());
                return null;
            }
            
            ResponseLAB agents = getAgentInfo(challengeId);
            
            String responseString = responseHTTP.body();
            ResponseLAB response = new ResponseLAB(responseString);
            
            if (agents != null) {
                response.agents = agents.agents;
            }
            
            return response;
        }
        catch (Exception e){
            Main.printConsole("[API][ERROR] No se pudo iniciar el reto " + challengeId + ": " + e.getMessage());
            return null;
        }
    }
```


### A.4. `getSensor`

**Ahorro de tiempo: No cuantificado para reutilizar el cliente. Los ahorros de posición, energía, objetivo y bumpers se cuentan al evitar invocar este método en los apartados respectivos; no se vuelven a sumar aquí.**

Lee una percepción por POST, con participante explícito cuando se proporciona.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 148.


```java
    public ResponseLAB getSensor(int runID, String sensorId, int... agentId){
        
        HttpClient http = HttpClient.newHttpClient();

        String urlString = this.api + "/runs/" + String.valueOf(runID);
        
        if(agentId.length == 1){
            urlString += "/agents/";
            urlString += String.valueOf(agentId[0]);
        }
        
        urlString += "/perceptions/";
        urlString += sensorId;
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(urlString))
                .header("Authorization", "Bearer " + this.token)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        
        try{
            HttpResponse<String> responseHTTP = http.send(request, HttpResponse.BodyHandlers.ofString());
            
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printGUI("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            return new ResponseLAB(responseString);
        }
        catch (Exception e){
            Main.printGUI("[API][ERROR] No se pudo leer el sensor " + sensorId + ": " + e.getMessage());
            return null;
        }
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 145.


```java
    public ResponseLAB getSensor(int runID, String sensorId, int... agentId){
        
        String urlString = this.api + "/runs/" + String.valueOf(runID);
        
        if(agentId.length == 1){
            urlString += "/agents/";
            urlString += String.valueOf(agentId[0]);
        }
        
        urlString += "/perceptions/";
        urlString += sensorId;
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(urlString))
                .header("Authorization", "Bearer " + this.token)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        
        try{
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printConsole("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            return new ResponseLAB(responseString);
        }
        catch (Exception e){
            Main.printConsole("[API][ERROR] No se pudo leer el sensor " + sensorId + ": " + e.getMessage());
            return null;
        }
    }
```


### A.5. `executeAction`

**Ahorro de tiempo: No cuantificado para reutilizar el cliente. La petición de movimiento sigue siendo necesaria y sus ≈82,43 ms medios no desaparecen.**

Envía acciones normales como los movimientos cardinales.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 189.


```java
    public ResponseLAB executeAction(int runID, String actionCode, int... agentId){
        
        HttpClient http = HttpClient.newHttpClient();
        
        String urlString = this.api + "/runs/" + String.valueOf(runID);
        
        if(agentId.length == 1){
            urlString += "/agents/";
            urlString += String.valueOf(agentId[0]);
        }
        
        JsonObject body = new JsonObject();
        body.addProperty("actionCode", actionCode);
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(urlString + "/actions"))
                .header("Authorization", "Bearer " + this.token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        
        try{
            HttpResponse<String> responseHTTP = http.send(request, HttpResponse.BodyHandlers.ofString());
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printGUI("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            return new ResponseLAB(responseString);
        }
        catch (Exception e){
            Main.printGUI("[API][ERROR] No se pudo ejecutar la acción " + actionCode + ": " + e.getMessage());
            return null;
        }
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 184.


```java
    public ResponseLAB executeAction(int runID, String actionCode, int... agentId){
        
        
        String urlString = this.api + "/runs/" + String.valueOf(runID);
        
        if(agentId.length == 1){
            urlString += "/agents/";
            urlString += String.valueOf(agentId[0]);
        }
        
        JsonObject body = new JsonObject();
        body.addProperty("actionCode", actionCode);
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(urlString + "/actions"))
                .header("Authorization", "Bearer " + this.token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        
        try{
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printConsole("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            return new ResponseLAB(responseString);
        }
        catch (Exception e){
            Main.printConsole("[API][ERROR] No se pudo ejecutar la acción " + actionCode + ": " + e.getMessage());
            return null;
        }
    }
```


### A.6. `executeAction` — sobrecarga con request

**Ahorro de tiempo: No cuantificado. Comparte cliente para las acciones de misión, que no ocurren en cada paso; no hay una medida separada.**

Envía acciones con request de misión, como FIRST o CONFIRM.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 230.


```java
    public ResponseLAB executeAction(int runID, int agentId, String actionCode, String kind, int... objectiveID){
        
        HttpClient http = HttpClient.newHttpClient();

        JsonObject body = new JsonObject();
        body.addProperty("actionCode", actionCode);
        
        
        if((kind != null && !kind.isEmpty())){
            
            JsonObject requestObject = new JsonObject();
            
            requestObject.addProperty("kind", kind);
            
            if(objectiveID.length == 1){
                requestObject.addProperty("objectiveId", objectiveID[0]);
            }
            
            body.add("request", requestObject);
        }
        
        

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(this.api + "/runs/" + String.valueOf(runID) + "/agents/" + String.valueOf(agentId) + "/actions"))
                .header("Authorization", "Bearer " + this.token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        
        try{
            HttpResponse<String> responseHTTP = http.send(request, HttpResponse.BodyHandlers.ofString());
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printGUI("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            return new ResponseLAB(responseString);
        }
        catch (Exception e){
            Main.printGUI("[API][ERROR] No se pudo ejecutar la acción " + actionCode + ": " + e.getMessage());
            return null;
        }
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 224.


```java
    public ResponseLAB executeAction(int runID, int agentId, String actionCode, String kind, int... objectiveID){
        

        JsonObject body = new JsonObject();
        body.addProperty("actionCode", actionCode);
        
        
        if((kind != null && !kind.isEmpty())){
            
            JsonObject requestObject = new JsonObject();
            
            requestObject.addProperty("kind", kind);
            
            if(objectiveID.length == 1){
                requestObject.addProperty("objectiveId", objectiveID[0]);
            }
            
            body.add("request", requestObject);
        }
        
        

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(this.api + "/runs/" + String.valueOf(runID) + "/agents/" + String.valueOf(agentId) + "/actions"))
                .header("Authorization", "Bearer " + this.token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        
        try{
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printConsole("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            return new ResponseLAB(responseString);
        }
        catch (Exception e){
            Main.printConsole("[API][ERROR] No se pudo ejecutar la acción " + actionCode + ": " + e.getMessage());
            return null;
        }
    }
```


### A.7. `closeChallenge`

**Ahorro de tiempo: No cuantificado. Afecta al cierre de la partida, no a la velocidad habitual de desplazamiento.**

Solicita cerrar una run por POST.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 281.


```java
    public ResponseLAB closeChallenge(int runID){
        
        HttpClient http = HttpClient.newHttpClient();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(this.api + "/runs/" + String.valueOf(runID)+ "/close"))
                .header("Authorization", "Bearer " + this.token)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        
        try{
            HttpResponse<String> responseHTTP = http.send(request, HttpResponse.BodyHandlers.ofString());
            
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printGUI("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            return new ResponseLAB(responseString);
        }
        catch (Exception e){
            Main.printGUI("[API][ERROR] No se pudo cerrar la run " + runID + ": " + e.getMessage());
            return null;
        }
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 274.


```java
    public ResponseLAB closeChallenge(int runID){
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(this.api + "/runs/" + String.valueOf(runID)+ "/close"))
                .header("Authorization", "Bearer " + this.token)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        
        try{
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printConsole("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            return new ResponseLAB(responseString);
        }
        catch (Exception e){
            Main.printConsole("[API][ERROR] No se pudo cerrar la run " + runID + ": " + e.getMessage());
            return null;
        }
    }
```


### A.8. `getAgentInfo`

**Ahorro de tiempo: No cuantificado. Afecta a la lectura de información del agente, no a cada paso de exploración.**

Consulta la configuración y capacidades de los participantes del challenge.


### Código original de `main`


Procedencia: `main:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 321.


```java
    public ResponseLAB getAgentInfo(int challengeID){
        
        HttpClient http = HttpClient.newHttpClient();

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(this.api + "/challenges/" + String.valueOf(challengeID)))
            .header("Authorization", "Bearer " + this.token)
            .GET()
            .build();
        
        try{
            HttpResponse<String> responseHTTP = http.send(request, HttpResponse.BodyHandlers.ofString());
            
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printGUI("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            ResponseLAB response = new ResponseLAB();
            response.updateAgents(responseString);
            
            return response;
        }
        catch (Exception e){
            Main.printGUI("[API][ERROR] No se pudo obtener la información de la run " + challengeID + ": " + e.getMessage());
            return null;
        }
    }
```


### Código nuevo de esta rama


Procedencia: `sin_gui:P3/comunicacion/src/api/ConexAPI.java`, a partir de la línea 340.


```java
    public ResponseLAB getAgentInfo(int challengeID){
        
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(this.api + "/challenges/" + String.valueOf(challengeID)))
            .header("Authorization", "Bearer " + this.token)
            .GET()
            .build();
        
        try{
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printConsole("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            ResponseLAB response = new ResponseLAB();
            response.updateAgents(responseString);
            
            return response;
        }
        catch (Exception e){
            Main.printConsole("[API][ERROR] No se pudo obtener la información de la run " + challengeID + ": " + e.getMessage());
            return null;
        }
    }
```

