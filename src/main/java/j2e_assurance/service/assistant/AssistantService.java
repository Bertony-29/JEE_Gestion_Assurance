package j2e_assurance.service.assistant;

/**
 * Contrat du service chargé de produire une réponse à une question client.
 * L'implémentation de démonstration pourra être remplacée par un appel API
 * sans modifier la servlet ni la JSP.
 */
public interface AssistantService {
    String repondre(String question);
}
