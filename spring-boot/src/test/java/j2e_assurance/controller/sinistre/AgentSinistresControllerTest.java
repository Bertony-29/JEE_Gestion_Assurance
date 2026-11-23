package j2e_assurance.controller.sinistre;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import j2e_assurance.config.SecurityConfig;
import j2e_assurance.config.VueFormat;
import j2e_assurance.model.sinistre.Sinistre;
import j2e_assurance.model.sinistre.StatutSinistre;
import j2e_assurance.repository.utilisateur.UtilisateurRepository;
import j2e_assurance.security.Connexions;
import j2e_assurance.security.JetonCsrfRepository;
import j2e_assurance.security.RefusAccesHandler;
import j2e_assurance.service.sinistre.RefusSinistreException;
import j2e_assurance.service.sinistre.SinistreService;
import j2e_assurance.support.SessionDeTest;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Adresses de l'agent sous {@code /sinistres}, sans base : service simulé, sécurité et vues réelles.
 */
@WebMvcTest(AgentSinistresController.class)
@Import({SecurityConfig.class, JetonCsrfRepository.class, RefusAccesHandler.class, Connexions.class, VueFormat.class})
class AgentSinistresControllerTest {

    private static final long CLIENT = 1L;
    private static final long AGENT = 2L;
    private static final long ADMIN = 3L;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UtilisateurRepository utilisateurs;

    @MockitoBean
    private SinistreService service;

    @BeforeEach
    void comptes() {
        when(utilisateurs.roleSiActif(CLIENT)).thenReturn(Optional.of("CLIENT"));
        when(utilisateurs.roleSiActif(AGENT)).thenReturn(Optional.of("AGENT"));
        when(utilisateurs.roleSiActif(ADMIN)).thenReturn(Optional.of("ADMIN"));
    }

    private static MockHttpSession agent() {
        return SessionDeTest.session(AGENT, "AGENT");
    }

    private static MockHttpSession admin() {
        return SessionDeTest.session(ADMIN, "ADMIN");
    }

