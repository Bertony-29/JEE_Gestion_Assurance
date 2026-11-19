package j2e_assurance.dao.typeassurance;

import j2e_assurance.dao.GenericDAO;
import j2e_assurance.model.typeassurance.Garantie;
import jakarta.persistence.EntityManager;

import java.util.List;

/**
 * DAO des garanties.
 * Hérite du CRUD de GenericDAO et ajoute les recherches propres aux garanties.
 * Les transactions sont gérées par l'appelant (la servlet).
 */
public class GarantieDAO extends GenericDAO<Garantie> {

    private final EntityManager em;

    public GarantieDAO(EntityManager em) {
        super(em, Garantie.class);
        this.em = em;
    }

    /** Toutes les garanties, triées par nom (pour les listes et cases à cocher). */
    public List<Garantie> trouverToutesTriees() {
        return em.createQuery("SELECT g FROM Garantie g ORDER BY g.nom", Garantie.class)
                .getResultList();
    }

    /**
     * Recherche une garantie par son nom exact.
     *
     * @return la garantie, ou null si elle n'existe pas
     */
    public Garantie trouverParNom(String nom) {
        return em.createQuery("SELECT g FROM Garantie g WHERE g.nom = :nom", Garantie.class)
                .setParameter("nom", nom)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }

    /** Vrai si une autre garantie porte déjà ce nom (pour valider les formulaires). */
    public boolean nomExisteDeja(String nom) {
        return trouverParNom(nom) != null;
    }

    /**
     * Vrai si au moins un type d'assurance propose cette garantie.
     * À vérifier avant une suppression : la base la refuserait de toute façon.
     */
    public boolean estUtilisee(Long garantieId) {
        Long nb = em.createQuery(
                        "SELECT COUNT(t) FROM TypeAssurance t JOIN t.garanties g WHERE g.id = :id",
                        Long.class)
                .setParameter("id", garantieId)
                .getSingleResult();
        return nb > 0;
    }
}
