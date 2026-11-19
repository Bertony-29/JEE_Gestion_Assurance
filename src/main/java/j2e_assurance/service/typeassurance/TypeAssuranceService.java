package j2e_assurance.service.typeassurance;

import j2e_assurance.dao.typeassurance.GarantieDAO;
import j2e_assurance.dao.typeassurance.TypeAssuranceDAO;
import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.PersistenceException;

import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Règles métier des types d'assurance et des garanties : unicité des noms et des codes,
 * association type et garanties, activation, suppression refusée quand la donnée est utilisée.
 * Un EntityManager par opération, fermé en fin d'opération ; chaque écriture tient dans une transaction.
 */
public class TypeAssuranceService {

    /** État SQL PostgreSQL d'une violation de clé étrangère. */
    static final String VIOLATION_CLE_ETRANGERE = "23503";
    /** État SQL PostgreSQL d'une violation d'unicité. */
    static final String VIOLATION_UNICITE = "23505";

    /** Issue d'une demande de suppression. */
    public enum Suppression {
        /** La donnée a été supprimée. */
        SUPPRIMEE,
        /** Aucune donnée ne porte cet identifiant. */
        INTROUVABLE,
        /** La donnée est utilisée (contrat, type d'assurance) : rien n'a été supprimé. */
        UTILISEE
    }

    /** @return tous les types, actifs ou non, triés par nom */
    public List<TypeAssurance> listerTypes() {
        return lire(em -> new TypeAssuranceDAO(em).trouverTousTries());
    }

    /**
     * @param id identifiant du type
     * @return le type avec ses garanties, ou null s'il n'existe pas
     */
    public TypeAssurance trouverType(Long id) {
        return lire(em -> new TypeAssuranceDAO(em).trouver(id));
    }

    /** @return toutes les garanties triées par nom */
    public List<Garantie> listerGaranties() {
        return lire(em -> new GarantieDAO(em).trouverToutesTriees());
    }

    /**
     * @param id identifiant de la garantie
     * @return la garantie, ou null si elle n'existe pas
     */
    public Garantie trouverGarantie(Long id) {
        return lire(em -> new GarantieDAO(em).trouver(id));
    }

