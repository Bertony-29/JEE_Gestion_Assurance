package j2e_assurance.repository.sinistre;

import j2e_assurance.model.sinistre.Sinistre;
import j2e_assurance.model.sinistre.StatutSinistre;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.util.List;
import java.util.Locale;

/**
 * Implémentation de {@link SinistreRepositoryCustom} : requête JPQL de la version J2EE, conditions ajoutées selon
 * les paramètres fournis.
 */
public class SinistreRepositoryImpl implements SinistreRepositoryCustom {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<Sinistre> rechercher(Long clientId, StatutSinistre statut, Long contratId, String terme) {
        StringBuilder jpql = new StringBuilder(
                "SELECT s FROM Sinistre s JOIN FETCH s.contrat c JOIN FETCH c.client u WHERE 1 = 1");
        if (clientId != null) {
            jpql.append(" AND u.id = :clientId");
        }
        if (statut != null) {
            jpql.append(" AND s.statut = :statut");
        }
        if (contratId != null) {
            jpql.append(" AND c.id = :contratId");
        }
        if (terme != null) {
            jpql.append(" AND (LOWER(s.numero) LIKE :motif OR LOWER(u.nom) LIKE :motif OR LOWER(u.prenom) LIKE :motif"
                    + " OR LOWER(CONCAT(u.prenom, ' ', u.nom)) LIKE :motif)");
        }
        jpql.append(" ORDER BY s.dateDeclaration DESC, s.id DESC");
        TypedQuery<Sinistre> requete = entityManager.createQuery(jpql.toString(), Sinistre.class);
        if (clientId != null) {
            requete.setParameter("clientId", clientId);
        }
        if (statut != null) {
            requete.setParameter("statut", statut);
        }
        if (contratId != null) {
            requete.setParameter("contratId", contratId);
        }
        if (terme != null) {
            String motif = terme.toLowerCase(Locale.ROOT).replace("\\", "").replace("%", "").replace("_", "");
            requete.setParameter("motif", "%" + motif + "%");
        }
        return requete.getResultList();
    }
}
