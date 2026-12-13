/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Agents;

import Behaviours.BHSanta;
import common.RunStatus;
import entorno.EnviromentChristmasRescue;
import entorno.Environment;
import entorno.Main;

/**
 *
 * @author neocofias1258
 */
public class AgentSanta extends BasicAgent {
    
    private EnviromentChristmasRescue enviroment;
    
    @Override
    protected void setup() {
        this.name = "[SANTA]";
        
        try {
            // Recuperamos el entorno de rescate que ya debe tener el reto configurado.
            enviroment = (EnviromentChristmasRescue) Environment.getInstance("Rescue");

            addBehaviour(new BHSanta());
            printMessage(" Agente iniciado.");
        } catch (Exception e) {
            printMessage(" No se pudo iniciar Santa: " + e.getMessage());
            doDelete();
        }
    }
    
    public EnviromentChristmasRescue getEnvironment(){
        return this.enviroment;
    }
}
