/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Agents;

import Behaviours.BHRudolph;
import entorno.EnviromentChristmasRescue;
import entorno.Main;

/**
 *
 * @author neocofias1258
 */
public class AgentRudolph extends BasicAgent {
    
    private EnviromentChristmasRescue enviroment;
    
    protected void setup() {
        addBehaviour(new BHRudolph());
    }
    
    public EnviromentChristmasRescue getEnvironment(){
        return this.enviroment;
    } 
    
    public void printMessage(String msg) {
        Main.printGUI(super.AgentData.roleCode + msg);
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
