package j2e_assurance.dao.contrat;

import jakarta.persistence.EntityManager;
import j2e_assurance.dao.GenericDAO;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Accès aux contrats et requêtes propres au module P3. */
public class ContratDAO extends GenericDAO<Contrat> {
    private final EntityManager entityManager;

    public ContratDAO(EntityManager entityManager) {
        super(entityManager, Contrat.class);
        this.entityManager = entityManager;
    }

    public Optional<Contrat> trouverParNumero(String numero) {
        if (numero == null || numero.isBlank()) return Optional.empty();
        return entityManager.createQuery(
                        "SELECT c FROM Contrat c WHERE UPPER(c.numero) = :numero", Contrat.class)
                .setParameter("numero", numero.trim().toUpperCase(Locale.ROOT))
                .getResultStream().findFirst();
    }

    public boolean numeroExiste(String numero) {
        if (numero == null || numero.isBlank()) return false;
        Long total = entityManager.createQuery(
                        "SELECT COUNT(c) FROM Contrat c WHERE UPPER(c.numero) = :numero", Long.class)
                .setParameter("numero", numero.trim().toUpperCase(Locale.ROOT))
                .getSingleResult();
        return total > 0;
    }

    public List<Contrat> trouverParClient(Long clientId) {
        return entityManager.createQuery(
                        "SELECT c FROM Contrat c WHERE c.client.id = :clientId " +
                                "ORDER BY c.dateDebut DESC", Contrat.class)
                .setParameter("clientId", clientId).getResultList();
    }

    public List<Contrat> trouverParStatut(StatutContrat statut) {
        return entityManager.createQuery(
                        "SELECT c FROM Contrat c WHERE c.statut = :statut " +
                                "ORDER BY c.dateFin ASC", Contrat.class)
                .setParameter("statut", statut).getResultList();
    }

    public List<Contrat> rechercher(String terme) {
        if (terme == null || terme.isBlank()) return trouverTous();
        String motif = "%" + terme.trim().toLowerCase(Locale.ROOT) + "%";
        return entityManager.createQuery(
                        "SELECT c FROM Contrat c WHERE LOWER(c.numero) LIKE :motif " +
                                "OR LOWER(c.client.nom) LIKE :motif " +
                                "OR LOWER(c.client.prenom) LIKE :motif " +
                                "ORDER BY c.dateDebut DESC", Contrat.class)
                .setParameter("motif", motif).getResultList();
    }
}
