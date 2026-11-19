package j2e_assurance.service.assistant;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Réponses locales utilisées pour tester le parcours MVC sans clé API.
 */
public class AssistantServiceSimule implements AssistantService {

    @Override
    public String repondre(String question) {
        String questionNormalisee = normaliser(question);

        if (questionNormalisee.contains("garantie") || questionNormalisee.contains("couvert")) {
            return "Vos garanties dépendront du contrat sélectionné. Dès que le module Contrats sera intégré, "
                    + "je pourrai afficher les garanties exactes associées à votre contrat.";
        }
        if (questionNormalisee.contains("sinistre")) {
            return "Vous pourrez déclarer un sinistre depuis votre espace client et suivre son état. "
                    + "Le détail sera disponible lorsque le module Sinistres sera connecté.";
        }
        if (questionNormalisee.contains("paiement")
                || questionNormalisee.contains("echeance")
                || questionNormalisee.contains("payer")) {
            return "La prochaine échéance et l'historique des paiements seront récupérés depuis votre compte. "
                    + "Le module Paiements n'est pas encore connecté à cette démonstration.";
        }
        if (questionNormalisee.contains("contrat")) {
            return "Je pourrai bientôt résumer vos contrats, leurs dates et leurs garanties. "
                    + "Pour le moment, les données de contrat affichées sont des données de démonstration.";
        }

        return "Je peux vous aider sur vos contrats, garanties, sinistres et paiements. "
                + "Cette version de démonstration sera ensuite reliée à vos données et au service d'intelligence artificielle.";
    }

    private String normaliser(String valeur) {
        String sansAccents = Normalizer.normalize(valeur, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sansAccents.toLowerCase(Locale.FRENCH);
    }
}
