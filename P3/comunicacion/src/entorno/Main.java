package entorno;

import Agents.*;
import common.RunStatus;
import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentContainer;
import jade.wrapper.AgentController;
import jade.wrapper.ControllerException;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicBoolean;

public class Main {
    
    public static final String SEARCHER_ID = "Searcher";
    public static final String SANTA_ID = "Santa";
    public static final String RUDOLPH_ID = "Rudolph";
    public static final String ELF_ID = "Elf";
    
    private static volatile Environment environment;
    private static String lastInfo;
    private static final AtomicBoolean shuttingDown = new AtomicBoolean();
    private static final Object runLifecycle = new Object();
    
    private static volatile AgentContainer agentContainer;
            
    public static RunStatus checkRunStatus(){
        try{
            return environment.checkStatus();
        }
        catch (Exception e){
            Main.printConsole("[MAIN][ERROR] No se pudo consultar el estado de la run: " + e.getMessage());
        }
        
        return RunStatus.UNINITALIZED;
    }
    
    public static RunStatus getRunStatus(){
        if(environment != null){
            return environment.getStatus();
        }
        
        return RunStatus.UNINITALIZED;
    }
    
    public static synchronized void printConsole(String text) {
        System.out.println(text);
    }

    public static synchronized void updateInfo(String info) {
        if (!info.equals(lastInfo)) {
            lastInfo = info;
            printConsole(info);
        }
    }

    public static void startChallenge(int challengeID){
        if (challengeID < 1 || challengeID > 22) {
            printConsole("[ERROR] El challenge debe estar entre 1 y 22.");
            return;
        }
        if (getRunStatus() == RunStatus.ACTIVE) {
            Main.printConsole("[MAIN][WARN] Ya hay una run activa; no se inició otra.");
            return;
        }

        Main.printConsole("[MAIN][RUN] Iniciando reto " + challengeID);
        String name = challengeID==1? "termostato" : "grid";
        boolean runStarted = false;

        try{
            Runtime rt = Runtime.instance();
            rt.setCloseVM(false);
            Profile profile = new ProfileImpl();
            profile.setParameter(Profile.MAIN_HOST, "localhost");
            profile.setParameter(Profile.GUI, "false");
            profile.setParameter(Profile.CONTAINER_NAME, name);

            if (agentContainer == null || !agentContainer.isJoined()) {
                agentContainer = rt.createAgentContainer(profile);
            }

            if (agentContainer == null) {
                throw new IllegalStateException("No se pudo conectar con JADE en localhost. Arranca primero el servidor con ejecutar_servidor.sh.");
            }

            if(challengeID == 1){
                environment = Environment.getInstance("Thermo");  
                environment.setChallenge(challengeID);
                if (!startRun()) {
                    return;
                }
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
                if (!startRun()) {
                    return;
                }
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
                if (!startRun()) {
                    return;
                }
                runStarted = environment.getStatus() == RunStatus.ACTIVE;
                if (!runStarted || checkRunStatus() != RunStatus.ACTIVE) {
                    throw new IllegalStateException("No se pudo confirmar una run activa.");
                }
                                
                String names [] = {SEARCHER_ID, SANTA_ID, ELF_ID, RUDOLPH_ID};
                
                // Limpiar agentes antiguos que queden en el contenedor
                for (String n: names) {
                    try{
                        agentContainer.getAgent(n).kill();
                    }
                    catch (ControllerException e){
                        printConsole("El agente " + n + " ya estaba eliminado");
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
            Main.printConsole("[MAIN][ERROR] No se pudieron iniciar los agentes: " + e.getMessage());
            if (runStarted && environment.getStatus() == RunStatus.ACTIVE) {
                // Si falla el arranque del agente, no dejamos su partida abierta.
                closeRun();
            }
        }
    }
    
    private static boolean startRun() {
        synchronized (runLifecycle) {
            if (shuttingDown.get()) {
                return false;
            }
            environment.startChallenge();
            return !shuttingDown.get();
        }
    }

    public static void closeRun(){
        try{
            environment.closeRun();
        }
        catch (Exception e){
            Main.printConsole("[MAIN][ERROR] No se pudo cerrar la run: " + e.getMessage());
        }
    }
    
    private static Integer selectChallenge(Scanner input) {
        printConsole("Challenges: 1 = termostato | 2-19 = grid | 20-22 = rescate");
        while (true) {
            System.out.print("Selecciona el challenge (1-22) o escribe salir: ");
            System.out.flush();
            if (!input.hasNextLine()) {
                return null;
            }
            String value = input.nextLine().trim();
            if (value.equalsIgnoreCase("salir")) {
                return null;
            }
            try {
                int challengeID = Integer.parseInt(value);
                if (challengeID >= 1 && challengeID <= 22) {
                    return challengeID;
                }
            } catch (NumberFormatException e) {
                // Se vuelve a pedir una entrada válida.
            }
            printConsole("[ERROR] Introduce un número entero entre 1 y 22.");
        }
    }

    private static void shutdown() {
        if (!shuttingDown.compareAndSet(false, true)) {
            return;
        }
        synchronized (runLifecycle) {
            if (getRunStatus() == RunStatus.ACTIVE) {
                closeRun();
            }
        }
        if (agentContainer != null) {
            try {
                agentContainer.kill();
            } catch (ControllerException e) {
                printConsole("[MAIN][ERROR] No se pudo cerrar el contenedor JADE: " + e.getMessage());
            }
            Runtime.instance().shutDown();
        }
    }

    public static void main(String[] args) {
        System.setProperty("java.awt.headless", "true");
        try (Scanner input = new Scanner(System.in, StandardCharsets.UTF_8)) {
            Integer challengeID = selectChallenge(input);
            if (challengeID == null) {
                return;
            }
            java.lang.Runtime.getRuntime().addShutdownHook(new Thread(Main::shutdown));
            try {
                printConsole("Pulsa Ctrl+C para detener el bot y cerrar la partida.");
                startChallenge(challengeID);
                while (getRunStatus() == RunStatus.ACTIVE) {
                    Thread.sleep(200);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                shutdown();
            }
            printConsole("[MAIN][FIN] Estado: " + getRunStatus());
        }
    }
}
