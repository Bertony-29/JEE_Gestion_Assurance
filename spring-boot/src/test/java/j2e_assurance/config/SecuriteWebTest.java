package j2e_assurance.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import j2e_assurance.repository.utilisateur.UtilisateurRepository;
import j2e_assurance.security.Connexions;
import j2e_assurance.security.JetonCsrfRepository;
import j2e_assurance.security.RefusAccesHandler;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.util.Flash;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.support.SessionFlashMapManager;

/**
 * Règles d'accès, jeton anti-falsification et réponses de refus, sans base (dépôt des utilisateurs simulé). Les
 * codes attendus sont ceux de la version J2EE et des parcours ({@code fondation.sh}, {@code csrf.sh}).
 */
@WebMvcTest
@Import({SecurityConfig.class, JetonCsrfRepository.class, RefusAccesHandler.class, Connexions.class, VueFormat.class})
class SecuriteWebTest {

    private static final String JETON = "jeton-de-test-0123456789-abcdefghijklmnopqr";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UtilisateurRepository utilisateurs;

    @BeforeEach
    void comptesActifs() {
        when(utilisateurs.roleSiActif(1L)).thenReturn(Optional.of(UtilisateurConnecte.ADMIN));
        when(utilisateurs.roleSiActif(2L)).thenReturn(Optional.of(UtilisateurConnecte.AGENT));
        when(utilisateurs.roleSiActif(3L)).thenReturn(Optional.of(UtilisateurConnecte.CLIENT));
    }

