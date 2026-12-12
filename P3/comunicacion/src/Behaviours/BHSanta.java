package Behaviours;

import Agents.AgentSanta;
import api.ResponseLAB;
import common.RunStatus;
import entorno.EnviromentChristmasRescue;
import jade.core.AID;
import jade.core.behaviours.Behaviour;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;

/**
 * Santa busca un voluntario y comprueba con el laboratorio que la misión
 * pueda empezar y que la entrega se haya completado.
 * Las operaciones de la misión se realizan siempre a través del entorno.
 *
 * Pendiente en el entorno:
 * - int getChallengeId(): devuelve el reto que tiene configurado el entorno.
 * - int getRunId(): devuelve el identificador de la partida compartida.
 * - ResponseLAB validateCandidate(): valida una sola vez, sin parámetros.
 * - ResponseLAB checkDelivery(): comprueba la entrega, sin parámetros.
 * Las dos operaciones devuelven null si el resultado no está confirmado.
 * validateCandidate() debe preparar el run que exige la API para validar.
 * Después, startChallenge() inicia la misión conservando ese mismo run validado;
 * no debe crear otra partida ni repetir el sorteo.
 *
 * @author neocofias1258
 */
public class BHSanta extends Behaviour {

    private enum State {
        ANNOUNCE_MISSION,
        WAIT_FOR_PROPOSAL,
        VALIDATE_CANDIDATE,
        START_MISSION,
        WAIT_FOR_COMPLETION,
        VERIFY_DELIVERY,
        FINISHED
    }

    private static final String FROM_SANTA_START = "Hyvää joulua ";
    private static final String FROM_SANTA_END = " Nähdään pian";
    private static final String TO_SANTA_START = "Rakas Joulupukki ";
    private static final String TO_SANTA_END = " Kiitos";
    private static final String CONVERSATION_ID = "rescue";

    private EnviromentChristmasRescue environment;
    private AgentSanta santa;
    // Este es el nombre local que usamos para la convocatoria inicial.
    private AID searcher = new AID("Searcher", AID.ISLOCALNAME);

    private State state = State.ANNOUNCE_MISSION;

    private ACLMessage proposal;
    private ACLMessage completionMessage;

    @Override
    public void action() {
        try {
            // Usamos el mismo entorno que tiene Santa, con los datos del reto
            // y de la partida. El comportamiento no recibe esos valores aparte.
            santa = (AgentSanta) myAgent;
            environment = santa.getEnvironment();

            if (environment == null) {
                finishWithFailure("ENVIRONMENT_NOT_AVAILABLE");
                return;
            }

            switch (state) {
                case ANNOUNCE_MISSION -> announceMission();
                case WAIT_FOR_PROPOSAL -> waitForProposal();
                case VALIDATE_CANDIDATE -> validateCandidate();
                case START_MISSION -> startMission();
                case WAIT_FOR_COMPLETION -> waitForCompletion();
                case VERIFY_DELIVERY -> verifyDelivery();
                case FINISHED -> {
                }
            }
        } catch (Exception e) {
            finishWithFailure("ERROR;" + e.getMessage());
        }
    }

    private void announceMission() {
        ACLMessage message = new ACLMessage(ACLMessage.CFP);

        message.addReceiver(searcher);
        message.setConversationId(CONVERSATION_ID);
        message.setContent(wrapSantaMessage("encontrarBuscador"));

        myAgent.send(message);

        state = State.WAIT_FOR_PROPOSAL;
    }

    private void waitForProposal() {
        ACLMessage message = receiveMessage(ACLMessage.PROPOSE);

        if (message == null) {
            block();
            return;
        }

        String body = extractBody(message.getContent());

        if (!"buscador".equals(body)) {
            sendReply(
                    message,
                    ACLMessage.NOT_UNDERSTOOD,
                    wrapSantaMessage("EXPECTED;buscador")
            );
            return;
        }

        // A partir de aquí nos dirigimos al agente que se ha ofrecido.
        searcher = message.getSender();
        proposal = message;
        state = State.VALIDATE_CANDIDATE;
    }

    private void startMission() {
        // Como en el diagrama, iniciamos la misión después de aceptar al candidato.
        // El entorno debe conservar la partida que ha utilizado para validarlo.
        environment.startChallenge();

        if (santa.getRunId() < 0) {
            finishWithFailure("RUN_START_UNCONFIRMED");
            return;
        }

        if (environment.getStatus() != RunStatus.ACTIVE) {
            finishWithFailure("RUN_NOT_ACTIVE");
            return;
        }

        // El buscador se encargará de pasarle este runId a Rudolph.
        sendReply(
                proposal,
                ACLMessage.ACCEPT_PROPOSAL,
                wrapSantaMessage(String.valueOf(santa.getRunId()))
        );

        state = State.WAIT_FOR_COMPLETION;
    }

