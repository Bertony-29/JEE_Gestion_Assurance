package j2e_assurance.controller.paiement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import j2e_assurance.config.SecurityConfig;
import j2e_assurance.config.VueFormat;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.paiement.ModePaiement;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.repository.utilisateur.UtilisateurRepository;
import j2e_assurance.security.Connexions;
import j2e_assurance.security.JetonCsrfRepository;
import j2e_assurance.security.RefusAccesHandler;
import j2e_assurance.service.paiement.PaiementService;
import j2e_assurance.support.SessionDeTest;
import j2e_assurance.util.Flash;
import java.math.BigDecimal;
import java.time.LocalDate;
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
import org.springframework.test.web.servlet.MvcResult;

/**
 * Paiements côté agent, sans base (transposé d'{@code AgentEnregistrerServletTest}) : règle de la date de paiement,
 * puis adresses, codes HTTP, redirections et messages, avec le service simulé.
 */
@WebMvcTest(AgentPaiementsController.class)
@Import({SecurityConfig.class, JetonCsrfRepository.class, RefusAccesHandler.class, Connexions.class, VueFormat.class})
class AgentPaiementsControllerTest {

    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 19);
    private static final LocalDate DEBUT = LocalDate.of(2026, 1, 1);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UtilisateurRepository utilisateurs;

    @MockitoBean
    private PaiementService service;

    @BeforeEach
    void preparer() {
        when(utilisateurs.roleSiActif(2L)).thenReturn(Optional.of("AGENT"));
        when(utilisateurs.roleSiActif(3L)).thenReturn(Optional.of("CLIENT"));
        when(service.trouverPourAgent(any(), any())).thenReturn(List.of());
        when(service.nomsTypesAssurance()).thenReturn(Map.of());
    }

    private static MockHttpSession agent() {
        return SessionDeTest.session(2L, "AGENT");
    }

    // ----- Règle de la date de paiement -----

    @Test
    void uneDateFutureEstRefusee() {
        assertTrue(AgentPaiementsController.erreurDatePaiement(AUJOURDHUI.plusDays(1), DEBUT, AUJOURDHUI)
                .contains("futur"));
        assertTrue(AgentPaiementsController.erreurDatePaiement(LocalDate.parse("+10000000-01-01"), DEBUT, AUJOURDHUI)
                .contains("futur"));
    }

    @Test
    void uneDateAvantLeDebutDuContratEstRefusee() {
        assertTrue(AgentPaiementsController.erreurDatePaiement(DEBUT.minusDays(1), DEBUT, AUJOURDHUI)
                .contains("début du contrat (01/01/2026)"));
        assertTrue(AgentPaiementsController.erreurDatePaiement(LocalDate.parse("-10000-01-01"), DEBUT, AUJOURDHUI)
                .contains("début du contrat"));
    }

    @Test
    void uneDateEntreLeDebutEtAujourdhuiEstAcceptee() {
        assertNull(AgentPaiementsController.erreurDatePaiement(DEBUT, DEBUT, AUJOURDHUI));
        assertNull(AgentPaiementsController.erreurDatePaiement(AUJOURDHUI, DEBUT, AUJOURDHUI));
    }

    // ----- Adresses -----

    @Test
    void laListeParDefautMontreLesPaiementsEnAttente() throws Exception {
        mvc.perform(get("/paiements").session(agent()))
                .andExpect(status().isOk())
                .andExpect(view().name("paiement/agent-liste"))
                .andExpect(model().attribute("filtre", "attente"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Aucun paiement à afficher.")));
        verify(service).trouverPourAgent("attente", null);
    }

    @Test
    void unFiltreInconnuRetombeSurLeFiltreParDefaut() throws Exception {
        mvc.perform(get("/paiements").param("filtre", "inconnu").session(agent()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("filtre", "attente"));
    }

    @Test
    void lEcheancierDUnContratInconnuRepond404() throws Exception {
        when(service.chargerContrat(999999L)).thenReturn(null);
        mvc.perform(get("/paiements").param("contratId", "999999").session(agent()))
                .andExpect(status().isNotFound());
    }

    @Test
    void unClientNAPasAccesALaListeAgent() throws Exception {
        mvc.perform(get("/paiements").session(SessionDeTest.session(3L, "CLIENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void lesAdressesDActionNeRepondentPasEnGet() throws Exception {
        mvc.perform(get("/paiements/enregistrer").session(agent())).andExpect(status().isMethodNotAllowed());
        mvc.perform(get("/paiements/annuler").session(agent())).andExpect(status().isMethodNotAllowed());
        mvc.perform(get("/paiements/generer").session(agent())).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void unReglementAccepteRedirigeVersLaListeDOrigineAvecUnMessage() throws Exception {
        String hier = LocalDate.now().minusDays(1).toString();
        MvcResult resultat = mvc.perform(post("/paiements/enregistrer").session(agent())
                        .param("_csrf", SessionDeTest.JETON)
                        .param("id", "5").param("mode", "VIREMENT").param("date", hier)
                        .param("filtre", "tout").param("contratId", "7"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/paiements?filtre=tout&contratId=7"))
                .andReturn();
        verify(service).payer(5L, ModePaiement.VIREMENT, LocalDate.parse(hier));
        Flash flash = (Flash) resultat.getFlashMap().get(Flash.ATTRIBUT);
        assertEquals("Le paiement n° 5 a été enregistré.", flash.getMessage());
    }

    @Test
    void unReglementDateDansLeFuturEstRefuseEn400() throws Exception {
        mvc.perform(post("/paiements/enregistrer").session(agent())
                        .param("_csrf", SessionDeTest.JETON)
                        .param("id", "5").param("mode", "CB").param("date", LocalDate.now().plusDays(1).toString()))
                .andExpect(status().isBadRequest())
                .andExpect(model().attribute("ligneEnErreur", 5L))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Date de paiement : La date de paiement ne peut pas être dans le futur.")));
        verify(service, never()).payer(anyLong(), any(), any());
    }

    @Test
    void unReglementSansModeNiDateEstRefuseEn400() throws Exception {
        mvc.perform(post("/paiements/enregistrer").session(agent())
                        .param("_csrf", SessionDeTest.JETON).param("id", "5"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Mode de paiement : ")));
        verify(service, never()).payer(anyLong(), any(), any());
    }

    @Test
    void sansJetonLeReglementEstRefuse() throws Exception {
        mvc.perform(post("/paiements/enregistrer").session(agent())
                        .param("id", "5").param("mode", "CB").param("date", LocalDate.now().toString()))
                .andExpect(status().isForbidden());
        verify(service, never()).payer(anyLong(), any(), any());
    }

    @Test
    void uneAnnulationRefuseeParLaRegleEstAfficheeEn400() throws Exception {
        when(service.annuler(5L)).thenThrow(new IllegalStateException("Ce paiement a déjà été enregistré ou annulé."));
        mvc.perform(post("/paiements/annuler").session(agent())
                        .param("_csrf", SessionDeTest.JETON).param("id", "5"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Ce paiement a déjà été enregistré ou annulé.")));
    }

    @Test
    void uneAnnulationAccepteeRedirigeAvecLeFiltrePosteValide() throws Exception {
        mvc.perform(post("/paiements/annuler").session(agent())
                        .param("_csrf", SessionDeTest.JETON).param("id", "5")
                        .param("filtre", "pirate").param("contratId", "abc"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/paiements?filtre=attente"));
        verify(service).annuler(5L);
    }

    @Test
    void genererPourUnContratInconnuRepond404() throws Exception {
        when(service.chargerContrat(999999L)).thenReturn(null);
        mvc.perform(post("/paiements/generer").session(agent())
                        .param("_csrf", SessionDeTest.JETON).param("contratId", "999999"))
                .andExpect(status().isNotFound());
        verify(service, never()).genererEcheances(any());
    }

    @Test
    void genererUnSecondEcheancierEstRefuseEn400() throws Exception {
        Contrat contrat = new Contrat("CTR-TEST-1", DEBUT, DEBUT.plusYears(1), new BigDecimal("120.00"),
                new Utilisateur("Martin", "Sophie"), 1L);
        when(service.chargerContrat(7L)).thenReturn(contrat);
        when(service.genererEcheances(contrat)).thenReturn(List.of());
        mvc.perform(post("/paiements/generer").session(agent())
                        .param("_csrf", SessionDeTest.JETON).param("contratId", "7"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Le contrat CTR-TEST-1 a déjà un échéancier (échéances payées ou dues) : rien n")));
        verify(service).genererEcheances(eq(contrat));
    }
}
