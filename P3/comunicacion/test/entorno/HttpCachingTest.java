package entorno;

import Agents.AgentGrid;
import Behaviours.BHGrid;
import api.AgentResponse;
import api.ConexAPI;
import api.ResponseLAB;
import common.CellType;
import common.Direction;
import common.Pair;
import common.RunStatus;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Pruebas sin servidor JADE ni acceso al laboratorio. */
public class HttpCachingTest {
    static class FakeAPI extends ConexAPI {
        final Map<String, Integer> calls = new HashMap<>();
        final List<String> moves = new ArrayList<>();
        int x = 1, y = 1, energy = 60000, actionId = -1, objective = 1;
        int width = 30000, height = 30000;
        boolean unlimited, reject, loseApplied, loseUnapplied, wrongInput, terminal;
        boolean pending, wrongRun, timed;
        int missingPosition;
        String mode = "FINITE";
        RunStatus status = RunStatus.ACTIVE;
        ResponseLAB last;
        boolean[][] walls;
        int targetX = 20000, targetY = 1;

        void call(String key) {
            calls.merge(key, 1, Integer::sum);
            if (timed) {
                double millis = switch (key) {
                    case "status" -> 4.31;
                    case "grid.position" -> count(key) % 2 == 0 ? 27.75 : 33.85;
                    case "grid.rescue.objective" -> 30.74;
                    case "grid.bumpers" -> 40.08;
                    case "move" -> 82.43;
                    case "grid.energy" -> 46.16;
                    default -> 0;
                };
                try { Thread.sleep((long) (millis * 1_000_000) / 1_000_000,
                        (int) ((long) (millis * 1_000_000) % 1_000_000)); }
                catch (InterruptedException e) { throw new RuntimeException(e); }
            }
        }
        int count(String key) { return calls.getOrDefault(key, 0); }
        ResponseLAB response() {
            ResponseLAB response = new ResponseLAB();
            response.runId = wrongRun ? 999 : 42;
            response.runStatus = status;
            return response;
        }
        boolean wall(int x, int y) {
            return x < 0 || y < 0 || x >= width || y >= height
                    || (walls != null && walls[y][x]);
        }
        @Override public ResponseLAB getStatus(int id) { call("status"); return response(); }
        @Override public ResponseLAB closeChallenge(int id) {
            call("close"); status = RunStatus.INTERRUPTED; wrongRun = false; return response();
        }
        @Override public ResponseLAB getSensor(int id, String code, int... agentId) {
            call(code);
            if (code.equals("grid.position") && missingPosition-- > 0) return null;
            ResponseLAB response = response();
            switch (code) {
                case "grid.position": response.value.put("x", "" + x); response.value.put("y", "" + y); break;
                case "grid.target": response.value.put("x", "" + targetX); response.value.put("y", "" + targetY); break;
                case "grid.rescue.objective":
                    response.value.put("kind", objective == 1 ? "REINDEER" : "CABIN");
                    response.value.put("id", "" + objective);
                    response.value.put("x", "" + targetX); response.value.put("y", "" + targetY); break;
                case "grid.energy":
                    response.value.put("mode", unlimited ? "UNLIMITED" : mode);
                    response.value.put("remaining", "" + energy); break;
                case "grid.bumpers":
                    response.value.put("north", "" + wall(x, y - 1));
                    response.value.put("south", "" + wall(x, y + 1));
                    response.value.put("east", "" + wall(x + 1, y));
                    response.value.put("west", "" + wall(x - 1, y)); break;
                default: throw new AssertionError(code);
            }
            return response;
        }
        @Override public ResponseLAB executeAction(int id, String code, int... agentId) {
            call("move");
            if (loseUnapplied) { loseUnapplied = false; return null; }
            int nx = x, ny = y;
            switch (code) {
                case "grid.move.north": ny--; break;
                case "grid.move.south": ny++; break;
                case "grid.move.east": nx++; break;
                case "grid.move.west": nx--; break;
                default: throw new AssertionError(code);
            }
            if (!reject) {
                check(!wall(nx, ny), "colisión en " + nx + "," + ny);
                x = nx; y = ny; energy--; moves.add(code);
            }
            if (terminal) status = RunStatus.FAILED;
            last = new ResponseLAB("{\"actionId\":" + (++actionId)
                    + ",\"actionStatus\":\"" + (reject ? "REJECTED" : "APPLIED")
                    + "\",\"input\":{\"actionCode\":\"" + (wrongInput ? "grid.move.west" : code)
                    + "\"},\"control\":{\"runId\":42,\"runStatus\":\"" + status + "\"}}");
            if (loseApplied) { loseApplied = false; return null; }
            if (pending) {
                pending = false; ResponseLAB started = response();
                started.actionId = actionId; started.actionStatus = "STARTED"; return started;
            }
            return last;
        }
        @Override public ResponseLAB executeAction(int id, int agentId, String code, String kind, int... ids) {
            call("mission");
            if ("CONFIRM".equals(kind)) { objective++; targetX += 2; }
            ResponseLAB response = response(); response.actionStatus = "APPLIED"; return response;
        }
        @Override public ResponseLAB getLastActionResult(int id, int agentId) { call("last"); return last; }
        @Override public ResponseLAB getActionResult(int id, int agentId, int actionId) { call("result"); return last; }
    }

