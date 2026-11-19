package j2e_assurance.dao.contrat;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import j2e_assurance.dao.GenericDAO;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.utilisateur.Utilisateur;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Accès aux contrats en base. Les lectures chargent d'emblée le client et le type
 * (et les garanties pour le détail) afin que les vues n'aient rien à charger ensuite.
 */
public class ContratDAO extends GenericDAO<Contrat> {

    private static final String SELECT_LISTE = "SELECT c FROM Contrat c"
            + " JOIN FETCH c.client cl JOIN FETCH c.typeAssurance t";

    private static final String SELECT_DETAIL = "SELECT DISTINCT c FROM Contrat c"
            + " JOIN FETCH c.client JOIN FETCH c.typeAssurance LEFT JOIN FETCH c.garanties";

    private final EntityManager em;

    /**
     * @param em gestionnaire d'entités de la requête en cours
     */
    public ContratDAO(EntityManager em) {
        super(em, Contrat.class);
        this.em = em;
    }

    /**
     * Recherche multicritère ; chaque critère null ou vide est ignoré.
     *
     * @param terme    morceau du numéro, du nom ou du prénom du client
     * @param statut   statut exact
     * @param typeId   identifiant du type d'assurance
     * @param clientId identifiant du client
     * @return les contrats trouvés, les plus récents d'abord
     */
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
        TypedQuery<Contrat> requete = em.createQuery(jpql.toString(), Contrat.class);
        parametres.forEach(requete::setParameter);
        return requete.getResultList();
    }

    /**
     * Contrat avec son client, son type et ses garanties.
     *
     * @param id identifiant du contrat
     * @return le contrat, ou vide s'il n'existe pas
     */
    public Optional<Contrat> trouverDetail(Long id) {
        return em.createQuery(SELECT_DETAIL + " WHERE c.id = :id", Contrat.class)
                .setParameter("id", id)
                .getResultStream().findFirst();
    }

    /**
     * Contrat d'un client donné (contrôle de propriété dans la requête).
     *
     * @param id       identifiant du contrat
     * @param clientId identifiant du client connecté
     * @return le contrat, ou vide s'il n'existe pas ou appartient à un autre client
     */
    public Optional<Contrat> trouverDetailPourClient(Long id, Long clientId) {
        return em.createQuery(SELECT_DETAIL + " WHERE c.id = :id AND c.client.id = :clientId", Contrat.class)
                .setParameter("id", id)
                .setParameter("clientId", clientId)
                .getResultStream().findFirst();
    }

    /**
     * @param clientId identifiant du client
     * @return ses contrats, les plus récents d'abord
     */
    public List<Contrat> trouverParClient(Long clientId) {
        return rechercher(null, null, null, clientId);
    }

    /**
     * @param contratId identifiant d'un contrat
     * @return le contrat qui le renouvelle, ou vide s'il n'a pas été renouvelé
     */
    public Optional<Contrat> trouverRenouvellement(Long contratId) {
        return em.createQuery("SELECT c FROM Contrat c WHERE c.contratPrecedent.id = :id", Contrat.class)
                .setParameter("id", contratId)
                .getResultStream().findFirst();
    }

    /**
     * @param numero numéro à tester (casse ignorée)
     * @return vrai si un contrat porte déjà ce numéro
     */
    public boolean numeroExiste(String numero) {
        Long total = em.createQuery(
                        "SELECT COUNT(c) FROM Contrat c WHERE UPPER(c.numero) = :numero", Long.class)
                .setParameter("numero", numero.trim().toUpperCase(Locale.ROOT))
                .getSingleResult();
        return total > 0;
    }

    /**
     * @return les comptes actifs de rôle CLIENT, triés par nom puis prénom
     */
    public List<Utilisateur> clientsActifs() {
        return em.createQuery("SELECT u FROM Utilisateur u JOIN FETCH u.role r"
                        + " WHERE u.actif = true AND r.libelle = 'CLIENT' ORDER BY u.nom, u.prenom", Utilisateur.class)
                .getResultList();
    }

    /**
     * @param clientId identifiant saisi
     * @return le compte s'il est actif et de rôle CLIENT, sinon vide
     */
    public Optional<Utilisateur> trouverClientActif(Long clientId) {
        return em.createQuery("SELECT u FROM Utilisateur u JOIN FETCH u.role r"
                        + " WHERE u.id = :id AND u.actif = true AND r.libelle = 'CLIENT'", Utilisateur.class)
                .setParameter("id", clientId)
                .getResultStream().findFirst();
    }
}
