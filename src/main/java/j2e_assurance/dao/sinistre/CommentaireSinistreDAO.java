package j2e_assurance.dao.sinistre;

import j2e_assurance.dao.GenericDAO;

import j2e_assurance.model.sinistre.CommentaireSinistre;
import jakarta.persistence.EntityManager;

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
}