    private void validateCandidate() {
        // El sorteo lo hace el laboratorio. El entorno resuelve el run,
        // el rol de Santa y la acción que hay que ejecutar.
        ResponseLAB result = environment.validateCandidate();

        if (result == null) {
            // Puede que el laboratorio ya lo haya validado. Hay que consultar
            // el resultado antes de volver a intentarlo.
            finishWithFailure("VALIDATION_UNCONFIRMED;runId=" + santa.getRunId());
            return;
        }

        boolean accepted = "APPLIED".equals(result.actionStatus)
                && result.runStatus == RunStatus.ACTIVE;

        if (accepted) {
            state = State.START_MISSION;
            return;
        }

        boolean rejected = result.runStatus == RunStatus.FAILED
                && "RESCUE_CANDIDATE_REJECTED".equals(result.reasonCode);

        if (rejected) {
            // El laboratorio ya ha cerrado este intento. Otro sorteo requiere
            // crear una partida nueva, no volver a validar la misma.
            sendReply(
                    proposal,
                    ACLMessage.REJECT_PROPOSAL,
                    wrapSantaMessage("REJECTED;" + result.reasonCode)
            );

            state = State.FINISHED;
            return;
        }

        finishWithFailure("VALIDATION_FAILED;" + result.reasonCode);
    }

    private void waitForCompletion() {
        // Esperamos el INFORM de llegada del buscador, como indica el diagrama.
        ACLMessage message = receiveMessage(ACLMessage.INFORM);

        if (message == null) {
            block();
            return;
        }

        String body = extractBody(message.getContent());

        // El diagrama puede incluir coordenadas en el aviso, pero Santa
        // solo necesita reconocer la llegada. La posición la comprueba el entorno.
        if (body == null || !(body.equals("succeed") || body.startsWith("succeed;"))) {
            sendReply(
                    message,
                    ACLMessage.NOT_UNDERSTOOD,
                    wrapSantaMessage("EXPECTED;succeed")
            );
            return;
        }

        completionMessage = message;
        state = State.VERIFY_DELIVERY;
    }

    private void verifyDelivery() {
        // No pasamos coordenadas ni identificadores. El entorno se encarga
        // de pedir al laboratorio que compruebe la posición oficial y los renos.
        ResponseLAB result = environment.checkDelivery();

        if (result == null) {
            // La entrega podría estar registrada aunque no tengamos respuesta.
            // Antes de repetirla habría que consultar su resultado.
            finishWithFailure("DELIVERY_UNCONFIRMED;runId=" + santa.getRunId());
            return;
        }

        boolean succeeded = result.runStatus == RunStatus.SUCCEEDED
                && "RESCUE_DELIVERED".equals(result.reasonCode);

        if (succeeded) {
            // El HoHoHo! va tal cual: el buscador lo entiende sin ayuda del elfo.
            sendReply(
                    completionMessage,
                    ACLMessage.INFORM,
                    "HoHoHo!"
            );

            state = State.FINISHED;
            return;
        }

        finishWithFailure("DELIVERY_FAILED;" + result.reasonCode);
    }

    private ACLMessage receiveMessage(int performative) {
        MessageTemplate template = MessageTemplate.and(
                MessageTemplate.MatchConversationId(CONVERSATION_ID),
                MessageTemplate.MatchPerformative(performative)
        );

        // Una vez elegido el voluntario, solo aceptamos sus avisos de llegada.
        if (proposal != null) {
            template = MessageTemplate.and(
                    template,
                    MessageTemplate.MatchSender(searcher)
            );
        }

        return myAgent.receive(template);
    }

    private void sendReply(
            ACLMessage original,
            int performative,
            String content
    ) {
        ACLMessage reply = original.createReply();

        reply.setPerformative(performative);
        reply.setContent(content);

        myAgent.send(reply);
    }

    private void finishWithFailure(String reason) {
        ACLMessage original = completionMessage != null
                ? completionMessage
                : proposal;

        if (original != null) {
            sendReply(
                    original,
                    ACLMessage.FAILURE,
                    wrapSantaMessage(reason)
            );
        } else {
            ACLMessage message = new ACLMessage(ACLMessage.FAILURE);

            message.addReceiver(searcher);
            message.setConversationId(CONVERSATION_ID);
            message.setContent(wrapSantaMessage(reason));

            myAgent.send(message);
        }

        state = State.FINISHED;
    }

    private String wrapSantaMessage(String body) {
        return FROM_SANTA_START + body + FROM_SANTA_END;
    }

    private String extractBody(String content) {
        if (content == null
                || !content.startsWith(TO_SANTA_START)
                || !content.endsWith(TO_SANTA_END)
                || content.length()
                    < TO_SANTA_START.length() + TO_SANTA_END.length()) {

            return null;
        }

        return content.substring(
                TO_SANTA_START.length(),
                content.length() - TO_SANTA_END.length()
        );
    }

    @Override
    public boolean done() {
        return state == State.FINISHED;
    }
}