    @Test
    void unClientEstRefuseSurLaListeAgent() throws Exception {
        mvc.perform(get("/sinistres").session(SessionDeTest.session(CLIENT, "CLIENT")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/sinistres/7/statut").param("statut", "EN_ANALYSE").param("_csrf", SessionDeTest.JETON)
                        .session(SessionDeTest.session(CLIENT, "CLIENT")))
                .andExpect(status().isForbidden());
        verify(service, never()).changerStatut(any(), any(), any(), any());
    }

    @Test
    void laListeAfficheLeClientLaPastilleEtLAgentQuiATraite() throws Exception {
        Sinistre sinistre = ClientSinistresControllerTest.sinistre();
        when(service.listerPourAgent(null, null, "Martin")).thenReturn(List.of(sinistre));
        when(service.agentsAyantTraite(anyList())).thenReturn(Map.of(7L, "Paul Agent"));
        mvc.perform(get("/sinistres").param("q", "  Martin ").session(agent()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sophie Martin")))
                .andExpect(content().string(containsString("class=\"pastille pastille-DECLARE\">Déclaré<")))
                .andExpect(content().string(containsString("Traité par")))
                .andExpect(content().string(containsString("Paul Agent")))
                .andExpect(content().string(containsString("value=\"Martin\"")));
    }

    @Test
    void unStatutInconnuNeFiltrePasLaListe() throws Exception {
        when(service.listerPourAgent(null, null, null)).thenReturn(List.of());
        mvc.perform(get("/sinistres").param("statut", "INCONNU").param("contratId", "abc").session(agent()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Aucun sinistre.")));
    }

    @Test
    void unIdentifiantNonNumeriqueDonne404() throws Exception {
        when(service.trouver(null)).thenThrow(RefusSinistreException.introuvable());
        mvc.perform(get("/sinistres/abc").session(agent()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/sinistres/abc/statut").param("statut", "EN_ANALYSE").param("_csrf", SessionDeTest.JETON)
                        .session(agent()))
                .andExpect(status().isNotFound());
        verify(service, never()).changerStatut(any(), any(), any(), any());
    }

    @Test
    void uneActionInconnueDonne404() throws Exception {
        mvc.perform(post("/sinistres/7/archiver").param("_csrf", SessionDeTest.JETON).session(agent()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/sinistres/7/statut").session(agent()))
                .andExpect(status().isNotFound());
    }

    @Test
    void leDetailAgentAfficheLesFormulairesEtCeluiDeLAdminAucun() throws Exception {
        when(service.trouver(7L)).thenReturn(ClientSinistresControllerTest.sinistre());
        when(service.pieces(7L)).thenReturn(List.of());
        when(service.commentaires(7L)).thenReturn(List.of());
        mvc.perform(get("/sinistres/7").session(agent()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/sinistres/7/statut")))
                .andExpect(content().string(containsString("/sinistres/7/commentaires")))
                .andExpect(content().string(containsString("sophie.martin@exemple.fr")));
        mvc.perform(get("/sinistres/7").session(admin()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/sinistres/7/statut"))))
                .andExpect(content().string(not(containsString("/sinistres/7/commentaires"))))
                .andExpect(content().string(not(containsString("/sinistres/7/indemnisation"))));
    }

    @Test
    void unAdminNePeutPasEcrire() throws Exception {
        for (String action : new String[]{"statut", "commentaires", "indemnisation"}) {
            mvc.perform(post("/sinistres/7/" + action).param("statut", "EN_ANALYSE").param("contenu", "essai")
                            .param("montant", "100").param("_csrf", SessionDeTest.JETON).session(admin()))
                    .andExpect(status().isForbidden());
        }
        verify(service, never()).changerStatut(any(), any(), any(), any());
        verify(service, never()).commenter(any(), any(), any());
        verify(service, never()).indemniser(any(), any(), any());
    }

    @Test
    void unChangementDeStatutRedirigeVersLaFiche() throws Exception {
        mvc.perform(post("/sinistres/7/statut").param("statut", "EN_ANALYSE").param("_csrf", SessionDeTest.JETON)
                        .session(agent()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/sinistres/7"));
        verify(service).changerStatut(AGENT, 7L, StatutSinistre.EN_ANALYSE, null);
    }

    @Test
    void unRefusSansMotifReafficheLaFicheSansAppelerLeService() throws Exception {
        Sinistre sinistre = ClientSinistresControllerTest.sinistre();
        sinistre.changerStatut(StatutSinistre.EN_ANALYSE);
        when(service.trouver(7L)).thenReturn(sinistre);
        mvc.perform(post("/sinistres/7/statut").param("statut", "REFUSE").param("motif", "  ")
                        .param("_csrf", SessionDeTest.JETON).session(agent()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("field-error")));
        verify(service, never()).changerStatut(any(), any(), any(), any());
    }

    @Test
    void uneTransitionInterditeEstAfficheeSurLaFiche() throws Exception {
        when(service.trouver(7L)).thenReturn(ClientSinistresControllerTest.sinistre());
        doThrow(RefusSinistreException.regle("statut", "Transition interdite : Déclaré → Accepté."))
                .when(service).changerStatut(AGENT, 7L, StatutSinistre.ACCEPTE, null);
        mvc.perform(post("/sinistres/7/statut").param("statut", "ACCEPTE").param("_csrf", SessionDeTest.JETON)
                        .session(agent()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Transition interdite : Déclaré → Accepté.")));
    }

    @Test
    void uneSecondeIndemnisationEstRefuseeEnHautDeLaFiche() throws Exception {
        Sinistre sinistre = ClientSinistresControllerTest.sinistre();
        sinistre.changerStatut(StatutSinistre.EN_ANALYSE);
        sinistre.changerStatut(StatutSinistre.ACCEPTE);
        sinistre.indemniser(new BigDecimal("1500.00"));
        when(service.trouver(7L)).thenReturn(sinistre);
        doThrow(RefusSinistreException.regle("general",
                        "Seul un sinistre accepté peut être indemnisé (statut actuel : Indemnisé)."))
                .when(service).indemniser(eq(AGENT), eq(7L), any());
        mvc.perform(post("/sinistres/7/indemnisation").param("montant", "200").param("_csrf", SessionDeTest.JETON)
                        .session(agent()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "<p class=\"alert alert-error\">Seul un sinistre accepté peut être indemnisé (statut actuel : Indemnisé).</p>")))
                .andExpect(content().string(containsString("class=\"pastille pastille-INDEMNISE\">Indemnisé<")))
                .andExpect(content().string(not(containsString("/sinistres/7/indemnisation"))));
    }

    @Test
    void uneIndemnisationNonNumeriqueEstRefuseeSansAppelerLeService() throws Exception {
        Sinistre sinistre = ClientSinistresControllerTest.sinistre();
        sinistre.changerStatut(StatutSinistre.EN_ANALYSE);
        sinistre.changerStatut(StatutSinistre.ACCEPTE);
        when(service.trouver(7L)).thenReturn(sinistre);
        mvc.perform(post("/sinistres/7/indemnisation").param("montant", "abc").param("_csrf", SessionDeTest.JETON)
                        .session(agent()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"abc\"")));
        verify(service, never()).indemniser(any(), any(), any());
    }

    @Test
    void unSinistreInconnuEnEcritureDonne404() throws Exception {
        doThrow(RefusSinistreException.introuvable()).when(service).commenter(AGENT, 999L, "Texte");
        mvc.perform(post("/sinistres/999/commentaires").param("contenu", "Texte").param("_csrf", SessionDeTest.JETON)
                        .session(agent()))
                .andExpect(status().isNotFound());
    }
}
