package j2e_assurance.controller.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import j2e_assurance.config.SecurityConfig;
import j2e_assurance.config.VueFormat;
import j2e_assurance.exceptions.AuthentificationException;
import j2e_assurance.model.utilisateur.Role;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.repository.utilisateur.UtilisateurRepository;
import j2e_assurance.security.Connexions;
import j2e_assurance.security.JetonCsrfRepository;
import j2e_assurance.security.RefusAccesHandler;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.AuthService;
import j2e_assurance.support.SessionDeTest;
import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Connexion sans base (service d'authentification simulé) : jeton neuf et utilisateur rangé dans la session après
 * une connexion réussie, message unique en 200 après un échec, message distinct pour un rôle sans espace.
 */
@WebMvcTest(ConnexionController.class)
@Import({SecurityConfig.class, JetonCsrfRepository.class, RefusAccesHandler.class, Connexions.class, VueFormat.class})
class ConnexionControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UtilisateurRepository utilisateurs;

    @MockitoBean
    private AuthService auth;

    /** Session d'un visiteur anonyme qui a déjà affiché le formulaire (jeton connu). */
    private static MockHttpSession visiteur() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(JetonCsrfRepository.ATTRIBUT_SESSION, SessionDeTest.JETON);
        return session;
    }

    private static Utilisateur utilisateur(long id, String role) {
        Utilisateur u = new Utilisateur("Martin", "Sophie");
        try {
            Field champ = Utilisateur.class.getDeclaredField("id");
            champ.setAccessible(true);
            champ.set(u, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        u.setRole(new Role(role));
        return u;
    }

    @Test
    void connexionReussieDonneUnJetonNeufEtRedirigeVersLAccueilDuRole() throws Exception {
        when(auth.authentifier("admin@exemple.fr", "motdepasse")).thenReturn(utilisateur(1L, "ADMIN"));
        MockHttpSession session = visiteur();
        mvc.perform(post("/connexion").session(session).param("_csrf", SessionDeTest.JETON)
                        .param("email", "admin@exemple.fr").param("motDePasse", "motdepasse"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/admin"));

        Object jeton = session.getAttribute(JetonCsrfRepository.ATTRIBUT_SESSION);
        assertNotNull(jeton);
        assertNotEquals(SessionDeTest.JETON, jeton);
        SecurityContext contexte = (SecurityContext) session.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        UtilisateurConnecte moi = (UtilisateurConnecte) contexte.getAuthentication().getPrincipal();
        assertEquals(1L, moi.id());
        assertEquals("ADMIN", moi.role());
    }

    @Test
    void mauvaisMotDePasseReafficheLeFormulaireAvecLeMessageUnique() throws Exception {
        when(auth.authentifier("sophie@exemple.fr", "faux"))
                .thenThrow(new AuthentificationException("Identifiants incorrects."));
        MockHttpSession session = visiteur();
        mvc.perform(post("/connexion").session(session).param("_csrf", SessionDeTest.JETON)
                        .param("email", "sophie@exemple.fr").param("motDePasse", "faux"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Identifiants incorrects.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("value=\"sophie@exemple.fr\"")));
        assertEquals(SessionDeTest.JETON, session.getAttribute(JetonCsrfRepository.ATTRIBUT_SESSION));
    }

    @Test
    void roleSansEspaceRecoitUnMessageDistinctSansConnexion() throws Exception {
        when(auth.authentifier("expert@exemple.fr", "motdepasse")).thenReturn(utilisateur(9L, "EXPERT"));
        MockHttpSession session = visiteur();
        mvc.perform(post("/connexion").session(session).param("_csrf", SessionDeTest.JETON)
                        .param("email", "expert@exemple.fr").param("motDePasse", "motdepasse"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("EXPERT »")));
        assertNull(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
    }

    @Test
    void leMessageDeRoleSansEspaceNommeLeRoleEtDiffereDeLEchecDAuthentification() {
        String message = ConnexionController.messageRoleSansEspace("COMPTABLE");
        assertTrue(message.contains("« COMPTABLE »"), message);
        assertTrue(message.contains("Contactez un administrateur."), message);
        assertNotEquals(ConnexionController.MESSAGE_ECHEC, message);
        assertEquals("Identifiants incorrects.", ConnexionController.MESSAGE_ECHEC);
    }
}