    /**
     * Crée ou modifie un type à partir d'un formulaire déjà validé par {@link FormulaireTypeAssurance#valider()}.
     * Contrôle l'unicité du nom et du code, l'existence des garanties cochées et refuse de retirer une garantie
     * encore couverte par un contrat de ce type ; en cas d'erreur, rien n'est écrit.
     *
     * @param id identifiant du type modifié, ou null pour une création
     * @param formulaire saisie validée
     * @param erreurs reçoit les erreurs par champ
     * @return l'identifiant du type enregistré, ou null si une erreur a été rangée dans {@code erreurs}
     */
    public Long enregistrerType(Long id, FormulaireTypeAssurance formulaire, Map<String, String> erreurs) {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            TypeAssuranceDAO typeDAO = new TypeAssuranceDAO(em);
            String nom = formulaire.nomNettoye();
            String code = formulaire.codeNettoye();
            if (typeDAO.nomPrisParUnAutre(nom, id)) {
                erreurs.put("nom", "Un type d'assurance porte déjà ce nom.");
            }
            if (code != null && typeDAO.codePrisParUnAutre(code, id)) {
                erreurs.put("code", "Un type d'assurance porte déjà ce code.");
            }
            List<Garantie> garanties = new GarantieDAO(em).trouverParIds(formulaire.getGarantiesCochees());
            if (garanties.size() != formulaire.getGarantiesCochees().size()) {
                erreurs.put("garanties", "Une garantie cochée n'existe plus.");
            }
            TypeAssurance type = id == null ? new TypeAssurance() : typeDAO.trouver(id);
            if (type == null) {
                erreurs.put("id", "Ce type d'assurance n'existe plus.");
            } else if (id != null) {
                List<Long> retirees = type.getGaranties().stream()
                        .filter(g -> !garanties.contains(g)).map(Garantie::getId).toList();
                long contrats = retirees.isEmpty() ? 0 : typeDAO.compterContratsCouvrant(id, retirees);
                if (contrats > 0) {
                    erreurs.put("garanties", "Impossible de retirer une garantie encore couverte par "
                            + contrats + " contrat(s) de ce type.");
                }
            }
            if (!erreurs.isEmpty()) {
                return null;
            }
            tx.begin();
            type.setNom(nom);
            type.setDescription(formulaire.descriptionNettoyee());
            type.setPrixBase(formulaire.prixValide());
            type.setCode(code);
            type.setGaranties(new HashSet<>(garanties));
            if (id == null) {
                typeDAO.ajouter(type);
            }
            tx.commit();
            return type.getId();
        } catch (PersistenceException e) {
            annuler(tx);
            if (VIOLATION_UNICITE.equals(etatSql(e))) {
                erreurs.put("nom", "Un type d'assurance porte déjà ce nom ou ce code.");
                return null;
            }
            throw e;
        } finally {
            em.close();
        }
    }

    /**
     * Active ou désactive un type (un type désactivé n'est plus proposé pour un nouveau contrat).
     *
     * @param id identifiant du type
     * @param actif nouvel état
     * @return faux si le type n'existe pas
     */
    public boolean changerActivation(Long id, boolean actif) {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            TypeAssurance type = em.find(TypeAssurance.class, id);
            if (type == null) {
                tx.rollback();
                return false;
            }
            type.setActif(actif);
            tx.commit();
            return true;
        } catch (RuntimeException e) {
            annuler(tx);
            throw e;
        } finally {
            em.close();
        }
    }

    /**
     * Supprime un type et ses associations aux garanties ; refusé si un contrat l'utilise.
     *
     * @param id identifiant du type
     * @return l'issue de la demande
     */
    public Suppression supprimerType(Long id) {
        return supprimer(TypeAssurance.class, id);
    }

    /**
     * Crée ou modifie une garantie à partir d'un formulaire déjà validé par {@link FormulaireGarantie#valider()}.
     *
     * @param id identifiant de la garantie modifiée, ou null pour une création
     * @param formulaire saisie validée
     * @param erreurs reçoit les erreurs par champ
     * @return l'identifiant de la garantie enregistrée, ou null si une erreur a été rangée dans {@code erreurs}
     */
    public Long enregistrerGarantie(Long id, FormulaireGarantie formulaire, Map<String, String> erreurs) {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            GarantieDAO dao = new GarantieDAO(em);
            String nom = formulaire.nomNettoye();
            if (dao.nomPrisParUneAutre(nom, id)) {
                erreurs.put("nom", "Une garantie porte déjà ce nom.");
            }
            Garantie garantie = id == null ? new Garantie() : dao.trouver(id);
            if (garantie == null) {
                erreurs.put("id", "Cette garantie n'existe plus.");
            }
            if (!erreurs.isEmpty()) {
                return null;
            }
            tx.begin();
            garantie.setNom(nom);
            garantie.setDescription(formulaire.descriptionNettoyee());
            if (id == null) {
                dao.ajouter(garantie);
            }
            tx.commit();
            return garantie.getId();
        } catch (PersistenceException e) {
            annuler(tx);
            if (VIOLATION_UNICITE.equals(etatSql(e))) {
                erreurs.put("nom", "Une garantie porte déjà ce nom.");
                return null;
            }
            throw e;
        } finally {
            em.close();
        }
    }

    /**
     * Supprime une garantie ; refusé si un type d'assurance la propose ou si un contrat la couvre
     * (la base refuse par clé étrangère, le refus est traduit ici).
     *
     * @param id identifiant de la garantie
     * @return l'issue de la demande
     */
    public Suppression supprimerGarantie(Long id) {
        return supprimer(Garantie.class, id);
    }

    /**
     * Cherche l'état SQL d'une erreur de persistance dans la chaîne de ses causes.
     *
     * @param erreur erreur levée par JPA
     * @return l'état SQL (ex : 23503), ou null s'il n'y en a pas
     */
    static String etatSql(Throwable erreur) {
        for (Throwable cause = erreur; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && sql.getSQLState() != null) {
                return sql.getSQLState();
            }
        }
        return null;
    }

    private <T> Suppression supprimer(Class<T> classe, Long id) {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            T entite = em.find(classe, id);
            if (entite == null) {
                tx.rollback();
                return Suppression.INTROUVABLE;
            }
            em.remove(entite);
            tx.commit();
            return Suppression.SUPPRIMEE;
        } catch (PersistenceException e) {
            annuler(tx);
            if (VIOLATION_CLE_ETRANGERE.equals(etatSql(e))) {
                return Suppression.UTILISEE;
            }
            throw e;
        } finally {
            em.close();
        }
    }

    private static <R> R lire(Function<EntityManager, R> lecture) {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            return lecture.apply(em);
        } finally {
            em.close();
        }
    }

    private static void annuler(EntityTransaction tx) {
        if (tx.isActive()) {
            tx.rollback();
        }
    }
}
