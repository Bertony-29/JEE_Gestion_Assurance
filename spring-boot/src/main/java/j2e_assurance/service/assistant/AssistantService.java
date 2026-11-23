package j2e_assurance.service.assistant;

import j2e_assurance.model.assistant.ContexteClient;

/**
 * Contrat du service chargé de produire une réponse à une question client.
 * L'implémentation simulée et l'appel à l'API sont interchangeables sans modifier le contrôleur ni la vue.
 */
public interface AssistantService {

    /**
     * Répond à une question en s'appuyant sur les données du client.
     *
     * @param question question déjà validée (non vide, longueur bornée)
     * @param contexte données du client connecté
     * @return la réponse, en texte brut
     */
    String repondre(String question, ContexteClient contexte);
}
