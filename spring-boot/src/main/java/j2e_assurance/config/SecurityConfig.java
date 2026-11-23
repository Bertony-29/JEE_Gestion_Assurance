package j2e_assurance.config;

import j2e_assurance.repository.utilisateur.UtilisateurRepository;
import j2e_assurance.security.Connexions;
import j2e_assurance.security.JetonCsrfRepository;
import j2e_assurance.security.RafraichissementCompteFiltre;
import j2e_assurance.security.RefusAccesHandler;
import j2e_assurance.security.UtilisateurConnecte;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.firewall.HttpStatusRequestRejectedHandler;
import org.springframework.security.web.firewall.RequestRejectedHandler;

/**
 * Règles d'accès et protection contre la falsification de requête (remplace {@code FiltreAcces} et
 * {@code FiltreCsrf} de la version J2EE, avec les mêmes réponses).
 *
 * <ul>
 *   <li>Pages publiques : {@code /}, {@code /index.jsp}, {@code /connexion}, {@code /inscription},
 *       {@code /deconnexion}, {@code /assets/**}, {@code /error} et les pages d'erreur.</li>
 *   <li>{@code /admin/**} ADMIN ; {@code /agent/**} AGENT ; {@code /espace-client/**} CLIENT ; lecture de
 *       {@code /contrats/**} et {@code /sinistres/**} AGENT ou ADMIN, écriture AGENT ; {@code /garanties/**},
 *       {@code /paiements/**}, {@code /statistiques/**} AGENT ou ADMIN ; le reste : toute personne connectée.</li>
 *   <li>Visiteur anonyme sur une page protégée : 302 vers {@code /connexion} ; rôle insuffisant : 403.</li>
 *   <li>Jeton : voir {@link JetonCsrfRepository} et {@link RefusAccesHandler}.</li>
 *   <li>Adresse avec {@code ;} ou {@code ..} : 400 (pare-feu de Spring Security).</li>
 * </ul>
 *
 * <p>Pas de formulaire de connexion de Spring Security : la connexion et la déconnexion sont des contrôleurs
 * ({@code ConnexionController}, {@code DeconnexionController}) qui gardent les messages et les codes de la version
 * J2EE. Les contrôles fins (selon l'objet demandé) restent dans les contrôleurs ({@code Acces.exiger}).</p>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String ADMIN = UtilisateurConnecte.ADMIN;
    private static final String AGENT = UtilisateurConnecte.AGENT;
    private static final String CLIENT = UtilisateurConnecte.CLIENT;
    /** Coût de BCrypt, celui de la version J2EE. */
    private static final int COUT_BCRYPT = 12;

    /**
     * Chaîne de filtres de sécurité.
     *
     * @param http          constructeur de la chaîne
     * @param depotContexte dépôt du contexte de sécurité (session)
     * @param jetons        dépôt du jeton anti-falsification
     * @param refus         réponse aux refus
     * @param utilisateurs  dépôt des utilisateurs (relecture du compte à chaque requête)
     * @param connexions    mise à jour de la session
     * @return la chaîne
     * @throws Exception erreur de configuration
     */
    @Bean
    public SecurityFilterChain chaineDeSecurite(HttpSecurity http, SecurityContextRepository depotContexte,
                                                JetonCsrfRepository jetons, RefusAccesHandler refus,
                                                UtilisateurRepository utilisateurs, Connexions connexions)
            throws Exception {
        http
                .securityContext(contexte -> contexte.securityContextRepository(depotContexte))
                .requestCache(cache -> cache.disable())
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .csrf(csrf -> csrf
                        .csrfTokenRepository(jetons)
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(new LoginUrlAuthenticationEntryPoint("/connexion"))
                        .accessDeniedHandler(refus))
                .addFilterAfter(new RafraichissementCompteFiltre(utilisateurs, connexions),
                        SecurityContextHolderFilter.class)
                .authorizeHttpRequests(regles -> regles
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                        .requestMatchers("/", "/index.jsp", "/connexion", "/inscription", "/deconnexion",
                                "/assets/**", "/error").permitAll()
                        .requestMatchers("/admin", "/admin/**").hasRole(ADMIN)
                        .requestMatchers("/agent", "/agent/**").hasRole(AGENT)
                        .requestMatchers("/espace-client", "/espace-client/**").hasRole(CLIENT)
                        .requestMatchers(HttpMethod.GET, "/contrats", "/contrats/**", "/sinistres", "/sinistres/**")
                        .hasAnyRole(AGENT, ADMIN)
                        .requestMatchers(HttpMethod.HEAD, "/contrats", "/contrats/**", "/sinistres", "/sinistres/**")
                        .hasAnyRole(AGENT, ADMIN)
                        .requestMatchers("/contrats", "/contrats/**", "/sinistres", "/sinistres/**").hasRole(AGENT)
                        .requestMatchers("/garanties", "/garanties/**", "/paiements", "/paiements/**",
                                "/statistiques", "/statistiques/**").hasAnyRole(AGENT, ADMIN)
                        .anyRequest().authenticated());
        return http.build();
    }

    /**
     * Le contexte de sécurité est rangé dans la session HTTP.
     *
     * @return le dépôt partagé par la chaîne et par {@link Connexions}
     */
    @Bean
    public SecurityContextRepository depotContexteSecurite() {
        return new HttpSessionSecurityContextRepository();
    }

    /**
     * Hachage des mots de passe : BCrypt de coût 12 (préfixe {@code $2a$}, lit aussi {@code $2b$} et {@code $2y$}).
     *
     * @return l'encodeur, utilisé seulement par {@code AuthService}
     */
    @Bean
    public PasswordEncoder encodeurMotDePasse() {
        return new BCryptPasswordEncoder(COUT_BCRYPT);
    }

    /**
     * Adresse refusée par le pare-feu ({@code ;}, {@code ..}) : 400, comme le filtre d'accès J2EE.
     *
     * @return le gestionnaire de refus du pare-feu
     */
    @Bean
    public RequestRejectedHandler refusPareFeu() {
        return new HttpStatusRequestRejectedHandler();
    }
}