    static void configure(EnvironmentGrid env, FakeAPI api) {
        env.api = api; env.runID = 42; env.challengeID = 22; env.runStatus = RunStatus.ACTIVE;
        AgentResponse principal = new AgentResponse("PRINCIPAL"); principal.agentID = 1;
        principal.sensorCodes.addAll(List.of("grid.position", "grid.target", "grid.bumpers", "grid.energy"));
        principal.actionCodes.addAll(List.of("grid.move.north", "grid.move.east", "grid.move.south", "grid.move.west"));
        env.agents.put("PRINCIPAL", principal);
        AgentResponse rudolph = new AgentResponse("RUDOLPH"); rudolph.agentID = 2;
        rudolph.sensorCodes.add("grid.rescue.objective"); rudolph.actionCodes.add("grid.rescue.next-objective");
        env.agents.put("RUDOLPH", rudolph);
        env.getActionsAndSensors();
    }
    static EnvironmentGrid grid(FakeAPI api) {
        EnvironmentGrid env = new EnvironmentGrid(); configure(env, api); return env;
    }
    static BHGrid behaviour(EnvironmentGrid env) {
        AgentGrid agent = new AgentGrid(); agent.environment = env;
        BHGrid behaviour = new BHGrid(); behaviour.setAgent(agent); return behaviour;
    }
    static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
    static void eq(int expected, int actual, String message) { check(expected == actual, message + ": " + actual + " != " + expected); }
    static void expire(EnvironmentGrid env, String field) throws Exception {
        Field f = EnvironmentGrid.class.getDeclaredField(field); f.setAccessible(true);
        f.setLong(env, System.nanoTime() - 11_000_000_000L);
    }
    static void expectAbort(Runnable action) {
        try { action.run(); throw new AssertionError("Se esperaba detener la partida"); }
        catch (IllegalStateException expected) { }
    }

    static void firstActionZero() {
        FakeAPI api = new FakeAPI(); EnvironmentGrid env = grid(api);
        env.getPos(); env.getEnergyLeft(); env.move(Direction.EAST);
        eq(0, api.actionId, "la primera acción del servidor tiene ID cero");
        eq(0, api.count("last"), "el ID cero no necesita recuperación");
        check(env.runStatus == RunStatus.ACTIVE, "Grid debe arrancar con acción cero");
        check(env.toString().contains("Pasos: 1 |"), "primer paso confirmado");
        eq(api.energy, env.getEnergyLeft(), "saldo del primer movimiento");
        env.resetEnvironment(); api.actionId = -1; env.getPos(); env.getEnergyLeft();
        env.move(Direction.EAST);
        eq(0, api.actionId, "los IDs vuelven a cero en otra partida");
        check(env.toString().contains("Pasos: 1 |"), "primer paso después de reiniciar");
        FakeAPI pending = new FakeAPI(); pending.pending = true;
        EnvironmentGrid waiting = grid(pending); waiting.getPos(); waiting.move(Direction.EAST);
        eq(0, pending.actionId, "STARTED también puede tener ID cero");
        eq(1, pending.count("result"), "recuperar la acción cero por ID");
        eq(1, pending.count("move"), "no repetir la acción cero");
    }

