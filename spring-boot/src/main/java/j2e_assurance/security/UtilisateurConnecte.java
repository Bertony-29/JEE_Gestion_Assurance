package j2e_assurance.security;

import java.io.Serializable;
import java.util.List;
import java.util.Set;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Utilisateur connecté, rangé dans la session par Spring Security (principal de l'authentification).
 *
 * <p>Remplace les attributs de session {@code utilisateurId}, {@code role}, {@code prenom} et {@code nom} de la
 * version J2EE. Les contrôleurs le reçoivent par {@code @AuthenticationPrincipal UtilisateurConnecte moi}.</p>
 *
 * @param id     identifiant de l'utilisateur
 * @param role   libellé du rôle ({@link #CLIENT}, {@link #AGENT} ou {@link #ADMIN})
 * @param prenom prénom affiché dans le menu
 * @param nom    nom de famille
 */
public record UtilisateurConnecte(Long id, String role, String prenom, String nom) implements Serializable {

    /** Rôle d'un client. */
    public static final String CLIENT = "CLIENT";
    /** Rôle d'un agent. */
    public static final String AGENT = "AGENT";
    /** Rôle d'un administrateur. */
    public static final String ADMIN = "ADMIN";
    /** Rôles qui ont un espace dans l'application. */
    public static final Set<String> ROLES_CONNUS = Set.of(CLIENT, AGENT, ADMIN);

    /**
     * Autorité Spring Security correspondant au rôle ({@code ROLE_ADMIN} par exemple).
     *
     * @return la liste d'une seule autorité
     */
    public List<GrantedAuthority> autorites() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    /**
     * Indique si l'utilisateur porte l'un des rôles donnés.
     *
     * @param roles rôles acceptés
     * @return {@code true} si son rôle est dans la liste
     */
    public boolean aUnRole(String... roles) {
        for (String r : roles) {
            if (r.equals(role)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Copie avec un autre rôle (rôle changé par un administrateur pendant la session).
     *
     * @param nouveauRole nouveau libellé
     * @return le nouvel utilisateur connecté
     */
    public UtilisateurConnecte avecRole(String nouveauRole) {
        return new UtilisateurConnecte(id, nouveauRole, prenom, nom);
    }

    /**
     * Copie avec un autre prénom et un autre nom (profil modifié).
     *
     * @param nouveauPrenom prénom
     * @param nouveauNom    nom
     * @return le nouvel utilisateur connecté
     */
    public UtilisateurConnecte avecIdentite(String nouveauPrenom, String nouveauNom) {
        return new UtilisateurConnecte(id, role, nouveauPrenom, nouveauNom);
    }

    /**
     * Adresse d'accueil d'un rôle, relative au chemin de contexte.
     *
     * @param role libellé du rôle
     * @return {@code /admin}, {@code /agent}, {@code /espace-client}, ou {@code /connexion} pour un rôle inconnu
     */
    public static String accueil(String role) {
        if (ADMIN.equals(role)) {
            return "/admin";
        }
        if (AGENT.equals(role)) {
            return "/agent";
        }
        if (CLIENT.equals(role)) {
            return "/espace-client";
        }
        return "/connexion";
    }
}