    /** Session d'un utilisateur connecté, avec son jeton. */
    private static MockHttpSession session(long id, String role) {
        MockHttpSession session = new MockHttpSession();
        UtilisateurConnecte moi = new UtilisateurConnecte(id, role, "Prénom", "Nom");
        SecurityContext contexte = new SecurityContextImpl(
                UsernamePasswordAuthenticationToken.authenticated(moi, null, moi.autorites()));
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, contexte);
        session.setAttribute(JetonCsrfRepository.ATTRIBUT_SESSION, JETON);
        return session;
    }

    private static MockHttpSession admin() {
        return session(1L, UtilisateurConnecte.ADMIN);
    }

    private static MockHttpSession agent() {
        return session(2L, UtilisateurConnecte.AGENT);
    }

    private static MockHttpSession client() {
        return session(3L, UtilisateurConnecte.CLIENT);
    }

    // ------------------------------------------------------------------ règles d'accès

    @Test
    void anonymeSurPageProtegeeRenvoyeALaConnexion() throws Exception {
        for (String chemin : List.of("/admin", "/agent/clients", "/espace-client", "/contrats", "/profil")) {
            mvc.perform(get(chemin))
                    .andExpect(status().isFound())
                    .andExpect(header().string("Location", "http://localhost/connexion"));
        }
    }

    @Test
    void roleInsuffisantDonne403() throws Exception {
        mvc.perform(get("/admin").session(client())).andExpect(status().isForbidden());
        mvc.perform(get("/agent").session(admin())).andExpect(status().isForbidden());
        mvc.perform(get("/espace-client").session(agent())).andExpect(status().isForbidden());
        mvc.perform(get("/garanties").session(client())).andExpect(status().isForbidden());
        mvc.perform(get("/statistiques").session(client())).andExpect(status().isForbidden());
    }

    @Test
    void contratsEnLecturePourAdminEnEcriturePourAgentSeulement() throws Exception {
        mvc.perform(get("/contrats").session(admin())).andExpect(status().isNotFound());
        mvc.perform(post("/contrats/1/modifier").param("_csrf", JETON).session(admin()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/contrats/1/modifier").param("_csrf", JETON).session(agent()))
                .andExpect(status().isNotFound());
    }

    @Test
    void pagesPubliquesSansConnexion() throws Exception {
        mvc.perform(get("/assets/css/app.css")).andExpect(status().isOk());
        mvc.perform(get("/")).andExpect(status().isFound())
                .andExpect(header().string("Location", "/connexion"));
        mvc.perform(get("/index.jsp")).andExpect(status().isFound())
                .andExpect(header().string("Location", "/connexion"));
    }

    @Test
    void racineRenvoieVersLAccueilDuRole() throws Exception {
        mvc.perform(get("/").session(admin())).andExpect(header().string("Location", "/admin"));
        mvc.perform(get("/").session(agent())).andExpect(header().string("Location", "/agent"));
        mvc.perform(get("/index.jsp").session(client())).andExpect(header().string("Location", "/espace-client"));
    }

    @Test
    void adresseAvecPointVirguleOuRemonteeDonne400() throws Exception {
        mvc.perform(get("/admin;jsessionid=x").session(admin())).andExpect(status().isBadRequest());
        mvc.perform(get("/assets/../admin")).andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ relecture du compte

    @Test
    void roleChangeEnBaseRemplaceLeRoleDeLaSession() throws Exception {
        when(utilisateurs.roleSiActif(1L)).thenReturn(Optional.of(UtilisateurConnecte.CLIENT));
        MockHttpSession session = admin();
        mvc.perform(get("/admin").session(session)).andExpect(status().isForbidden());
        SecurityContext contexte = (SecurityContext) session.getAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertEquals(UtilisateurConnecte.CLIENT,
                ((UtilisateurConnecte) contexte.getAuthentication().getPrincipal()).role());
    }

    @Test
    void compteDesactiveFermeLaSession() throws Exception {
        when(utilisateurs.roleSiActif(1L)).thenReturn(Optional.empty());
        MockHttpSession session = admin();
        mvc.perform(get("/admin").session(session))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://localhost/connexion"));
        assertTrue(session.isInvalid());
    }

    @Test
    void baseInjoignablePendantLaRelectureDonne503() throws Exception {
        when(utilisateurs.roleSiActif(anyLong())).thenThrow(new CannotCreateTransactionException("base absente"));
        mvc.perform(get("/admin").session(admin())).andExpect(status().isServiceUnavailable());
    }

    // ------------------------------------------------------------------ jeton anti-falsification

    @Test
    void jetonDe43CaracteresStablePendantLaSession() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String premier = jetonDeLaPage(session);
        String second = jetonDeLaPage(session);
        assertTrue(premier.matches("[A-Za-z0-9_-]{43}"), premier);
        assertEquals(premier, second);
        assertEquals(premier, session.getAttribute(JetonCsrfRepository.ATTRIBUT_SESSION));
        assertNotEquals(premier, jetonDeLaPage(new MockHttpSession()));
    }

    private String jetonDeLaPage(MockHttpSession session) throws Exception {
        MvcResult resultat = mvc.perform(get("/").session(session)).andReturn();
        CsrfToken jeton = (CsrfToken) resultat.getRequest().getAttribute(JetonCsrfRepository.PARAMETRE);
        assertNotNull(jeton);
        assertEquals(JetonCsrfRepository.PARAMETRE, jeton.getParameterName());
        assertEquals(JetonCsrfRepository.ENTETE, jeton.getHeaderName());
        return jeton.getToken();
    }

    @Test
    void renouvellementALaConnexion() {
        JetonCsrfRepository depot = new JetonCsrfRepository();
        MockHttpServletRequest requete = new MockHttpServletRequest();
        depot.renouveler(requete, null);
        String avant = depot.loadToken(requete).getToken();
        depot.renouveler(requete, null);
        assertNotEquals(avant, depot.loadToken(requete).getToken());
    }

    @Test
    void postConnecteSansJetonOuAvecFauxJetonDonne403() throws Exception {
        mvc.perform(post("/profil").param("nom", "X").session(agent())).andExpect(status().isForbidden());
        mvc.perform(post("/profil").param("_csrf", "faux").session(agent())).andExpect(status().isForbidden());
        mvc.perform(post("/profil").header(JetonCsrfRepository.ENTETE, "faux").session(agent()))
                .andExpect(status().isForbidden());
    }

    @Test
    void jetonAccepteDansLeChampOuDansLEntete() throws Exception {
        mvc.perform(post("/profil").param("_csrf", JETON).session(agent())).andExpect(status().isNotFound());
        mvc.perform(post("/profil").header(JetonCsrfRepository.ENTETE, JETON).session(agent()))
                .andExpect(status().isNotFound());
    }

    @Test
    void anonymeSansJetonSurPageProtegeeRenvoyeALaConnexion() throws Exception {
        mvc.perform(post("/contrats/creer").param("clientId", "1"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/connexion"));
    }

    @Test
    void formulairesPublicsSansJetonRenvoyesAvecMessage() throws Exception {
        verifierRenvoi("/connexion", "/connexion");
        verifierRenvoi("/inscription", "/inscription");
        verifierRenvoi("/deconnexion", "/connexion");
    }

    private void verifierRenvoi(String chemin, String formulaire) throws Exception {
        MvcResult resultat = mvc.perform(post(chemin).param("_csrf", "faux"))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", formulaire))
                .andReturn();
        List<FlashMap> messages = new SessionFlashMapManagerLisible().lire(resultat.getRequest());
        assertEquals(1, messages.size());
        Flash flash = (Flash) messages.get(0).get(Flash.ATTRIBUT);
        assertTrue(flash.isErreur());
        assertEquals(RefusAccesHandler.MESSAGE_SESSION_EXPIREE, flash.getMessage());
        assertEquals(formulaire, messages.get(0).getTargetRequestPath());
    }

    @Test
    void lectureSansJetonAutorisee() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/connexion").session(session)).andExpect(status().isNotFound());
        assertNull(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
    }

    /** Accès aux messages flash rangés en session. */
    private static final class SessionFlashMapManagerLisible extends SessionFlashMapManager {
        List<FlashMap> lire(MockHttpServletRequest requete) {
            List<FlashMap> messages = retrieveFlashMaps(requete);
            return messages == null ? List.of() : messages;
        }
    }
}