    static void normalPath() throws Exception {
        FakeAPI api = new FakeAPI(); EnvironmentGrid env = grid(api); BHGrid bh = behaviour(env);
        Pair<Integer, Integer> reference = env.getPos(); env.getEnergyLeft();
        for (int i = 0; i < 250; i++) {
            bh.action(); check(env.runStatus == RunStatus.ACTIVE, "estado");
            eq(api.x + 1, reference.getSecond(), "posición calculada");
            eq(api.energy, env.getEnergyLeft(), "saldo calculado");
            check(env.getPos() == reference, "Debe conservarse el objeto de posición");
        }
        eq(250, api.moves.size(), "pasos"); eq(3, api.count("grid.position"), "verificación periódica de posición");
        eq(3, api.count("grid.energy"), "verificación periódica de energía");
        eq(1, api.count("grid.target"), "objetivo fijo");
        eq(0, api.count("status"), "control reutilizado");
        check(env.toString().contains("Pasos: 250 |"), "contador");
        expire(env, "positionSyncedAt"); expire(env, "energySyncedAt");
        env.getPos(); env.getEnergyLeft(); eq(4, api.count("grid.position"), "posición por tiempo"); eq(4, api.count("grid.energy"), "energía por tiempo");
        expire(env, "lastControlAt"); api.status = RunStatus.EXPIRED;
        check(env.checkStatus() == RunStatus.EXPIRED, "estado tras pausa");
        int before = api.count("move"); env.move(Direction.EAST); eq(before, api.count("move"), "no mover partida cerrada");
    }
    static void terrainCache() {
        FakeAPI api = new FakeAPI(); EnvironmentGrid env = grid(api); env.getPos(); env.getBumpers();
        for (Direction direction : List.of(Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH)) {
            env.move(direction); env.getBumpers();
        }
        int reads = api.count("grid.bumpers");
        Map<Direction, CellType> cached = env.getBumpers();
        eq(reads, api.count("grid.bumpers"), "obstáculos de casilla conocida");
        check(cached.size() == 4 && cached.values().stream().allMatch(t -> t == CellType.FREE), "bumpers completos");
    }
    static void missionAndReset() {
        FakeAPI api = new FakeAPI(); EnviromentChristmasRescue env = new EnviromentChristmasRescue(); configure(env, api);
        env.getFirstObjective(); env.getCurrentObjective(); env.getTargetPos(); env.getTargetPos();
        eq(1, api.count("grid.rescue.objective"), "objetivo por tramo");
        env.getPos(); env.getEnergyLeft(); env.move(Direction.EAST);
        env.confirmRescue(1); check(env.getCurrentObjective().kind.equals("CABIN"), "objetivo nuevo");
        env.getTargetPos(); eq(2, api.count("grid.rescue.objective"), "invalidar tras CONFIRM");
        check(env.toString().contains("Pasos: 1 |"), "conservar contador entre objetivos");
        env.resetEnvironment(); check(env.toString().contains("Pasos: 0 |"), "reiniciar contador");
        env.getPos(); env.getEnergyLeft(); env.getCurrentObjective(); eq(3, api.count("grid.rescue.objective"), "invalidar nueva partida");
    }
    static void recovery() {
        FakeAPI api = new FakeAPI(); EnvironmentGrid env = grid(api); env.getPos(); env.getEnergyLeft();
        api.loseApplied = true; env.move(Direction.EAST);
        eq(1, api.count("move"), "no repetir respuesta perdida"); eq(1, api.count("last"), "recuperar último resultado");
        eq(api.x + 1, env.getPos().getSecond(), "recuperar posición"); eq(api.energy, env.getEnergyLeft(), "recuperar saldo");
        check(env.toString().contains("Pasos: 1 |"), "no contar dos veces");
        api.pending = true; env.move(Direction.EAST); eq(1, api.count("result"), "consultar STARTED por ID");
        api.reject = true; env.move(Direction.EAST); eq(api.x + 1, env.getPos().getSecond(), "rechazo sin desplazamiento");
        eq(api.energy, env.getEnergyLeft(), "rechazo sin consumo"); check(env.toString().contains("Pasos: 2 |"), "rechazo no suma paso");
        api.reject = false; api.loseUnapplied = true; expectAbort(() -> env.move(Direction.EAST));
        eq(4, api.count("move"), "no reenviar acción sin confirmar");
        check(env.runStatus == RunStatus.INTERRUPTED, "abortar si /last es antiguo");
        FakeAPI other = new FakeAPI(); EnvironmentGrid invalid = grid(other); invalid.getPos(); other.loseApplied = true; other.wrongInput = true;
        expectAbort(() -> invalid.move(Direction.EAST)); eq(1, other.count("move"), "rechazar input de otra acción");
    }
    static void readingsAndTerminal() {
        FakeAPI api = new FakeAPI(); api.missingPosition = 1; EnvironmentGrid env = grid(api); env.getPos();
        eq(2, api.count("grid.position"), "reintento de lectura"); eq(1, api.count("status"), "sincronizar lectura fallida");
        env.getEnergyLeft(); api.terminal = true; env.move(Direction.EAST);
        int reads = api.count("grid.energy"); env.getEnergyLeft(); eq(reads, api.count("grid.energy"), "no percibir tras fallo terminal");
        check(env.runStatus == RunStatus.FAILED, "conservar fallo terminal");
        FakeAPI infinite = new FakeAPI(); infinite.unlimited = true; EnvironmentGrid unlimited = grid(infinite); unlimited.getPos(); unlimited.getEnergyLeft();
        for (int i = 0; i < 150; i++) { unlimited.move(Direction.EAST); unlimited.getEnergyLeft(); }
        eq(1, infinite.count("grid.energy"), "energía ilimitada");
        FakeAPI malformed = new FakeAPI(); malformed.mode = "INVALID"; EnvironmentGrid invalid = grid(malformed);
        expectAbort(invalid::getEnergyLeft); eq(1, malformed.count("close"), "invalidar lectura mal formada");
        FakeAPI foreign = new FakeAPI(); foreign.wrongRun = true; EnvironmentGrid wrong = grid(foreign);
        expectAbort(wrong::getPos); eq(0, foreign.count("move"), "no mover con datos de otra partida");
    }

