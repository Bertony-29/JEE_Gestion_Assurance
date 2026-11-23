package j2e_assurance.repository.paiement;

import j2e_assurance.model.paiement.Paiement;
import j2e_assurance.model.paiement.StatutPaiement;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Implémentation de {@link PaiementRepositoryCustom} : requêtes JPQL de la version J2EE, le filtre de l'écran
 * choisit les conditions.
 */
public class PaiementRepositoryImpl implements PaiementRepositoryCustom {

    private static final List<StatutPaiement> STATUTS_DUS =
            List.of(StatutPaiement.EN_ATTENTE, StatutPaiement.EN_RETARD);

    /** Début commun des requêtes de liste : paiement, contrat et client chargés en une fois. */
    private static final String SELECT_AVEC_CONTRAT =
            "SELECT p FROM Paiement p JOIN FETCH p.contrat c JOIN FETCH c.client";

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<Paiement> trouverParClient(Long clientId, String filtre) {
        return switch (filtre) {
            case FILTRE_EFFECTUES -> chercher(clientId, List.of(StatutPaiement.PAYE));
            case FILTRE_ATTENTE -> chercher(clientId, STATUTS_DUS);
            case FILTRE_ECHEANCES -> trouverEcheancesAVenir(clientId, JOURS_ECHEANCES);
            default -> chercher(clientId, null);
        };
    }

    @Override
    public List<Paiement> trouverPourAgent(String filtre, Long contratId) {
        if (contratId != null) {
            return entityManager.createQuery(SELECT_AVEC_CONTRAT
                            + " WHERE c.id = :contratId ORDER BY p.dateEcheance, p.id", Paiement.class)
                    .setParameter("contratId", contratId)
                    .getResultList();
        }
        return switch (filtre) {
            case FILTRE_EFFECTUES -> chercher(null, List.of(StatutPaiement.PAYE));
            case FILTRE_ATTENTE -> chercher(null, STATUTS_DUS);
            case FILTRE_ECHEANCES -> trouverEcheancesAVenir(null, JOURS_ECHEANCES);
            default -> chercher(null, null);
        };
    }

    @Override
    public List<Paiement> trouverEcheancesAVenir(Long clientId, int jours) {
        LocalDate aujourdHui = LocalDate.now();
        String jpql = SELECT_AVEC_CONTRAT
                + " WHERE p.statut = :enAttente AND p.dateEcheance BETWEEN :debut AND :fin"
                + (clientId != null ? " AND c.client.id = :clientId" : "")
                + " ORDER BY p.dateEcheance, p.id";
        TypedQuery<Paiement> requete = entityManager.createQuery(jpql, Paiement.class)
                .setParameter("enAttente", StatutPaiement.EN_ATTENTE)
                .setParameter("debut", aujourdHui)
                .setParameter("fin", aujourdHui.plusDays(jours));
        if (clientId != null) {
            requete.setParameter("clientId", clientId);
        }
        return requete.getResultList();
    }

    /** Liste de l'écran (un client ou tous), restreinte aux statuts donnés s'ils ne sont pas null. */
    private List<Paiement> chercher(Long clientId, List<StatutPaiement> statuts) {
        List<String> conditions = new ArrayList<>();
        if (clientId != null) {
            conditions.add("c.client.id = :clientId");
        }
        if (statuts != null) {
            conditions.add("p.statut IN :statuts");
        }
        String jpql = SELECT_AVEC_CONTRAT
                + (conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions))
                + " ORDER BY p.dateEcheance DESC, p.id DESC";
        TypedQuery<Paiement> requete = entityManager.createQuery(jpql, Paiement.class);
        if (clientId != null) {
            requete.setParameter("clientId", clientId);
        }
        if (statuts != null) {
            requete.setParameter("statuts", statuts);
        }
        return requete.getResultList();
    }
}
