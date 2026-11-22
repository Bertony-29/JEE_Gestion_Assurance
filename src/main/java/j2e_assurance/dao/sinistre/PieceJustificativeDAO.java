package j2e_assurance.dao.sinistre;

import j2e_assurance.dao.GenericDAO;

import j2e_assurance.model.sinistre.PieceJustificative;
import jakarta.persistence.EntityManager;

import java.util.List;

/**
 * DAO des pièces justificatives.
 */
public class PieceJustificativeDAO extends GenericDAO<PieceJustificative> {

    private final EntityManager em;

    public PieceJustificativeDAO(EntityManager em) {
        super(em, PieceJustificative.class);
        this.em = em;
    }

    /**
     * Récupère les pièces justificatives d'un sinistre.
     *
     * @param sinistreId identifiant du sinistre
     * @return la liste des pièces, éventuellement vide
     */
    public List<PieceJustificative> trouverParSinistre(Long sinistreId) {
        return em.createQuery(
                        "SELECT p FROM PieceJustificative p WHERE p.sinistre.id = :sinistreId "
                                + "ORDER BY p.dateAjout, p.id", PieceJustificative.class)
                .setParameter("sinistreId", sinistreId)
                .getResultList();
    }

    /**
     * Compte les pièces d'un sinistre.
     *
     * @param sinistreId identifiant du sinistre
     * @return le nombre de pièces
     */
    public long compterParSinistre(Long sinistreId) {
        return em.createQuery("SELECT COUNT(p) FROM PieceJustificative p WHERE p.sinistre.id = :sinistreId",
                        Long.class)
                .setParameter("sinistreId", sinistreId)
                .getSingleResult();
    }

    /**
     * Charge une pièce avec son sinistre, le contrat et le client (contrôle de propriété).
     *
     * @param pieceId identifiant de la pièce
     * @return la pièce, ou null si elle n'existe pas
     */
    public PieceJustificative trouverAvecProprietaire(Long pieceId) {
        return em.createQuery("SELECT p FROM PieceJustificative p JOIN FETCH p.sinistre s "
                        + "JOIN FETCH s.contrat c JOIN FETCH c.client WHERE p.id = :id", PieceJustificative.class)
                .setParameter("id", pieceId)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }
}
