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
        try {
            // Recuperamos el entorno de rescate que ya debe tener el reto configurado.
            enviroment = (EnviromentChristmasRescue) Environment.getInstance("Rescue");

            if (getChallengeId() <= 0) {
                throw new IllegalStateException("El entorno no tiene un reto configurado.");
            }

            addBehaviour(new BHSanta());
            printMessage(" Agente iniciado. Reto " + getChallengeId() + ".");
        } catch (Exception e) {
            printMessage(" No se pudo iniciar Santa: " + e.getMessage());
            doDelete();
        }
    }
    
    public EnviromentChristmasRescue getEnvironment(){
        return this.enviroment;
    } 

    public int getChallengeId() {
        return enviroment.getChallengeId();
    }

    public int getRunId() {
        // Consultamos el valor actual: al arrancar Santa puede no existir todavía un run.
        return enviroment.getRunId();
    }
    
    public void printMessage(String msg) {
        String role = super.AgentData != null && super.AgentData.roleCode != null
                ? super.AgentData.roleCode
                : "[SANTA]";
        Main.printGUI(role + msg);
    }
    
    @Override
    protected void takeDown(){
        printMessage("--->Agente finalizado<---");
        try{
            if (enviroment != null && enviroment.getStatus() == RunStatus.ACTIVE) {
                enviroment.closeRun();
            }
        }
        catch (Exception e){
            printMessage("Error al terminar la run por parte del agente. Respuesta del entorno: " + e.getMessage());
        }
    }
}
