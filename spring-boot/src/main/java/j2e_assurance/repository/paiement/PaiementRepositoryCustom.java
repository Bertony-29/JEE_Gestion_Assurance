package j2e_assurance.repository.paiement;

import j2e_assurance.model.paiement.Paiement;
import java.util.List;

/**
 * Requêtes des paiements dont le choix des conditions dépend du filtre de l'écran (construites à l'exécution).
 * Les constantes des filtres sont aussi lisibles par {@link PaiementRepository}.
 */
public interface PaiementRepositoryCustom {

    /** Filtre « tous les paiements ». */
    String FILTRE_TOUT = "tout";
    /** Filtre « paiements effectués » (PAYE). */
    String FILTRE_EFFECTUES = "effectues";
    /** Filtre « paiements en attente » (EN_ATTENTE et EN_RETARD). */
    String FILTRE_ATTENTE = "attente";
    /** Filtre « échéances à venir » (EN_ATTENTE dans les 30 prochains jours). */
    String FILTRE_ECHEANCES = "echeances";
    /** Liste blanche des filtres acceptés par les écrans. */
    String[] FILTRES = {FILTRE_TOUT, FILTRE_EFFECTUES, FILTRE_ATTENTE, FILTRE_ECHEANCES};

    /** Horizon du filtre « échéances », en jours. */
    int JOURS_ECHEANCES = 30;

    /**
     * Paiements des contrats d'un client, selon le filtre de l'écran.
     *
     * @param clientId identifiant du client (toujours pris dans la session)
     * @param filtre   une des valeurs de {@link #FILTRES} ; une valeur inconnue vaut {@link #FILTRE_TOUT}
     * @return les paiements correspondants (contrat et client chargés)
     */
    List<Paiement> trouverParClient(Long clientId, String filtre);

    /**
     * Liste de l'écran agent : l'échéancier d'un contrat si {@code contratId} est donné (le filtre est alors
     * ignoré), sinon tous les paiements selon le filtre.
     *
     * @param filtre    une des valeurs de {@link #FILTRES}
     * @param contratId identifiant du contrat, ou {@code null} pour la liste globale
     * @return les paiements correspondants (contrat et client chargés)
     */
    List<Paiement> trouverPourAgent(String filtre, Long contratId);

    /**
     * Échéances EN_ATTENTE dont la date tombe entre aujourd'hui et aujourd'hui plus {@code jours}.
     *
     * @param clientId identifiant du client, ou {@code null} pour tous les clients
     * @param jours    horizon en jours
     * @return les échéances, la plus proche d'abord
     */
    List<Paiement> trouverEcheancesAVenir(Long clientId, int jours);
}
