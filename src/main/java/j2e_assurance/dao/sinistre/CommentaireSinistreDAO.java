package j2e_assurance.dao.sinistre;

import j2e_assurance.dao.GenericDAO;

import j2e_assurance.model.sinistre.CommentaireSinistre;
import jakarta.persistence.EntityManager;

import java.util.Collection;
import java.util.List;

/**
 * DAO des commentaires de sinistre.
 */
public class CommentaireSinistreDAO extends GenericDAO<CommentaireSinistre> {

    private final EntityManager em;

    public CommentaireSinistreDAO(EntityManager em) {
        super(em, CommentaireSinistre.class);
        this.em = em;
    }

    /**
     * Récupère les commentaires d'un sinistre, du plus ancien au plus récent.
     *
     * @param sinistreId identifiant du sinistre
     * @return la liste des commentaires, éventuellement vide
     */
    public List<CommentaireSinistre> trouverParSinistre(Long sinistreId) {
        return em.createQuery(
                        "SELECT c FROM CommentaireSinistre c JOIN FETCH c.auteur WHERE c.sinistre.id = :sinistreId "
                                + "ORDER BY c.dateCreation, c.id", CommentaireSinistre.class)
                .setParameter("sinistreId", sinistreId)
                .getResultList();
    }

    /**
     * Commentaires écrits par quelqu'un d'autre que le client du sinistre, c'est-à-dire par un agent
     * (changement de statut, indemnisation ou commentaire d'agent), du plus ancien au plus récent.
     *
     * @param sinistreIds sinistres visés (non vide)
     * @return des lignes {@code [identifiant du sinistre, prénom de l'auteur, nom de l'auteur]}
     */
    public List<Object[]> interventionsAgents(Collection<Long> sinistreIds) {
        return em.createQuery(
                        "SELECT c.sinistre.id, a.prenom, a.nom FROM CommentaireSinistre c JOIN c.auteur a "
                                + "WHERE c.sinistre.id IN :ids AND a.id <> c.sinistre.contrat.client.id "
                                + "ORDER BY c.dateCreation, c.id", Object[].class)
                .setParameter("ids", sinistreIds)
                .getResultList();
    }
}