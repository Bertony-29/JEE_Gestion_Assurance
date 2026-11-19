package j2e_assurance.dao.sinistre;

import j2e_assurance.dao.GenericDAO;

import j2e_assurance.model.sinistre.Sinistre;
import j2e_assurance.model.sinistre.StatutSinistre;
import jakarta.persistence.EntityManager;

import java.util.List;

/**
 * DAO des sinistres : CRUD hérité de {@link GenericDAO}
 * et requêtes spécifiques aux sinistres.
 */
public class SinistreDAO extends GenericDAO<Sinistre> {

    private final EntityManager em;

    public SinistreDAO(EntityManager em) {
        super(em, Sinistre.class);
        this.em = em;
    }

    /**
     * Recherche un sinistre par son numéro.
     *
     * @param numero le numéro du sinistre
     * @return le sinistre trouvé, ou null s'il n'existe pas
     */
    public Sinistre trouverParNumero(String numero) {
        return em.createQuery("SELECT s FROM Sinistre s WHERE s.numero = :numero", Sinistre.class)
                .setParameter("numero", numero)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }

    /**
     * Récupère les sinistres d'un client, du plus récent au plus ancien.
     *
     * @param clientId identifiant du client
     * @return la liste des sinistres, éventuellement vide
     */
    public List<Sinistre> trouverParClient(Long clientId) {
        return em.createQuery(
                        "SELECT s FROM Sinistre s WHERE s.contrat.client.id = :clientId "
                                + "ORDER BY s.dateDeclaration DESC", Sinistre.class)
                .setParameter("clientId", clientId)
                .getResultList();
    }

    /**
     * Récupère les sinistres ayant un statut donné.
     *
     * @param statut le statut recherché
     * @return la liste des sinistres, éventuellement vide
     */
    public List<Sinistre> trouverParStatut(StatutSinistre statut) {
        return em.createQuery(
                        "SELECT s FROM Sinistre s WHERE s.statut = :statut "
                                + "ORDER BY s.dateDeclaration DESC", Sinistre.class)
                .setParameter("statut", statut)
                .getResultList();
    }

    /**
     * Récupère les sinistres rattachés à un contrat.
     *
     * @param contratId identifiant du contrat
     * @return la liste des sinistres, éventuellement vide
     */
    public List<Sinistre> trouverParContrat(Long contratId) {
        return em.createQuery(
                        "SELECT s FROM Sinistre s WHERE s.contrat.id = :contratId "
                                + "ORDER BY s.dateDeclaration DESC", Sinistre.class)
                .setParameter("contratId", contratId)
                .getResultList();
    }
}