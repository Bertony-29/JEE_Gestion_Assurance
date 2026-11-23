package j2e_assurance.service.utilisateur;

import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.utilisateur.Role;
import j2e_assurance.repository.utilisateur.RoleRepository;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.AuthService;
import jakarta.persistence.PersistenceException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gestion des rôles par l'administrateur. CLIENT, AGENT et ADMIN sont protégés (ni renommés ni
 * supprimés) ; un rôle ne se supprime que s'il n'a plus aucun utilisateur.
 */
@Service
public class RoleService {

    /** Rôles indispensables à l'application. */
    public static final Set<String> ROLES_PROTEGES =
            Set.of(UtilisateurConnecte.CLIENT, UtilisateurConnecte.AGENT, UtilisateurConnecte.ADMIN);

    /** Avertissement ajouté au message de création d'un rôle : aucun espace n'est associé aux rôles créés. */
    public static final String AVERTISSEMENT_ROLE_SANS_ESPACE =
            "Un compte portant ce rôle ne pourra pas se connecter tant qu'aucun espace ne lui est associé.";

    private static final String ROLE_EXISTANT = "Ce rôle existe déjà.";

    private static final Pattern LIBELLE = Pattern.compile("[A-Z][A-Z0-9_]{1,49}");

    private final RoleRepository roles;

    /**
     * @param roles dépôt des rôles
     */
    public RoleService(RoleRepository roles) {
        this.roles = roles;
    }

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
    @Transactional(readOnly = true)
    public List<Role> lister() {
        return roles.listerTries();
    }

    /**
     * Tous les rôles avec leur nombre d'utilisateurs.
     *
     * @return les résumés, triés par libellé
     */
    @Transactional(readOnly = true)
    public List<RoleResume> listerAvecNombre() {
        List<RoleResume> resumes = new ArrayList<>();
        for (Object[] ligne : roles.listerAvecNombreUtilisateurs()) {
            resumes.add(new RoleResume((Role) ligne[0], (Long) ligne[1]));
        }
        return resumes;
    }

    /**
     * Crée un rôle (libellé déjà validé).
     *
     * @param libelle libellé normalisé
     * @throws RegleMetierException si le libellé existe déjà
     */
    @Transactional
    public void creer(String libelle) {
        exigerLibelleLibre(libelle);
        enregistrer(new Role(libelle));
    }

    /**
     * Renomme un rôle non protégé (libellé déjà validé).
     *
     * @param id      rôle renommé
     * @param libelle nouveau libellé normalisé
     * @throws RegleMetierException si le rôle est protégé, inconnu, ou si le libellé est pris
     */
    @Transactional
    public void renommer(Long id, String libelle) {
        Role role = modifiable(roles.findById(id).orElse(null));
        if (libelle.equals(role.getLibelle())) {
            return;
        }
        if (estProtege(libelle)) {
            throw new RegleMetierException("Ce libellé est réservé.");
        }
        exigerLibelleLibre(libelle);
        role.setLibelle(libelle);
        enregistrer(role);
    }

    /**
     * Supprime un rôle non protégé qui n'a aucun utilisateur.
     *
     * @param id rôle supprimé
     * @throws RegleMetierException si le rôle est protégé, inconnu ou encore utilisé
     */
    @Transactional
    public void supprimer(Long id) {
        Role role = modifiable(roles.findById(id).orElse(null));
        if (roles.compterUtilisateurs(id) > 0) {
            throw new RegleMetierException("Ce rôle est encore attribué à des utilisateurs.");
        }
        roles.delete(role);
    }

    /**
     * Écrit le rôle tout de suite : un libellé pris entre-temps par une autre transaction (contrainte d'unicité)
     * donne le même message qu'un doublon détecté avant l'écriture.
     */
    private void enregistrer(Role role) {
        try {
            roles.saveAndFlush(role);
        } catch (PersistenceException | DataAccessException e) {
            if (AuthService.estViolationUnicite(e)) {
                throw new RegleMetierException(ROLE_EXISTANT);
            }
            throw e;
        }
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

    private void exigerLibelleLibre(String libelle) {
        if (roles.trouverParLibelle(libelle).isPresent()) {
            throw new RegleMetierException(ROLE_EXISTANT);
        }
    }
}
