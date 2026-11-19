package j2e_assurance.dao.typeassurance;

import j2e_assurance.dao.GenericDAO;
import j2e_assurance.model.typeassurance.TypeAssurance;
import jakarta.persistence.EntityManager;

import java.util.Collection;
import java.util.List;

/**
 * DAO des types d'assurance.
 * Hérite du CRUD de GenericDAO (trouver, ajouter, modifier, supprimer, trouverTous)
 * et ajoute les recherches propres aux types d'assurance.
 *
 * Comme GenericDAO, il ne gère pas les transactions : c'est l'appelant
 * (la servlet) qui fait begin() / commit() autour des écritures.
 */
public class TypeAssuranceDAO extends GenericDAO<TypeAssurance> {

    /** GenericDAO garde son EntityManager en private : on garde notre propre référence. */
    private final EntityManager em;

    public TypeAssuranceDAO(EntityManager em) {
        super(em, TypeAssurance.class);
        this.em = em;
    }

    /**
     * Types encore proposés aux clients, triés par nom.
     * Utile pour P3 (choix du type à la création d'un contrat).
     */
    public List<TypeAssurance> trouverActifs() {
        return em.createQuery(
                        "SELECT t FROM TypeAssurance t WHERE t.actif = true ORDER BY t.nom",
                        TypeAssurance.class)
                .getResultList();
    }

    /**
     * Recherche un type par son nom exact.
     *
     * @return le type, ou null s'il n'existe pas
     */
    public TypeAssurance trouverParNom(String nom) {
        return em.createQuery(
                        "SELECT t FROM TypeAssurance t WHERE t.nom = :nom",
                        TypeAssurance.class)
                .setParameter("nom", nom)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }

    /** Vrai si un autre type porte déjà ce nom (pour valider les formulaires). */
    public boolean nomExisteDeja(String nom) {
        return trouverParNom(nom) != null;
    }

    /**
     * Tous les types, actifs ou non, triés par nom (liste de l'administrateur).
     *
     * @return la liste, éventuellement vide
     */
    public List<TypeAssurance> trouverTousTries() {
        return em.createQuery("SELECT t FROM TypeAssurance t ORDER BY t.nom", TypeAssurance.class)
                .getResultList();
    }

    /**
     * Recherche un type par son code stable.
     *
     * @param code code exact (ex : AUTO)
     * @return le type, ou null s'il n'existe pas
     */
    public TypeAssurance trouverParCode(String code) {
        return em.createQuery("SELECT t FROM TypeAssurance t WHERE t.code = :code", TypeAssurance.class)
                .setParameter("code", code)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }

    /**
     * Vrai si un type autre que celui indiqué porte déjà ce nom, sans tenir compte de la casse.
     *
     * @param nom nom saisi
     * @param idExclu identifiant du type modifié, ou null en création
     * @return vrai si le nom est déjà pris
     */
    public boolean nomPrisParUnAutre(String nom, Long idExclu) {
        Long nb = em.createQuery("SELECT COUNT(t) FROM TypeAssurance t WHERE LOWER(t.nom) = LOWER(:nom)"
                        + " AND t.id <> :id", Long.class)
                .setParameter("nom", nom)
                .setParameter("id", idExclu == null ? -1L : idExclu)
                .getSingleResult();
        return nb > 0;
    }

    /**
     * Nombre de contrats de ce type qui couvrent au moins une des garanties indiquées.
     *
     * @param typeId identifiant du type
     * @param garantieIds identifiants des garanties (non vide)
     * @return le nombre de contrats distincts
     */
    public long compterContratsCouvrant(Long typeId, Collection<Long> garantieIds) {
        return em.createQuery("SELECT COUNT(DISTINCT c) FROM Contrat c JOIN c.garanties g"
                        + " WHERE c.typeAssurance.id = :type AND g.id IN :garanties", Long.class)
                .setParameter("type", typeId)
                .setParameter("garanties", garantieIds)
                .getSingleResult();
    }

    /**
     * Vrai si un type autre que celui indiqué porte déjà ce code.
     *
     * @param code code saisi (déjà en majuscules)
     * @param idExclu identifiant du type modifié, ou null en création
     * @return vrai si le code est déjà pris
     */
    public boolean codePrisParUnAutre(String code, Long idExclu) {
        Long nb = em.createQuery("SELECT COUNT(t) FROM TypeAssurance t WHERE t.code = :code"
                        + " AND t.id <> :id", Long.class)
                .setParameter("code", code)
                .setParameter("id", idExclu == null ? -1L : idExclu)
                .getSingleResult();
        return nb > 0;
    }
}
