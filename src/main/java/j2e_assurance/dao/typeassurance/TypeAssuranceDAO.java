package j2e_assurance.dao.typeassurance;

import j2e_assurance.dao.GenericDAO;
import j2e_assurance.model.typeassurance.TypeAssurance;
import jakarta.persistence.EntityManager;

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
}
