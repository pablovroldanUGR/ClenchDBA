/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Agents;

import entorno.EnviromentChristmasRescue;
import entorno.Environment;
import entorno.Main;
import Behaviours.BHGrid;

/**
 *
 * @author neocofias1258
 */
public class AgentSearcher extends BasicAgent {
    
    private EnviromentChristmasRescue enviroment;

    
    
    protected void setup() {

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
