package j2e_assurance.controller.contrat;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import j2e_assurance.config.SecurityConfig;
import j2e_assurance.config.VueFormat;
import j2e_assurance.exceptions.RegleMetierException;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.repository.utilisateur.UtilisateurRepository;
import j2e_assurance.security.Connexions;
import j2e_assurance.security.JetonCsrfRepository;
import j2e_assurance.security.RefusAccesHandler;
import j2e_assurance.service.contrat.ContratIntrouvableException;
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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Contrats côté agence sans base (service simulé) : identifiant illisible et contrat inconnu en 404, contrat absent
 * vérifié avant le rôle, client refusé en 403, écritures réservées à l'agent, formulaire refusé réaffiché en 200
 * comme la servlet (aucun appel au service), redirections et messages des actions, attrape-tout en 404.
 */
@WebMvcTest(ContratController.class)
@Import({SecurityConfig.class, JetonCsrfRepository.class, RefusAccesHandler.class, Connexions.class, VueFormat.class})
class ContratControllerTest {

    private static final long AGENT = 2L;
    private static final long ADMIN = 1L;
    private static final long CLIENT = 3L;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UtilisateurRepository utilisateurs;

    @MockitoBean
    private ContratService contrats;

    @BeforeEach
    void comptes() {
        when(utilisateurs.roleSiActif(AGENT)).thenReturn(Optional.of("AGENT"));
        when(utilisateurs.roleSiActif(ADMIN)).thenReturn(Optional.of("ADMIN"));
        when(utilisateurs.roleSiActif(CLIENT)).thenReturn(Optional.of("CLIENT"));
    }

    private static MockHttpSession agent() {
        return SessionDeTest.session(AGENT, "AGENT");
    }

    private static MockHttpSession admin() {
        return SessionDeTest.session(ADMIN, "ADMIN");
    }

