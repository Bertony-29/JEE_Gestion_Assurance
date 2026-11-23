package j2e_assurance.security;

import j2e_assurance.persistence.BaseIndisponibleException;
import j2e_assurance.repository.utilisateur.UtilisateurRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;

/**
 * Relit en base, à chaque requête d'un utilisateur connecté, l'état de son compte (comme le filtre d'accès de la
 * version J2EE) : un compte désactivé ou un rôle sans espace ferme la session (l'utilisateur est renvoyé à la
 * connexion), un rôle changé par un administrateur remplace le rôle de la session. Les ressources statiques
 * ({@code /assets/**}) ne sont pas concernées. Base injoignable : réponse 503.
 *
 * <p>Placé dans la chaîne de sécurité juste après le chargement du contexte (voir {@code SecurityConfig}) ; ce n'est
 * pas un composant Spring, pour ne pas être inscrit une seconde fois comme filtre du conteneur.</p>
 */
public class RafraichissementCompteFiltre extends OncePerRequestFilter {

    private static final Logger JOURNAL = LoggerFactory.getLogger(RafraichissementCompteFiltre.class);

    private final UtilisateurRepository utilisateurs;
    private final Connexions connexions;

    /**
     * @param utilisateurs dépôt des utilisateurs (lecture du rôle d'un compte actif)
     * @param connexions   mise à jour ou fermeture de la session
     */
    public RafraichissementCompteFiltre(UtilisateurRepository utilisateurs, Connexions connexions) {
        this.utilisateurs = utilisateurs;
        this.connexions = connexions;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String chemin = UrlPathHelper.defaultInstance.getPathWithinApplication(request);
        return chemin.equals("/assets") || chemin.startsWith("/assets/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        UtilisateurConnecte moi = Connexions.courant();
        if (moi != null) {
            try {
                rafraichir(request, response, moi);
            } catch (RuntimeException e) {
                BaseIndisponibleException indisponible = BaseIndisponibleException.trouverDans(e);
                if (indisponible == null) {
                    throw e;
                }
                JOURNAL.error("Base de données indisponible pour {} : {}", request.getRequestURI(),
                        indisponible.getMessage());
                response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private void rafraichir(HttpServletRequest request, HttpServletResponse response, UtilisateurConnecte moi) {
        String role = roleAJour(utilisateurs.roleSiActif(moi.id()));
        if (role == null) {
            connexions.deconnecter(request, response);
            SecurityContextHolder.clearContext();
        } else if (!role.equals(moi.role())) {
            connexions.mettreAJour(request, response, moi.avecRole(role));
        }
    }

    /**
     * Rôle à garder en session d'après la base.
     *
     * @param roleBase rôle lu en base (vide si le compte est désactivé ou supprimé)
     * @return le rôle s'il a un espace dans l'application, sinon {@code null} (session à fermer)
     */
    static String roleAJour(Optional<String> roleBase) {
        return roleBase.filter(UtilisateurConnecte.ROLES_CONNUS::contains).orElse(null);
    }
}
