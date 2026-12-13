package Behaviours;

import Agents.AgentRudolph;
import Agents.AgentSearcher;
import common.ChristmasObjective;
import common.Pair;
import common.RunStatus;
import entorno.EnviromentChristmasRescue;
import entorno.Main;
import jade.core.AID;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;

/**
 * Rudolph activa el primer destino y comprueba las recogidas mediante el entorno.
 * Las respuestas usan INFORM_REF y el estado de la partida como contenido,
 * tal como lo leen BHSearcherGetObjective y BHObjectiveConfirm.
 * Los datos del destino viajan en los parámetros ACL objectiveKind, objectiveId,
 * objectiveRow y objectiveColumn, con las coordenadas internas del entorno.
 */
public class BHRudolph extends CyclicBehaviour {
    // El buscador conserva esta petición opcional en confirmDeliver().
    private static final String ACTIVATION_REQUEST = "Santa ma disho que busque, confirma";
    private static final String OBJECTIVE_REQUEST = "Dame el siguiente objetivo";
    private static final String CONFIRM_REQUEST = "supuestamente he llegado, mira aveh";

    private EnviromentChristmasRescue environment;
    private AgentRudolph rudolph;

    private int runId = -1;
    private boolean firstObjectiveRequested;
    private boolean objectiveSent;
    private ChristmasObjective currentObjective;
    private Integer pendingConfirmationId;
    private int lastConfirmedObjectiveId = -1;

    @Override
    public void action() {
        rudolph = (AgentRudolph) myAgent;
        ACLMessage request = getRequest();

        if (request == null) {
            block();
            return;
        }

        try {
            String body = extractBody(request.getContent());

            if (body == null) {
                throw new IllegalArgumentException("La petición no tiene contenido.");
            }

            boolean confirmation = CONFIRM_REQUEST.equals(body)
                    || body.startsWith(CONFIRM_REQUEST + ";");

            if (!ACTIVATION_REQUEST.equals(body) && !OBJECTIVE_REQUEST.equals(body)
                    && !confirmation) {
                throw new IllegalArgumentException("Petición de Rudolph desconocida.");
            }

            environment = (EnviromentChristmasRescue) rudolph.environment;

            if (environment == null || environment.getRunId() < 0) {
                throw new IllegalStateException("No hay una partida de rescate iniciada.");
            }

            if (runId != environment.getRunId()) {
                resetMission(environment.getRunId());
            }

            // Consultar el estado no consume energía ni activa objetivos.
            environment.checkStatus();
            requireActiveRun();

            if (ACTIVATION_REQUEST.equals(body)) {
                // Solo se recibe cuando el buscador tiene needConfirm activado.
                activateFirstObjective();
                sendStatus(request);
            } else if (OBJECTIVE_REQUEST.equals(body)) {
                sendObjective(request);
            } else {
                confirmObjective(request, body);
            }
        } catch (IllegalArgumentException e) {
            reply(request, ACLMessage.NOT_UNDERSTOOD, e.getMessage());
        } catch (Exception e) {
            rudolph.printMessage(" No se pudo atender al buscador: " + e.getMessage());
            if (environment != null && environment.getStatus() != null
                    && environment.getStatus() != RunStatus.ACTIVE) {
                // El buscador sabe detenerse al recibir un estado terminal.
                sendStatus(request);
            } else {
                reply(request, ACLMessage.FAILURE, e.getMessage());
            }
        }
    }

    private ACLMessage getRequest() {
        
        ACLMessage request = rudolph.blockingReceive();
                
        if(request == null || request.getSender() == null)
            return null;
       
        AID searcherID = new AID(Main.SEARCHER_ID,AID.ISLOCALNAME);
        String convID = AgentSearcher.CONVERSATION_ID_RUDOLPH;
        
        if(!convID.equals(request.getConversationId()) || !request.getSender().equals(
        searcherID) || request.getPerformative() != ACLMessage.QUERY_REF)
            request = null;
        
        return request;
    }

    private String extractBody(String content) {
        if (content == null) {
            throw new IllegalArgumentException("La petición no tiene contenido.");
        }

        // El buscador actual envuelve también estos mensajes con Bro y En Plan.
        // Rudolph puede leerlos directamente, sin pasar por el elfo.
        if (content.startsWith(AgentSearcher.SEARCHER_START)
                && content.endsWith(AgentSearcher.SEARCHER_END)
                && content.length() >= AgentSearcher.SEARCHER_START.length()
                        + AgentSearcher.SEARCHER_END.length()) {
            return content.substring(AgentSearcher.SEARCHER_START.length(),
                    content.length() - AgentSearcher.SEARCHER_END.length());
        }

        return content;
    }

    private void resetMission(int newRunId) {
        runId = newRunId;
        firstObjectiveRequested = false;
        objectiveSent = false;
        currentObjective = null;
        pendingConfirmationId = null;
        lastConfirmedObjectiveId = -1;
    }

    private void requireActiveRun() {
        if (environment.getStatus() != RunStatus.ACTIVE) {
            throw new IllegalStateException("La partida no está activa: "
                    + environment.getStatus());
        }
    }

