package j2e_assurance.security;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.server.ResponseStatusException;

/**
 * Contrôles de rôle faits dans les contrôleurs, au même endroit que dans les servlets J2EE.
 *
 * <p>La chaîne de sécurité ({@code SecurityConfig}) applique les règles par préfixe d'adresse. Les règles plus fines
 * (un ADMIN peut lire un contrat mais pas le modifier) restent dans le contrôleur, après la lecture de l'objet : un
 * contrat absent donne 404 avant qu'un rôle insuffisant ne donne 403, comme avant.</p>
 */
public final class Acces {

    private Acces() {
    }

    /**
     * Exige l'un des rôles donnés.
     *
     * @param moi   utilisateur connecté ({@code @AuthenticationPrincipal})
     * @param roles rôles acceptés
     * @throws AuthenticationCredentialsNotFoundException si personne n'est connecté (renvoi vers la connexion)
     * @throws ResponseStatusException                    403 si le rôle ne convient pas
     */
    public static void exiger(UtilisateurConnecte moi, String... roles) {
        if (moi == null) {
            throw new AuthenticationCredentialsNotFoundException("Connexion nécessaire.");
        }
        if (roles.length > 0 && !moi.aUnRole(roles)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }
}
