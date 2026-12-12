/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Agents;

import entorno.EnviromentChristmasRescue;
import entorno.Environment;
import entorno.Main;
import Behaviours.BHGrid;
import common.Direction;
import common.Pair;
import common.RunStatus;
import entorno.EnvironmentGrid;

/**
 *
 * @author neocofias1258
 */
public class AgentSearcher extends BasicAgent {
    
    private EnviromentChristmasRescue enviroment;

    // Para imprimir mensajes
    private String name = "[GRID][AGENTE] ";
    private Direction direction = null;
    public Pair<Integer, Integer> position = new Pair();
    public int energy = -1;
    
    // Conexion al entorno
    private EnviromentChristmasRescue rescue;
    
    @Override
    protected void setup() {
        this.rescue = (EnviromentChristmasRescue) Environment.getInstance("Rescue");
        
        energy = rescue.getEnergyLeft();
        
        printMessage("Agente Searcher Iniciado");
        addBehaviour(new BHGrid());
    }

    public void printMessage(String msg) {
        Main.printGUI(name + msg);
    }
    
    public EnviromentChristmasRescue getEnvironment(){
        return this.rescue;
    }
    
    public Direction getDirection(){
        return this.direction;
    }

    @Override
    protected void takeDown(){
        try{
            if (rescue.runStatus == RunStatus.ACTIVE) {
                rescue.closeRun();
            }
            Main.printGUI("[GRID][AGENTE] Finalizado.");
        }
        catch (Exception e){
            Main.printGUI("[GRID][ERROR] No se pudo cerrar la run: " + e.getMessage());
        }
    }
}
