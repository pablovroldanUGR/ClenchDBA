package api;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;

import common.Pair;
import entorno.Main;

public class ConexAPI {
    // Compartir el cliente permite reutilizar las conexiones y los hilos de E/S.
    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();
    private String api;
    private String token;
    
    public ConexAPI(){
        this.api = System.getenv("DBA_LAB_URL") + "/api/v1";
        this.token = System.getenv("DBA_TOKEN");
    }
    
    
    /* --------------------------------------------
    RESUMEN FUNCIONAMIENTO METODOS API:
    1. Crear la peticion tal y como sale en la guia
    2. Esperar respuesta y obtienes String de dicha respuesta
    3. Pasas dicho String a ResponseLAB y lo devuelves
    *. Se valida respuesta con try - catch y comprobando el codigo de respuesta
       -------------------------------------------- */
    public ArrayList<Pair<Integer, String>> getChallenges(){
        
        HttpRequest discovery = HttpRequest.newBuilder()
                .uri(URI.create(this.api + "/challenges"))
                .header("Authorization", "Bearer " + this.token)
                .GET()
                .build();
        
        try{
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(discovery, HttpResponse.BodyHandlers.ofString());
            
            // Comprobar que la respuesta HTTP es válida
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printConsole("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();
            JsonObject json = JsonParser.parseString(responseString).getAsJsonObject();
            JsonArray challengesArray = json.getAsJsonArray("challenges");

            ArrayList<Pair<Integer, String>> listaParejas = new ArrayList<>();

            for (JsonElement elem : challengesArray) {
                JsonObject obj = elem.getAsJsonObject();
                int id = obj.get("id").getAsInt();
                String name = obj.get("name").getAsString();

                listaParejas.add(new Pair<>(id, name));
            }

            return listaParejas;
        }
        catch (Exception e){
            Main.printConsole("[API][ERROR] No se pudieron obtener los retos: " + e.getMessage());
            return null;
        }
    }

    public ResponseLAB getStatus(int runID){
        
        HttpRequest statusRequest = HttpRequest.newBuilder()
                .uri(URI.create(this.api + "/runs/" + String.valueOf(runID)))
                .header("Authorization", "Bearer " + this.token)
                .GET()
                .build();
        
        try{
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(statusRequest, HttpResponse.BodyHandlers.ofString());
        
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printConsole("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            return new ResponseLAB(responseString);
        }
        catch (Exception e){
            Main.printConsole("[API][ERROR] No se pudo obtener el estado de la run: " + e.getMessage());
            return null;
        }
    }

    public ResponseLAB startChallenge(int challengeId){
        
        String body = "{\"challengeId\":" + challengeId + "}";

        HttpRequest start = HttpRequest.newBuilder()
                .uri(URI.create(this.api + "/runs"))
                .header("Authorization", "Bearer " + this.token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        
        try{
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(start, HttpResponse.BodyHandlers.ofString());
            
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printConsole("[API][ERROR] " + e.getMessage());
                return null;
            }
            
            ResponseLAB agents = getAgentInfo(challengeId);
            
            String responseString = responseHTTP.body();
            ResponseLAB response = new ResponseLAB(responseString);
            
            if (agents != null) {
                response.agents = agents.agents;
            }
            
            return response;
        }
        catch (Exception e){
            Main.printConsole("[API][ERROR] No se pudo iniciar el reto " + challengeId + ": " + e.getMessage());
            return null;
        }
    }

    public ResponseLAB getSensor(int runID, String sensorId, int... agentId){
        
        String urlString = this.api + "/runs/" + String.valueOf(runID);
        
        if(agentId.length == 1){
            urlString += "/agents/";
            urlString += String.valueOf(agentId[0]);
        }
        
        urlString += "/perceptions/";
        urlString += sensorId;
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(urlString))
                .header("Authorization", "Bearer " + this.token)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        
        try{
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printConsole("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            return new ResponseLAB(responseString);
        }
        catch (Exception e){
            Main.printConsole("[API][ERROR] No se pudo leer el sensor " + sensorId + ": " + e.getMessage());
            return null;
        }
    }

    public ResponseLAB executeAction(int runID, String actionCode, int... agentId){
        
        
        String urlString = this.api + "/runs/" + String.valueOf(runID);
        
        if(agentId.length == 1){
            urlString += "/agents/";
            urlString += String.valueOf(agentId[0]);
        }
        
        JsonObject body = new JsonObject();
        body.addProperty("actionCode", actionCode);
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(urlString + "/actions"))
                .header("Authorization", "Bearer " + this.token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        
        try{
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printConsole("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            return new ResponseLAB(responseString);
        }
        catch (Exception e){
            Main.printConsole("[API][ERROR] No se pudo ejecutar la acción " + actionCode + ": " + e.getMessage());
            return null;
        }
    }
    
    public ResponseLAB executeAction(int runID, int agentId, String actionCode, String kind, int... objectiveID){
        

        JsonObject body = new JsonObject();
        body.addProperty("actionCode", actionCode);
        
        
        if((kind != null && !kind.isEmpty())){
            
            JsonObject requestObject = new JsonObject();
            
            requestObject.addProperty("kind", kind);
            
            if(objectiveID.length == 1){
                requestObject.addProperty("objectiveId", objectiveID[0]);
            }
            
            body.add("request", requestObject);
        }
        
        

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(this.api + "/runs/" + String.valueOf(runID) + "/agents/" + String.valueOf(agentId) + "/actions"))
                .header("Authorization", "Bearer " + this.token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        
        try{
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printConsole("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            return new ResponseLAB(responseString);
        }
        catch (Exception e){
            Main.printConsole("[API][ERROR] No se pudo ejecutar la acción " + actionCode + ": " + e.getMessage());
            return null;
        }
    }


    public ResponseLAB closeChallenge(int runID){
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(this.api + "/runs/" + String.valueOf(runID)+ "/close"))
                .header("Authorization", "Bearer " + this.token)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        
        try{
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printConsole("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            return new ResponseLAB(responseString);
        }
        catch (Exception e){
            Main.printConsole("[API][ERROR] No se pudo cerrar la run " + runID + ": " + e.getMessage());
            return null;
        }
    }

    public ResponseLAB getLastActionResult(int runID, int agentId) {
        return readActionResult(runID, agentId, "last");
    }

    public ResponseLAB getActionResult(int runID, int agentId, int actionId) {
        return readActionResult(runID, agentId, Integer.toString(actionId));
    }

    private ResponseLAB readActionResult(int runID, int agentId, String action) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(api + "/runs/" + runID + "/agents/" + agentId + "/actions/" + action))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        try {
            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            validateResponse(response);
            return new ResponseLAB(response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Main.printConsole("[API][ERROR] Consulta de acción interrumpida.");
            return null;
        } catch (Exception e) {
            Main.printConsole("[API][ERROR] No se pudo recuperar el resultado de la acción: " + e.getMessage());
            return null;
        }
    }

    private void validateResponse(HttpResponse<String> response) throws java.io.IOException {
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new java.io.IOException("Error en la API. HTTP " + response.statusCode() + ": " + response.body());
        }        
    }
    
    /*
    * Método que utilizan los agentes para saber su id, acciones posibles...
    */
    public ResponseLAB getAgentInfo(int challengeID){
        
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(this.api + "/challenges/" + String.valueOf(challengeID)))
            .header("Authorization", "Bearer " + this.token)
            .GET()
            .build();
        
        try{
            HttpResponse<String> responseHTTP = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            
            try{
                validateResponse(responseHTTP);
            }
            catch (Exception e){
                Main.printConsole("[API][ERROR] " + e.getMessage());
                return null;
            }

            String responseString = responseHTTP.body();

            ResponseLAB response = new ResponseLAB();
            response.updateAgents(responseString);
            
            return response;
        }
        catch (Exception e){
            Main.printConsole("[API][ERROR] No se pudo obtener la información de la run " + challengeID + ": " + e.getMessage());
            return null;
        }
    }
}
