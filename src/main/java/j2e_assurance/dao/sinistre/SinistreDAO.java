package j2e_assurance.dao.sinistre;

import j2e_assurance.dao.GenericDAO;

import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.sinistre.Sinistre;
import j2e_assurance.model.sinistre.StatutSinistre;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.util.List;
import java.util.Locale;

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
                                + "ORDER BY s.dateDeclaration DESC, s.id DESC", Sinistre.class)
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
                                + "ORDER BY s.dateDeclaration DESC, s.id DESC", Sinistre.class)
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
                                + "ORDER BY s.dateDeclaration DESC, s.id DESC", Sinistre.class)
                .setParameter("contratId", contratId)
                .getResultList();
    }

    /**
     * Charge un sinistre avec son contrat et le client du contrat (lisibles après fermeture).
     *
     * @param id identifiant du sinistre
     * @return le sinistre, ou null s'il n'existe pas
     */
    public Sinistre trouverDetail(Long id) {
        return em.createQuery("SELECT s FROM Sinistre s JOIN FETCH s.contrat c JOIN FETCH c.client "
                        + "WHERE s.id = :id", Sinistre.class)
                .setParameter("id", id)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }

    /**
     * Recherche des sinistres, du plus récent au plus ancien, avec contrat et client chargés.
     * Chaque critère null est ignoré.
     *
     * @param clientId client propriétaire du contrat
     * @param statut statut recherché
     * @param contratId contrat concerné
     * @param terme partie du numéro du sinistre ou du nom du client (nom, prénom ou « prénom nom »),
     *              sans distinction de casse, comme la recherche des contrats
     * @return la liste des sinistres, éventuellement vide
     */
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
        TypedQuery<Sinistre> requete = em.createQuery(jpql.toString(), Sinistre.class);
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

    /**
     * Contrats actifs d'un client, sur lesquels il peut déclarer un sinistre.
     *
     * @param clientId identifiant du client
     * @return les contrats actifs, triés par numéro
     */
    public List<Contrat> contratsActifsDuClient(Long clientId) {
        return em.createQuery("SELECT c FROM Contrat c WHERE c.client.id = :clientId "
                        + "AND c.statut = :statut ORDER BY c.numero", Contrat.class)
                .setParameter("clientId", clientId)
                .setParameter("statut", StatutContrat.ACTIF)
                .getResultList();
    }

    /**
     * Charge un contrat avec son client.
     *
     * @param contratId identifiant du contrat
     * @return le contrat, ou null s'il n'existe pas
     */
    public Contrat trouverContrat(Long contratId) {
        return em.createQuery("SELECT c FROM Contrat c JOIN FETCH c.client WHERE c.id = :id", Contrat.class)
                .setParameter("id", contratId)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }
}