    static void tracePaths(PrintStream output) {
        for (int seed = 0; seed < 80; seed++) {
            int n = 30;
            FakeAPI api = new FakeAPI(); api.width = n; api.height = n;
            api.walls = new boolean[n][n]; Random random = new Random(seed);
            for (int row = 0; row < n; row++) for (int col = 0; col < n; col++)
                api.walls[row][col] = row == 0 || col == 0 || row == n - 1 || col == n - 1 || random.nextDouble() < .22;
            int[][] goals = {{n - 2, n - 2}, {1, n - 2}, {n - 2, 1}};
            api.walls[1][1] = false;
            for (int[] goal : goals) api.walls[goal[1]][goal[0]] = false;
            api.targetX = goals[0][0]; api.targetY = goals[0][1];
            EnviromentChristmasRescue env = new EnviromentChristmasRescue(); configure(env, api);
            env.getEnergyLeft(); BHGrid bh = behaviour(env); int completed = 0;
            for (int goal = 0; goal < goals.length; goal++) {
                if (goal != 0) {
                    api.targetX = goals[goal][0] - 2; api.targetY = goals[goal][1];
                    env.confirmRescue(goal); bh.reset();
                }
                for (int i = 0; i < 2500 && (api.x != api.targetX || api.y != api.targetY); i++) bh.action();
                if (api.x != api.targetX || api.y != api.targetY) break;
                completed++;
            }
            check(env.getEnergyLeft() == api.energy, "saldo en mapa " + seed);
            output.println(seed + "|" + completed + "|" + api.x + "," + api.y + "|" + api.energy + "|" + String.join(",", api.moves));
        }
    }

    public static void main(String[] args) throws Exception {
        PrintStream output = System.out;
        System.setOut(new PrintStream(OutputStream.nullOutputStream()));
        if (args.length > 0 && args[0].equals("--trace")) {
            tracePaths(output); return;
        }
        if (args.length > 0 && args[0].equals("--benchmark")) {
            FakeAPI api = new FakeAPI(); api.timed = true;
            EnviromentChristmasRescue env = new EnviromentChristmasRescue(); configure(env, api);
            env.getPos(); env.getCurrentObjective(); env.getEnergyLeft();
            BHGrid bh = behaviour(env); int before = api.calls.values().stream().mapToInt(Integer::intValue).sum();
            long start = System.nanoTime();
            for (int i = 0; i < 20; i++) bh.action();
            long elapsed = System.nanoTime() - start;
            output.printf(java.util.Locale.ROOT, "20 pasos: %.3f s; %.2f pasos/s; %d consultas\n", elapsed / 1e9,
                    20 / (elapsed / 1e9), api.calls.values().stream().mapToInt(Integer::intValue).sum() - before);
            return;
        }
        firstActionZero(); normalPath(); terrainCache(); missionAndReset(); recovery(); readingsAndTerminal();
        System.setOut(output);
        output.println("PASS: primera acción con ID cero, reinicio de IDs y recuperación de STARTED cero.");
        output.println("PASS: trayectoria recta, saldo, cachés, sincronización por pasos/tiempo, alias de posición y contador.");
        output.println("PASS: cambio de objetivo, nueva partida, terreno conocido y energía ilimitada.");
        output.println("PASS: respuesta perdida, STARTED, REJECTED, resultado antiguo/incorrecto, lecturas fallidas y estados terminales.");
    }
}
