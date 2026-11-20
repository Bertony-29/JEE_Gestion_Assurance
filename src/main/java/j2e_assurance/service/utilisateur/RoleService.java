package j2e_assurance.service.utilisateur;

import j2e_assurance.dao.utilisateur.RoleDAO;
import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.utilisateur.Role;
import j2e_assurance.service.AuthService;
import j2e_assurance.util.JPAUtil;
import j2e_assurance.util.SessionUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.PersistenceException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Gestion des rôles par l'administrateur. CLIENT, AGENT et ADMIN sont protégés (ni renommés ni
 * supprimés) ; un rôle ne se supprime que s'il n'a plus aucun utilisateur.
 */
public class RoleService {

    /** Rôles indispensables à l'application. */
    public static final Set<String> ROLES_PROTEGES = Set.of(SessionUtil.CLIENT, SessionUtil.AGENT, SessionUtil.ADMIN);

    /** Avertissement ajouté au message de création d'un rôle : aucun espace n'est associé aux rôles créés. */
    public static final String AVERTISSEMENT_ROLE_SANS_ESPACE =
            "Un compte portant ce rôle ne pourra pas se connecter tant qu'aucun espace ne lui est associé.";

    private static final Pattern LIBELLE = Pattern.compile("[A-Z][A-Z0-9_]{1,49}");

    /**
     * Un rôle et son nombre d'utilisateurs, pour la liste de l'administrateur.
     */
    public static final class RoleResume {
        private final Role role;
        private final long nombreUtilisateurs;

        RoleResume(Role role, long nombreUtilisateurs) {
            this.role = role;
            this.nombreUtilisateurs = nombreUtilisateurs;
        }

        /** @return identifiant du rôle */
        public Long getId() { return role.getId(); }
        /** @return libellé du rôle */
        public String getLibelle() { return role.getLibelle(); }
        /** @return nombre d'utilisateurs portant ce rôle */
        public long getNombreUtilisateurs() { return nombreUtilisateurs; }
        /** @return {@code true} pour CLIENT, AGENT et ADMIN */
        public boolean isProtege() { return estProtege(role.getLibelle()); }
        /** @return {@code true} si le rôle peut être supprimé */
        public boolean isSupprimable() { return !isProtege() && nombreUtilisateurs == 0; }
    }

    /**
     * Indique si un rôle est protégé.
     *
     * @param libelle libellé du rôle
     * @return {@code true} pour CLIENT, AGENT et ADMIN
     */
    public static boolean estProtege(String libelle) {
        return ROLES_PROTEGES.contains(libelle);
    }

    /**
     * Valide un libellé de rôle : mis en majuscules, lettres, chiffres et {@code _}, 2 à 50 caractères,
     * commençant par une lettre.
     *
     * @param valeur  saisie brute
     * @param champ   clé de l'erreur
     * @param erreurs reçoit un message en cas d'erreur
     * @return le libellé normalisé, ou {@code null} s'il est invalide
     */
    public static String validerLibelle(String valeur, String champ, Map<String, String> erreurs) {
        if (valeur == null || valeur.isBlank()) {
            erreurs.put(champ, "Ce champ est obligatoire.");
            return null;
        }
        String libelle = valeur.trim().toUpperCase(Locale.ROOT);
        if (!LIBELLE.matcher(libelle).matches()) {
            erreurs.put(champ, "Le libellé doit faire 2 à 50 caractères : lettres sans accent, chiffres ou _,"
                    + " en commençant par une lettre.");
            return null;
        }
        return libelle;
    }

    /**
     * Tous les rôles triés par libellé.
     *
     * @return les rôles
     */
    public List<Role> lister() {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            return new RoleDAO(em).listerTries();
        } finally {
            em.close();
        }
    }

    /**
     * Tous les rôles avec leur nombre d'utilisateurs.
     *
     * @return les résumés, triés par libellé
     */
    public List<RoleResume> listerAvecNombre() {
        EntityManager em = JPAUtil.getEntityManager();
        try {
            List<RoleResume> resumes = new ArrayList<>();
            for (Object[] ligne : new RoleDAO(em).listerAvecNombreUtilisateurs()) {
                resumes.add(new RoleResume((Role) ligne[0], (Long) ligne[1]));
            }
            return resumes;
        } finally {
            em.close();
        }
    }

    /**
     * Crée un rôle (libellé déjà validé).
     *
     * @param libelle libellé normalisé
     * @throws RegleMetierException si le libellé existe déjà
     */
    public void creer(String libelle) {
        ecrire(em -> {
            RoleDAO dao = new RoleDAO(em);
            exigerLibelleLibre(dao, libelle);
            dao.ajouter(new Role(libelle));
        });
    }

    /**
     * Renomme un rôle non protégé (libellé déjà validé).
     *
     * @param id      rôle renommé
     * @param libelle nouveau libellé normalisé
     * @throws RegleMetierException si le rôle est protégé, inconnu, ou si le libellé est pris
     */
    public void renommer(Long id, String libelle) {
        ecrire(em -> {
            RoleDAO dao = new RoleDAO(em);
            Role role = modifiable(dao.trouver(id));
            if (libelle.equals(role.getLibelle())) {
                return;
            }
            if (estProtege(libelle)) {
                throw new RegleMetierException("Ce libellé est réservé.");
            }
            exigerLibelleLibre(dao, libelle);
            role.setLibelle(libelle);
        });
    }

    /**
     * Supprime un rôle non protégé qui n'a aucun utilisateur.
     *
     * @param id rôle supprimé
     * @throws RegleMetierException si le rôle est protégé, inconnu ou encore utilisé
     */
    public void supprimer(Long id) {
        ecrire(em -> {
            RoleDAO dao = new RoleDAO(em);
            Role role = modifiable(dao.trouver(id));
            if (dao.compterUtilisateurs(id) > 0) {
                throw new RegleMetierException("Ce rôle est encore attribué à des utilisateurs.");
            }
            em.remove(role);
        });
    }

    private static Role modifiable(Role role) {
        if (role == null) {
            throw new RegleMetierException("Ce rôle n'existe pas.");
        }
        if (estProtege(role.getLibelle())) {
            throw new RegleMetierException("Le rôle " + role.getLibelle() + " est protégé.");
        }
        return role;
    }

    private static void exigerLibelleLibre(RoleDAO dao, String libelle) {
        if (dao.trouverParLibelle(libelle).isPresent()) {
            throw new RegleMetierException("Ce rôle existe déjà.");
        }
    }

    private interface Ecriture {
        void appliquer(EntityManager em);
    }

    private static void ecrire(Ecriture ecriture) {
        EntityManager em = JPAUtil.getEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();
            ecriture.appliquer(em);
            transaction.commit();
        } catch (PersistenceException e) {
            if (transaction.isActive()) {
                transaction.rollback();
            }
            if (AuthService.estViolationUnicite(e)) {
                throw new RegleMetierException("Ce rôle existe déjà.");
            }
            throw e;
        } catch (RuntimeException e) {
            if (transaction.isActive()) {
                transaction.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }
}