    private void activateFirstObjective() {
        if (!firstObjectiveRequested) {
            // Lo marcamos antes de llamar: si se pierde la respuesta, no repetimos FIRST.
            firstObjectiveRequested = true;
            environment.getFirstObjective();
        }

        requireActiveRun();

        if (pendingConfirmationId != null) {
            recoverConfirmation();
        } else {
            currentObjective = readObjective();
        }
    }

    private ChristmasObjective readObjective() {
        ChristmasObjective objective;
        try {
            objective = environment.getCurrentObjective();
        } catch (RuntimeException e) {
            throw new IllegalStateException("No se pudo leer el objetivo actual.", e);
        }

        requireActiveRun();

        if (objective == null
                || !("REINDEER".equals(objective.kind) || "CABIN".equals(objective.kind))
                || objective.pos == null || objective.pos.getFirst() == null
                || objective.pos.getSecond() == null
                || objective.pos.getFirst() < 0 || objective.pos.getSecond() < 0
                || ("REINDEER".equals(objective.kind) && objective.id <= 0)) {
            throw new IllegalStateException("El entorno no ha confirmado un destino válido.");
        }

        // Guardamos una copia para poder reconocer después el reno que se recogió.
        return new ChristmasObjective(objective.kind,
                new Pair<>(objective.pos.getFirst(), objective.pos.getSecond()), objective.id);
    }

    private void sendObjective(ACLMessage request) {
        // Funciona también si needConfirm es false y no hubo petición de inicio.
        activateFirstObjective();
        objectiveSent = true;
        sendStatus(request);
    }

    private void confirmObjective(ACLMessage request, String body) {
        if (!firstObjectiveRequested || currentObjective == null) {
            throw new IllegalStateException("Primero hay que pedir un objetivo.");
        }

        // Se puede añadir ;objectiveId al aviso para identificar una recogida concreta.
        Integer requestedId = null;
        if (!body.equals(CONFIRM_REQUEST)) {
            requestedId = Integer.valueOf(body.substring(CONFIRM_REQUEST.length() + 1));
            if (requestedId <= 0) {
                throw new IllegalArgumentException("El identificador del reno debe ser positivo.");
            }
        }

        if (requestedId != null && requestedId == lastConfirmedObjectiveId) {
            sendStatus(request);
            return;
        }

        if (pendingConfirmationId != null) {
            if (requestedId != null && !requestedId.equals(pendingConfirmationId)) {
                throw new IllegalStateException("Hay una recogida anterior pendiente de confirmar.");
            }
            // Solo consultamos el objetivo: no volvemos a ejecutar la recogida.
            recoverConfirmation();
            sendStatus(request);
            return;
        }

        if ("CABIN".equals(currentObjective.kind)) {
            if (requestedId != null) {
                throw new IllegalArgumentException("La cabaña no es un reno pendiente.");
            }
            // El buscador actual avisa también al llegar a la cabaña.
            // La entrega la verificará Santa; aquí no avanzamos la misión.
            sendStatus(request);
            return;
        }

        if (requestedId != null && requestedId != currentObjective.id) {
            throw new IllegalArgumentException("Ese reno no es el objetivo pendiente.");
        }

        if (!objectiveSent) {
            if (lastConfirmedObjectiveId >= 0) {
                // Un aviso repetido no debe recoger también el siguiente reno.
                sendStatus(request);
                return;
            }
            throw new IllegalStateException("El buscador aún no ha recibido el objetivo.");
        }

        pendingConfirmationId = currentObjective.id;
        objectiveSent = false;
        environment.confirmRescue(pendingConfirmationId);
        requireActiveRun();
        recoverConfirmation();
        sendStatus(request);
    }

    private void recoverConfirmation() {
        ChristmasObjective next = readObjective();

        if ("REINDEER".equals(next.kind) && next.id == pendingConfirmationId) {
            throw new IllegalStateException(
                    "La recogida sigue sin confirmar. No se ha repetido la acción.");
        }

        lastConfirmedObjectiveId = pendingConfirmationId;
        pendingConfirmationId = null;
        currentObjective = next;
        objectiveSent = false;
    }

    private void sendStatus(ACLMessage request) {
        ACLMessage response = request.createReply();
        response.setPerformative(ACLMessage.INFORM_REF);
        response.setContent(environment.getStatus().name());
        response.addUserDefinedParameter("runId", String.valueOf(environment.getRunId()));

        if (environment.getStatus() == RunStatus.ACTIVE && currentObjective != null) {
            response.addUserDefinedParameter("objectiveKind", currentObjective.kind);
            response.addUserDefinedParameter("objectiveId", String.valueOf(currentObjective.id));
            response.addUserDefinedParameter("objectiveRow",
                    String.valueOf(currentObjective.pos.getFirst()));
            response.addUserDefinedParameter("objectiveColumn",
                    String.valueOf(currentObjective.pos.getSecond()));
        }

        rudolph.send(response);
    }

    private void reply(ACLMessage request, int performative, String content) {
        ACLMessage response = request.createReply();
        response.setPerformative(performative);
        response.setContent(content);
        rudolph.send(response);
    }
}