    private static MockHttpSession client() {
        return SessionDeTest.session(CLIENT, "CLIENT");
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

    /** Contrat EN_ATTENTE d'identifiant 5, client 7, type Auto, sans garantie. */
    private static Contrat contratEnAttente() {
        Utilisateur client = new Utilisateur("Martin", "Sophie");
        poserId(client, 7L);
        TypeAssurance type = new TypeAssurance("Auto", "Assurance auto", new BigDecimal("400.00"));
        poserId(type, 4L);
        LocalDate debut = LocalDate.now().plusDays(10);
        Contrat contrat = new Contrat("CTR-2026-000123", debut, debut.plusYears(1), new BigDecimal("480.00"),
                client, type);
        poserId(contrat, 5L);
        return contrat;
    }

    // ----- Identifiants, ordre des contrôles, rôles -----

    @Test
    void unIdentifiantNonNumeriqueDonne404SansLireLaBase() throws Exception {
        mvc.perform(get("/contrats/abc").session(agent())).andExpect(status().isNotFound());
        mvc.perform(post("/contrats/abc/activer").param("_csrf", SessionDeTest.JETON).param("version", "0")
                .session(agent())).andExpect(status().isNotFound());
        verifyNoInteractions(contrats);
    }

    @Test
    void unContratInconnuDonne404AvantLeControleDuRole() throws Exception {
        when(contrats.detail(999999L)).thenReturn(Optional.empty());
        mvc.perform(get("/contrats/999999/modifier").session(admin())).andExpect(status().isNotFound());
    }

    @Test
    void unAdminSurUnContratExistantRecoit403EnModification() throws Exception {
        when(contrats.detail(5L)).thenReturn(Optional.of(contratEnAttente()));
        mvc.perform(get("/contrats/5/modifier").session(admin())).andExpect(status().isForbidden());
        mvc.perform(get("/contrats/nouveau").session(admin())).andExpect(status().isForbidden());
    }

    @Test
    void unClientEstRefuseSurLesContratsDeLAgence() throws Exception {
        mvc.perform(get("/contrats").session(client())).andExpect(status().isForbidden());
        mvc.perform(get("/contrats/5").session(client())).andExpect(status().isForbidden());
        verifyNoInteractions(contrats);
    }

    @Test
    void lesEcrituresDeLAdminSontRefuseesEn403() throws Exception {
        mvc.perform(post("/contrats/5/activer").param("_csrf", SessionDeTest.JETON).param("version", "0")
                .session(admin())).andExpect(status().isForbidden());
        mvc.perform(post("/contrats/99999999/activer").param("_csrf", SessionDeTest.JETON).param("version", "0")
                .session(admin())).andExpect(status().isForbidden());
        verifyNoInteractions(contrats);
    }

    @Test
    void unAnonymeEstRenvoyeALaConnexion() throws Exception {
        mvc.perform(get("/contrats")).andExpect(status().isFound()).andExpect(redirectedUrlPattern("**/connexion"));
    }

    @Test
    void lesAdressesInconnuesDonnent404EnGetCommeEnPost() throws Exception {
        mvc.perform(post("/contrats/5/bidon").param("_csrf", SessionDeTest.JETON).param("version", "0")
                .session(agent())).andExpect(status().isNotFound());
        mvc.perform(post("/contrats/5").param("_csrf", SessionDeTest.JETON).session(agent()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/contrats/5/activer").session(agent())).andExpect(status().isNotFound());
        mvc.perform(get("/contrats/5/garanties/ajouter").session(agent())).andExpect(status().isNotFound());
    }

    // ----- Pages -----

    @Test
    void laListeAfficheLesContratsEtLeBoutonDeCreationPourLAgent() throws Exception {
        when(contrats.rechercher(null, null, null, null)).thenReturn(List.of(contratEnAttente()));
        mvc.perform(get("/contrats").session(agent()))
                .andExpect(status().isOk())
                .andExpect(view().name("contrat/liste"))
                .andExpect(content().string(containsString("CTR-2026-000123")))
                .andExpect(content().string(containsString("pastille pastille-EN_ATTENTE")))
                .andExpect(content().string(containsString("/contrats/nouveau")));
    }

    @Test
    void unFiltreInvalideEstSignaleEtLaPageAffichee() throws Exception {
        mvc.perform(get("/contrats").param("statut", "BIDON").param("clientId", "abc").session(agent()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("field-error")))
                .andExpect(content().string(containsString("form-error")));
        verify(contrats).rechercher(null, null, null, null);
    }

    @Test
    void laFicheDUnContratEnAttenteProposeActiverEtResilierALAgent() throws Exception {
        when(contrats.detail(5L)).thenReturn(Optional.of(contratEnAttente()));
        when(contrats.renouvellementDe(5L)).thenReturn(Optional.empty());
        mvc.perform(get("/contrats/5").session(agent()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/contrats/5/activer")))
                .andExpect(content().string(containsString("/contrats/5/resilier")))
                .andExpect(content().string(containsString("/paiements?contratId=5")))
                .andExpect(content().string(containsString("/contrats?clientId=7")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void laFicheVueParLAdminNePorteAucuneAction() throws Exception {
        when(contrats.detail(5L)).thenReturn(Optional.of(contratEnAttente()));
        when(contrats.renouvellementDe(5L)).thenReturn(Optional.empty());
        mvc.perform(get("/contrats/5").session(admin()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/contrats/5/activer"))))
                .andExpect(content().string(not(containsString("/contrats/5/resilier"))))
                .andExpect(content().string(containsString("/sinistres?contratId=5")));
    }

    // ----- Écritures -----

    @Test
    void unFormulaireDeCreationRefuseEstReaffiche() throws Exception {
        mvc.perform(post("/contrats/nouveau").param("_csrf", SessionDeTest.JETON).session(agent())
                        .param("clientId", "7").param("typeId", "4")
                        .param("dateDebut", "2027-03-01").param("dateFin", "2027-01-01")
                        .param("prime", "480").param("garantieIds", "9"))
                .andExpect(status().isOk())
                .andExpect(view().name("contrat/formulaire"))
                .andExpect(model().attribute("mode", "creation"))
                .andExpect(content().string(containsString("field-error")))
                .andExpect(content().string(containsString("2027-03-01")));
        verify(contrats, never()).creer(any(), any(), any(), any(), any(), any());
    }

    @Test
    void uneCreationRefuseeParLeServiceEstReaffichee() throws Exception {
        when(contrats.creer(any(), any(), any(), any(), any(), any()))
                .thenThrow(new RegleMetierException("Choisissez au moins une garantie."));
        mvc.perform(post("/contrats/nouveau").param("_csrf", SessionDeTest.JETON).session(agent())
                        .param("clientId", "7").param("typeId", "4")
                        .param("dateDebut", "2027-01-01").param("dateFin", "2027-12-31")
                        .param("prime", "480").param("garantieIds", "9"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Choisissez au moins une garantie.")));
    }

    @Test
    void uneCreationValideRedirigeVersLaFicheAvecUnMessage() throws Exception {
        when(contrats.creer(any(), any(), any(), any(), any(), any())).thenReturn(contratEnAttente());
        mvc.perform(post("/contrats/nouveau").param("_csrf", SessionDeTest.JETON).session(agent())
                        .param("clientId", "7").param("typeId", "4")
                        .param("dateDebut", "2027-01-01").param("dateFin", "2027-12-31")
                        .param("prime", "480,50").param("garantieIds", "9"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/contrats/5"))
                .andExpect(flash().attributeExists("flash"));
    }

    @Test
    void uneCreationSansJetonEstRefusee() throws Exception {
        mvc.perform(post("/contrats/nouveau").session(agent()).param("clientId", "7"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(contrats);
    }

    @Test
    void lActivationRedirigeVersLaFiche() throws Exception {
        when(contrats.activer(5L, 0L)).thenReturn(contratEnAttente());
        mvc.perform(post("/contrats/5/activer").param("_csrf", SessionDeTest.JETON).param("version", "0")
                        .session(agent()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/contrats/5"))
                .andExpect(flash().attributeExists("flash"));
    }

    @Test
    void uneActionSurUnContratInconnuDonne404() throws Exception {
        when(contrats.activer(eq(99999999L), any())).thenThrow(new ContratIntrouvableException(99999999L));
        mvc.perform(post("/contrats/99999999/activer").param("_csrf", SessionDeTest.JETON).param("version", "0")
                .session(agent())).andExpect(status().isNotFound());
    }

    @Test
    void uneActionRefuseeRevientSurLaFicheAvecLeMessage() throws Exception {
        when(contrats.suspendre(5L, 3L)).thenThrow(new RegleMetierException(ContratService.MESSAGE_CONFLIT));
        mvc.perform(post("/contrats/5/suspendre").param("_csrf", SessionDeTest.JETON).param("version", "3")
                        .session(agent()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/contrats/5"))
                .andExpect(flash().attributeExists("flash"));
    }

    @Test
    void unAjoutSansGarantieChoisieNAppellePasLeService() throws Exception {
        mvc.perform(post("/contrats/5/garanties/ajouter").param("_csrf", SessionDeTest.JETON)
                        .param("garantieId", "").param("version", "0").session(agent()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/contrats/5"));
        verify(contrats, never()).ajouterGarantie(anyLong(), any(), any());
    }

    @Test
    void uneModificationRefuseeReafficheLeFormulaireDeModification() throws Exception {
        when(contrats.modifier(eq(5L), eq(1L), any(), any(), any()))
                .thenThrow(new RegleMetierException(ContratService.MESSAGE_CONFLIT));
        when(contrats.detail(5L)).thenReturn(Optional.of(contratEnAttente()));
        mvc.perform(post("/contrats/5/modifier").param("_csrf", SessionDeTest.JETON).session(agent())
                        .param("dateDebut", "2027-01-01").param("dateFin", "2027-12-31")
                        .param("prime", "510").param("version", "1"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("mode", "modification"))
                .andExpect(content().string(containsString("modifié entre-temps")))
                .andExpect(content().string(containsString("name=\"version\"")));
    }
}
