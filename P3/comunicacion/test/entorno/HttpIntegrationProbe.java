package entorno;

import Agents.*;
import common.RunStatus;
import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentContainer;

/** Plataforma JADE aislada en un puerto libre; nunca utiliza el servidor del usuario. */
public class HttpIntegrationProbe {
    public static void main(String[] args) {
        try {
            run(args);
            System.exit(0); // JADE conserva hilos de su registro RMI en la plataforma de prueba.
        } catch (Throwable error) {
            error.printStackTrace();
            System.exit(1);
        }
    }

    private static void run(String[] args) throws Exception {
        Runtime runtime = Runtime.instance(); runtime.setCloseVM(false);
        int port = Integer.parseInt(args[0]);
        ProfileImpl profile = new ProfileImpl("127.0.0.1", port, "http-test-" + port, true);
        profile.setParameter(Profile.NO_MTP, "true");
        profile.setParameter(Profile.GUI, "false");
        profile.setParameter(Profile.LOCAL_PORT, Integer.toString(port));
        AgentContainer container = runtime.createMainContainer(profile);
        try {
            boolean rescue = args[1].equals("rescue");
            boolean thermo = args[1].equals("thermo");
            Environment env = Environment.getInstance(rescue ? "Rescue" : thermo ? "Thermo" : "Grid");
            env.setChallenge(rescue ? 22 : thermo ? 1 : 2); env.startChallenge();
            if (rescue) {
                container.createNewAgent(Main.SANTA_ID, AgentSanta.class.getName(), new Object[0]).start();
                container.createNewAgent(Main.SEARCHER_ID, AgentSearcher.class.getName(), new Object[0]).start();
                container.createNewAgent(Main.ELF_ID, AgentElf.class.getName(), new Object[0]).start();
                container.createNewAgent(Main.RUDOLPH_ID, AgentRudolph.class.getName(), new Object[0]).start();
            } else if (thermo) {
                container.createNewAgent("Thermostat", AgentTemp.class.getName(), new Object[0]).start();
            } else {
                container.createNewAgent("Grid", AgentGrid.class.getName(), new Object[0]).start();
            }
            long deadline = System.nanoTime() + 15_000_000_000L;
            while (env.getStatus() == RunStatus.ACTIVE && System.nanoTime() < deadline) Thread.sleep(20);
            if (env.getStatus() != RunStatus.SUCCEEDED) throw new AssertionError(env.getStatus());
            System.out.println("INTEGRATION_SUCCEEDED");
        } finally {
            container.kill(); runtime.shutDown();
        }
    }
}
