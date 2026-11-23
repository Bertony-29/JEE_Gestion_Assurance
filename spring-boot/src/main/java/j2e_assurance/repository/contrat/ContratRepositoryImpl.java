package j2e_assurance.repository.contrat;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Implémentation de {@link ContratRepositoryCustom} : requête JPQL de la version J2EE, conditions ajoutées selon
 * les paramètres fournis.
 */
public class ContratRepositoryImpl implements ContratRepositoryCustom {

    /** Début commun des listes : client et type chargés en une fois. */
    private static final String SELECT_LISTE = "SELECT c FROM Contrat c"
            + " JOIN FETCH c.client cl JOIN FETCH c.typeAssurance t";

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<Contrat> rechercher(String terme, StatutContrat statut, Long typeId, Long clientId) {
        StringBuilder jpql = new StringBuilder(SELECT_LISTE).append(" WHERE 1 = 1");
        Map<String, Object> parametres = new LinkedHashMap<>();
        if (terme != null && !terme.isBlank()) {
            jpql.append(" AND (LOWER(c.numero) LIKE :motif OR LOWER(cl.nom) LIKE :motif"
                    + " OR LOWER(cl.prenom) LIKE :motif"
                    + " OR LOWER(CONCAT(cl.prenom, ' ', cl.nom)) LIKE :motif)");
            parametres.put("motif", "%" + terme.trim().toLowerCase(Locale.ROOT) + "%");
        }
        if (statut != null) {
            jpql.append(" AND c.statut = :statut");
            parametres.put("statut", statut);
        }
        if (typeId != null) {
            jpql.append(" AND t.id = :typeId");
            parametres.put("typeId", typeId);
        }
        if (clientId != null) {
            jpql.append(" AND cl.id = :clientId");
            parametres.put("clientId", clientId);
        }
        jpql.append(" ORDER BY c.dateDebut DESC, c.id DESC");
        TypedQuery<Contrat> requete = entityManager.createQuery(jpql.toString(), Contrat.class);
        parametres.forEach(requete::setParameter);
        return requete.getResultList();
    }
}
