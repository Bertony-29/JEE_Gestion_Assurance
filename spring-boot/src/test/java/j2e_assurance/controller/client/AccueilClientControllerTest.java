package j2e_assurance.controller.client;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import j2e_assurance.config.SecurityConfig;
import j2e_assurance.config.VueFormat;
import j2e_assurance.model.assistant.ContexteClient;
import j2e_assurance.model.assistant.ContexteClient.ContratInfo;
import j2e_assurance.model.assistant.ContexteClient.EcheanceInfo;
import j2e_assurance.model.assistant.ContexteClient.SinistreInfo;
import j2e_assurance.model.contrat.StatutContrat;
import j2e_assurance.model.sinistre.StatutSinistre;
import j2e_assurance.repository.assistant.ContexteClientRepository;
import j2e_assurance.repository.utilisateur.UtilisateurRepository;
import j2e_assurance.security.Connexions;
import j2e_assurance.security.JetonCsrfRepository;
import j2e_assurance.security.RefusAccesHandler;
import j2e_assurance.support.SessionDeTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Accueil de l'espace client sans base (contexte du client simulé) : droits par rôle, données du client affichées,
 * limite des cinq derniers sinistres, listes vides, client introuvable.
 */
@WebMvcTest(AccueilClientController.class)
@Import({SecurityConfig.class, JetonCsrfRepository.class, RefusAccesHandler.class, Connexions.class, VueFormat.class})
class AccueilClientControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UtilisateurRepository utilisateurs;

    @MockitoBean
    private ContexteClientRepository contextes;

    @BeforeEach
    void preparer() {
        when(utilisateurs.roleSiActif(1L)).thenReturn(Optional.of("CLIENT"));
        when(utilisateurs.roleSiActif(2L)).thenReturn(Optional.of("AGENT"));
        when(utilisateurs.roleSiActif(3L)).thenReturn(Optional.of("ADMIN"));
    }

    private static ContexteClient contexteComplet() {
        ContratInfo actif = new ContratInfo("CTR-TEST-1", "Automobile", StatutContrat.ACTIF,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), new BigDecimal("1234.50"), List.of());
        ContratInfo suspendu = new ContratInfo("CTR-TEST-2", "Habitation", StatutContrat.SUSPENDU,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), new BigDecimal("300.00"), List.of());
        List<SinistreInfo> sinistres = new ArrayList<>();
        for (int i = 1; i <= 7; i++) {
            sinistres.add(new SinistreInfo("SIN-TEST-" + i, "CTR-TEST-1", "ACCIDENT", StatutSinistre.DECLARE,
                    LocalDate.of(2026, 3, i), LocalDateTime.of(2026, 3, i, 10, 0), new BigDecimal("500.00"), null));
        }
        return new ContexteClient(1L, "Sophie", "Martin", List.of(actif, suspendu), sinistres,
                List.of(new EcheanceInfo("CTR-TEST-1", LocalDate.of(2026, 12, 5), new BigDecimal("102.88"))),
                List.of(new EcheanceInfo("CTR-TEST-1", LocalDate.of(2026, 10, 5), new BigDecimal("102.88"))),
                List.of());
    }

    @Test
    void lAccueilAfficheLesDonneesDuClient() throws Exception {
        when(contextes.charger(1L)).thenReturn(contexteComplet());
        mvc.perform(get("/espace-client").session(SessionDeTest.session(1L, "CLIENT")))
                .andExpect(status().isOk())
                .andExpect(view().name("client/accueil"))
                .andExpect(content().string(containsString("Bonjour Sophie")))
                .andExpect(content().string(containsString("CTR-TEST-1")))
                .andExpect(content().string(not(containsString("CTR-TEST-2"))))
                .andExpect(content().string(containsString("<time class=\"num\" datetime=\"2026-12-05\">05/12/2026</time>")))
                .andExpect(content().string(containsString("href=\"/espace-client/assistant\"")))
                .andExpect(content().string(containsString("href=\"/espace-client/sinistres/declarer\"")))
                .andExpect(content().string(containsString("Paiements en retard")))
                .andExpect(content().string(containsString("pastille pastille-DECLARE")));
    }

    @Test
    void seulsLesCinqDerniersSinistresSontAffiches() throws Exception {
        when(contextes.charger(1L)).thenReturn(contexteComplet());
        mvc.perform(get("/espace-client").session(SessionDeTest.session(1L, "CLIENT")))
                .andExpect(content().string(containsString("SIN-TEST-5")))
                .andExpect(content().string(not(containsString("SIN-TEST-6"))));
    }

    @Test
    void sansDonneeLAccueilAfficheLesMessagesDeListeVide() throws Exception {
        when(contextes.charger(1L)).thenReturn(new ContexteClient(1L, "Lucas", "Bernard",
                List.of(), List.of(), List.of(), List.of(), List.of()));
        mvc.perform(get("/espace-client").session(SessionDeTest.session(1L, "CLIENT")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Aucune échéance à venir.")))
                .andExpect(content().string(containsString("Aucun contrat actif.")))
                .andExpect(content().string(containsString("Aucun sinistre déclaré.")))
                .andExpect(content().string(containsString("Aucun paiement en retard.")));
    }

    @Test
    void unClientIntrouvableDonne404() throws Exception {
        when(contextes.charger(any(Long.class))).thenReturn(null);
        mvc.perform(get("/espace-client").session(SessionDeTest.session(1L, "CLIENT")))
                .andExpect(status().isNotFound());
    }

    @Test
    void unAnonymeEstRenvoyeVersLaConnexionEtUnAgentOuUnAdminSontRefuses() throws Exception {
        mvc.perform(get("/espace-client")).andExpect(status().isFound());
        mvc.perform(get("/espace-client").session(SessionDeTest.session(2L, "AGENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/espace-client").session(SessionDeTest.session(3L, "ADMIN"))).andExpect(status().isForbidden());
    }

    @Test
    void lAccueilNeSAtteintQueEnLecture() throws Exception {
        mvc.perform(post("/espace-client").session(SessionDeTest.session(1L, "CLIENT"))
                        .param("_csrf", SessionDeTest.JETON))
                .andExpect(status().isMethodNotAllowed());
    }
}
