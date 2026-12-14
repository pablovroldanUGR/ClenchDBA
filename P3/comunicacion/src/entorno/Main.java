package entorno;

import Agents.*;
import UI.GUI;
import common.CellType;
import common.Pair;
import common.RunStatus;
import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentContainer;
import jade.wrapper.AgentController;
import java.util.ArrayList;
import java.util.Map;

public class Main {
    public static final int MAP_COL = 60;
    public static final int MAP_ROWS = 60;
    
    public static final String SEARCHER_ID = "Searcher";
    public static final String SANTA_ID = "Santa";
    public static final String RUDOLPH_ID = "Rudolph";
    public static final String ELF_ID = "Elf";
    
    private static Environment environment;
    private static GUI gui;
            
    public static RunStatus checkRunStatus(){
        try{
            return environment.checkStatus();
        }
        catch (Exception e){
            Main.printGUI("[MAIN][ERROR] No se pudo consultar el estado de la run: " + e.getMessage());
        }
        
        return RunStatus.UNINITALIZED;
    }
    
    public static RunStatus getRunStatus(){
        if(environment != null){
            return environment.getStatus();
        }
        
        return RunStatus.UNINITALIZED;
    }
    
    public static void printGUI(String text){
        // [TEMP-LOG-LOCATION] Quitar este prefijo cuando el usuario lo solicite.
        StackTraceElement[] stack = Thread.currentThread().getStackTrace();
        StackTraceElement caller = null;
        for (StackTraceElement frame : stack) {
            if (!frame.getClassName().equals(Thread.class.getName())
                    && !(frame.getClassName().equals(Main.class.getName())
                    && frame.getMethodName().equals("printGUI"))) {
                caller = frame;
                break;
            }
        }
        String location = caller == null ? "[ubicación desconocida] "
                : "[" + caller.getFileName() + ":" + caller.getLineNumber() + "] ";
        String message = location + text;
        if(gui != null){
            gui.printText(message);
        } else {
            System.out.println(message);
        }
    }

