package j2e_assurance.dao.typeassurance;

import j2e_assurance.dao.GenericDAO;
import j2e_assurance.model.typeassurance.Garantie;
import jakarta.persistence.EntityManager;

import java.util.Collection;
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

    /**
     * Vrai si une garantie autre que celle indiquée porte déjà ce nom, sans tenir compte de la casse.
     *
     * @param nom nom saisi
     * @param idExclu identifiant de la garantie modifiée, ou null en création
     * @return vrai si le nom est déjà pris
     */
    public boolean nomPrisParUneAutre(String nom, Long idExclu) {
        Long nb = em.createQuery("SELECT COUNT(g) FROM Garantie g WHERE LOWER(g.nom) = LOWER(:nom)"
                        + " AND g.id <> :id", Long.class)
                .setParameter("nom", nom)
                .setParameter("id", idExclu == null ? -1L : idExclu)
                .getSingleResult();
        return nb > 0;
    }

    /**
     * Garanties dont l'identifiant figure dans la liste (cases cochées d'un formulaire).
     *
     * @param ids identifiants recherchés, éventuellement vide
     * @return les garanties trouvées ; un identifiant inconnu est simplement absent
     */
    public List<Garantie> trouverParIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return em.createQuery("SELECT g FROM Garantie g WHERE g.id IN :ids ORDER BY g.nom", Garantie.class)
                .setParameter("ids", ids)
                .getResultList();
    }
}
