package j2e_assurance.controller.contrat;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import j2e_assurance.config.SecurityConfig;
import j2e_assurance.config.VueFormat;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.repository.utilisateur.UtilisateurRepository;
import j2e_assurance.security.Connexions;
import j2e_assurance.security.JetonCsrfRepository;
import j2e_assurance.security.RefusAccesHandler;
import j2e_assurance.service.contrat.ContratService;
import j2e_assurance.support.SessionDeTest;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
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
 * Contrats du client connecté sans base (service simulé) : sa liste, sa fiche, 404 pour le contrat d'un autre
 * client ou un identifiant illisible, 403 pour un agent.
 */
@WebMvcTest(ClientContratController.class)
@Import({SecurityConfig.class, JetonCsrfRepository.class, RefusAccesHandler.class, Connexions.class, VueFormat.class})
class ClientContratControllerTest {

    private static final long CLIENT = 3L;
    private static final long AGENT = 2L;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UtilisateurRepository utilisateurs;

    @MockitoBean
    private ContratService contrats;

    @BeforeEach
    void comptes() {
        when(utilisateurs.roleSiActif(CLIENT)).thenReturn(Optional.of("CLIENT"));
        when(utilisateurs.roleSiActif(AGENT)).thenReturn(Optional.of("AGENT"));
    }

    private static void poserId(Object entite, long id) {
        try {
            Field champ = entite.getClass().getDeclaredField("id");
            champ.setAccessible(true);
            champ.set(entite, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Contrat contrat() {
        Utilisateur client = new Utilisateur("Martin", "Sophie");
        poserId(client, CLIENT);
        TypeAssurance type = new TypeAssurance("Habitation", "Assurance habitation", new BigDecimal("300.00"));
        poserId(type, 4L);
        Contrat contrat = new Contrat("CTR-DEMO-001", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31),
                new BigDecimal("1234.50"), client, type);
        poserId(contrat, 8L);
        return contrat;
    }

    @Test
    void laListeAfficheLesContratsDuClientConnecte() throws Exception {
        when(contrats.contratsDuClient(CLIENT)).thenReturn(List.of(contrat()));
        mvc.perform(get("/espace-client/contrats").session(SessionDeTest.session(CLIENT, "CLIENT")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/espace-client/contrats/8")))
                .andExpect(content().string(containsString("pastille pastille-EN_ATTENTE")))
                .andExpect(content().string(containsString("1 234,50 €")));
    }

    @Test
    void laFicheDUnContratDuClientEstAffichee() throws Exception {
        when(contrats.detailPourClient(8L, CLIENT)).thenReturn(Optional.of(contrat()));
        mvc.perform(get("/espace-client/contrats/8").session(SessionDeTest.session(CLIENT, "CLIENT")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("CTR-DEMO-001")))
                .andExpect(content().string(containsString("01/01/2026")));
    }

    @Test
    void leContratDUnAutreClientDonne404() throws Exception {
        when(contrats.detailPourClient(9L, CLIENT)).thenReturn(Optional.empty());
        mvc.perform(get("/espace-client/contrats/9").session(SessionDeTest.session(CLIENT, "CLIENT")))
                .andExpect(status().isNotFound());
    }

    @Test
    void unIdentifiantIllisibleOuUneSousAdresseDonnent404() throws Exception {
        mvc.perform(get("/espace-client/contrats/abc").session(SessionDeTest.session(CLIENT, "CLIENT")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/espace-client/contrats/8/garanties").session(SessionDeTest.session(CLIENT, "CLIENT")))
                .andExpect(status().isNotFound());
        verifyNoInteractions(contrats);
    }

    @Test
    void unAgentEstRefuse() throws Exception {
        mvc.perform(get("/espace-client/contrats").session(SessionDeTest.session(AGENT, "AGENT")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(contrats);
    }
}