    public static void startChallenge(int challengeID){
        if (getRunStatus() == RunStatus.ACTIVE) {
            Main.printGUI("[MAIN][WARN] Ya hay una run activa; no se inició otra.");
            return;
        }

        Main.printGUI("[MAIN][RUN] Iniciando reto " + challengeID);
        String name = challengeID==1? "termostato" : "grid";
        boolean runStarted = false;

        try{
            Runtime rt = Runtime.instance();
            Profile profile = new ProfileImpl();
            profile.setParameter(Profile.MAIN_HOST, "localhost");
            profile.setParameter(Profile.CONTAINER_NAME, name);

            AgentContainer agentContainer = rt.createAgentContainer(profile);

            // JADE devuelve null si no consigue unirse a la plataforma.
            // Lo comprobamos antes de abrir una partida en el laboratorio.
            if (agentContainer == null) {
                throw new IllegalStateException(
                        "No se pudo conectar con JADE en localhost. "
                        + "Arranca primero el servidor con ejecutar_servidor.sh.");
            }

            if(challengeID == 1){
                environment = Environment.getInstance("Thermo");  
                environment.setChallenge(challengeID);
                environment.startChallenge();
                runStarted = environment.getStatus() == RunStatus.ACTIVE;
                if (!runStarted || checkRunStatus() != RunStatus.ACTIVE) {
                    throw new IllegalStateException("No se pudo confirmar una run activa.");
                }
                
                AgentController thermostatAgent = agentContainer.createNewAgent
                ("Thermostat", AgentTemp.class.getName(), new Object[]{});

                thermostatAgent.start();                
            }
            else if(challengeID > 1 && challengeID < 20){
                environment = Environment.getInstance("Grid"); 
                environment.setChallenge(challengeID);
                environment.startChallenge();
                runStarted = environment.getStatus() == RunStatus.ACTIVE;
                if (!runStarted || checkRunStatus() != RunStatus.ACTIVE) {
                    throw new IllegalStateException("No se pudo confirmar una run activa.");
                }

                AgentController gridAgent = agentContainer.createNewAgent
                ("Grid", AgentGrid.class.getName(), new Object[]{});

                gridAgent.start();
            }
            else if(challengeID > 19 && challengeID < 23){
                environment = Environment.getInstance("Rescue"); 
                environment.setChallenge(challengeID);
                environment.startChallenge();
                runStarted = environment.getStatus() == RunStatus.ACTIVE;
                if (!runStarted || checkRunStatus() != RunStatus.ACTIVE) {
                    throw new IllegalStateException("No se pudo confirmar una run activa.");
                }
                                
                String names [] = {SEARCHER_ID, SANTA_ID, ELF_ID, RUDOLPH_ID};
                
                // Limpiar agentes antiguos que queden en el contenedor
                for (String n: names) {
                    try{
                        if(agentContainer.getAgent(n + "@dba_server") != null)
                            agentContainer.getAgent(n + "@dba_server").kill();
                    }
                    catch (Exception e){
                        printGUI("El agente " + n + " ya estaba eliminado");
                    }
                }

                // Iniciar los agentes
                AgentController santaAgent = agentContainer.createNewAgent
                (SANTA_ID, AgentSanta.class.getName(), new Object[]{});
                
                AgentController searcherAgent = agentContainer.createNewAgent
                (SEARCHER_ID, AgentSearcher.class.getName(), new Object[]{});
                
                AgentController elfAgent = agentContainer.createNewAgent
                (ELF_ID, AgentElf.class.getName(), new Object[]{});
                
                AgentController rudolphAgent = agentContainer.createNewAgent
                (RUDOLPH_ID, AgentRudolph.class.getName(), new Object[]{});

                
                santaAgent.start();
                searcherAgent.start();
                elfAgent.start();
                rudolphAgent.start();
            }
        } 
        catch (Exception e){
            Main.printGUI("[MAIN][ERROR] No se pudieron iniciar los agentes: " + e.getMessage());
            if (runStarted && environment.getStatus() == RunStatus.ACTIVE) {
                // Si falla el arranque del agente, no dejamos su partida abierta.
                closeRun();
            }
        }
    }
    
    public static void closeRun(){       
        try{
            environment.closeRun();
        }
        catch (Exception e){
            Main.printGUI("[MAIN][ERROR] No se pudo cerrar la run: " + e.getMessage());
        }
    }
    
    public static void updateMap(Map<Pair<Integer, Integer>, CellType> map, Pair<Integer, Integer> agentPos) {
        if (map == null || agentPos == null || gui == null) {
            return;
        }
        
        //CALCULAMOS VENTANA VISIBLE DE LA GUI
        int firstVisibleRow = agentPos.getFirst()- MAP_ROWS / 2;
        int firstVisibleCol = agentPos.getSecond()- MAP_COL / 2;
        ArrayList<ArrayList<CellType>> visibleMap = new ArrayList<>(MAP_ROWS);

        for (int viewRow = 0; viewRow < MAP_ROWS; viewRow++) {
            ArrayList<CellType> row = new ArrayList<>(MAP_COL);
            int worldRow = firstVisibleRow + viewRow;

            for (int viewCol = 0; viewCol < MAP_COL; viewCol++) {
                int worldCol = firstVisibleCol + viewCol;
                CellType cell = CellType.UNKNOWN;

                // Position solo acepta coordenadas no negativas.
                if (worldRow >= 0 && worldCol >= 0) {
                    cell = map.getOrDefault(new Pair<>(worldRow, worldCol), CellType.UNKNOWN);
                }

                row.add(cell);
            }

            visibleMap.add(row);
        }

        gui.updateMap(visibleMap);
    }
    
    public static void updateInfo(String info){
        if (gui != null) {
            gui.updateInfo(info);
        }
    }
    
    public static void main(String args[]){      
        gui = new GUI();
        gui.setVisible(true);
    }
}
