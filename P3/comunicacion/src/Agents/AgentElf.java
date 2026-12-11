package Agents;

/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

import Agents.BasicAgent;
import entorno.EnviromentChristmasRescue;
import entorno.Environment;
import entorno.Main;
import Behaviours.BHElf;

/**
 *
 * @author neocofias1258
 */
public class AgentElf extends BasicAgent {
    
    
    private EnviromentChristmasRescue enviroment;

    
    
    protected void setup() {
        addBehaviour(new BHElf());
    }
    
    public EnviromentChristmasRescue getEnvironment(){
        return this.enviroment;
    } 
    
    public void printMessage(String msg) {
        Main.printGUI(msg);
    }
    
    @Override
    protected void takeDown(){
        printMessage("--->Agente finalizado<---");
        try{
            enviroment.closeRun();
        }
        catch (Exception e){
            printMessage("Error al terminar la run por parte del agente. Respuesta del entorno: " + e.getMessage());
        }
    }
}
