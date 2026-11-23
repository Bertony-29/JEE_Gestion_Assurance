package j2e_assurance.controller.typeassurance;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import j2e_assurance.config.SecurityConfig;
import j2e_assurance.config.VueFormat;
import j2e_assurance.model.typeassurance.Garantie;
import j2e_assurance.repository.utilisateur.UtilisateurRepository;
import j2e_assurance.security.Connexions;
import j2e_assurance.security.JetonCsrfRepository;
import j2e_assurance.security.RefusAccesHandler;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.typeassurance.TypeAssuranceService;
import j2e_assurance.service.typeassurance.TypeAssuranceService.Suppression;
import j2e_assurance.support.SessionDeTest;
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
 * Garanties sans base (service simulé) : 400 et formulaire réaffiché sur saisie refusée, 404 sur identifiant inconnu
 * ou invalide, 302 après création, modification et suppression, accès réservé à l'agent et à l'administrateur.
 */
@WebMvcTest(GarantiesController.class)
@Import({SecurityConfig.class, JetonCsrfRepository.class, RefusAccesHandler.class, Connexions.class, VueFormat.class})
class GarantiesControllerTest {

    private static final String JETON = SessionDeTest.JETON;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UtilisateurRepository utilisateurs;

    @MockitoBean
    private TypeAssuranceService service;

    @BeforeEach
    void comptesActifs() {
        when(utilisateurs.roleSiActif(1L)).thenReturn(Optional.of(UtilisateurConnecte.ADMIN));
        when(utilisateurs.roleSiActif(2L)).thenReturn(Optional.of(UtilisateurConnecte.AGENT));
        when(utilisateurs.roleSiActif(3L)).thenReturn(Optional.of(UtilisateurConnecte.CLIENT));
    }

    private static MockHttpSession admin() {
        return SessionDeTest.session(1L, UtilisateurConnecte.ADMIN);
    }

    private static MockHttpSession agent() {
        return SessionDeTest.session(2L, UtilisateurConnecte.AGENT);
    }

    private static MockHttpSession client() {
        return SessionDeTest.session(3L, UtilisateurConnecte.CLIENT);
    }

    private static Garantie garantie(long id, String nom, String description) {
        Garantie garantie = new Garantie(nom, description);
        garantie.setId(id);
        return garantie;
    }

    // ------------------------------------------------------------------ lecture

    @Test
    void listeDesGarantiesPourLAgentEtLAdministrateur() throws Exception {
        when(service.listerGaranties()).thenReturn(List.of(garantie(10L, "Vol", "Vol du véhicule")));

        for (MockHttpSession session : List.of(agent(), admin())) {
            mvc.perform(get("/garanties").session(session))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("Vol du véhicule")))
                    .andExpect(content().string(containsString("/garanties/modifier?id=10")))
                    .andExpect(content().string(containsString("data-confirmer=\"Supprimer cette garantie ?\"")))
                    .andExpect(content().string(containsString("name=\"_csrf\"")));
        }
    }

    @Test
    void listeVideAfficheUnMessage() throws Exception {
        when(service.listerGaranties()).thenReturn(List.of());

        mvc.perform(get("/garanties").session(agent()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Aucune garantie.")));
    }

    @Test
    void formulaireDeCreationVideEtFormulaireDeModificationPrerempli() throws Exception {
        when(service.trouverGarantie(10L)).thenReturn(garantie(10L, "Vol", "Vol du véhicule"));

        mvc.perform(get("/garanties/nouveau").session(agent()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nouvelle garantie")));
        mvc.perform(get("/garanties/modifier").param("id", "10").session(agent()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Modifier la garantie")))
                .andExpect(content().string(containsString("value=\"Vol\"")))
                .andExpect(content().string(containsString("/garanties/modifier?id=10")));
    }

    @Test
    void modifierUneGarantieInconnueOuInvalideDonne404() throws Exception {
        mvc.perform(get("/garanties/modifier").param("id", "999999").session(agent()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/garanties/modifier").param("id", "abc").session(agent()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/garanties/modifier").session(agent())).andExpect(status().isNotFound());
        mvc.perform(post("/garanties/modifier").param("_csrf", JETON).param("id", "999999").param("nom", "Vol")
                        .session(agent()))
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ écriture

    @Test
    void nomVideDonne400EtReafficheLeFormulaire() throws Exception {
        mvc.perform(post("/garanties/nouveau").param("_csrf", JETON).param("nom", "").param("description", "vide")
                        .session(agent()))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Ce champ est obligatoire")))
                .andExpect(content().string(containsString("vide</textarea>")));
        verify(service, never()).enregistrerGarantie(any(), any(), anyMap());
    }

    @Test
    void refusDuServiceDonne400EtMessageSurLeNom() throws Exception {
        when(service.enregistrerGarantie(isNull(), any(), anyMap())).thenAnswer(appel -> {
            Map<String, String> erreurs = appel.getArgument(2);
            erreurs.put("nom", "Une garantie porte déjà ce nom.");
            return null;
        });

        mvc.perform(post("/garanties/nouveau").param("_csrf", JETON).param("nom", "vol").session(agent()))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("porte déjà ce nom")));
    }

    @Test
    void creationEtModificationRedirigentVersLaListe() throws Exception {
        when(service.enregistrerGarantie(isNull(), any(), anyMap())).thenReturn(20L);
        when(service.trouverGarantie(20L)).thenReturn(garantie(20L, "Bris de glace", null));
        when(service.enregistrerGarantie(eq(20L), any(), anyMap())).thenReturn(20L);

        mvc.perform(post("/garanties/nouveau").param("_csrf", JETON).param("nom", "Bris de glace")
                        .param("description", "Pare-brise").session(agent()))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/garanties"));
        mvc.perform(post("/garanties/modifier").param("_csrf", JETON).param("id", "20").param("nom", "Bris de glace")
                        .session(admin()))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/garanties"));
    }

    @Test
    void suppressionSelonLIssue() throws Exception {
        when(service.supprimerGarantie(1L)).thenReturn(Suppression.SUPPRIMEE);
        when(service.supprimerGarantie(2L)).thenReturn(Suppression.UTILISEE);
        when(service.supprimerGarantie(3L)).thenReturn(Suppression.INTROUVABLE);

        mvc.perform(post("/garanties/supprimer").param("_csrf", JETON).param("id", "1").session(agent()))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/garanties"));
        mvc.perform(post("/garanties/supprimer").param("_csrf", JETON).param("id", "2").session(agent()))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/garanties"));
        mvc.perform(post("/garanties/supprimer").param("_csrf", JETON).param("id", "3").session(agent()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/garanties/supprimer").param("_csrf", JETON).param("id", "abc").session(agent()))
                .andExpect(status().isNotFound());
        verify(service, never()).supprimerGarantie(isNull());
    }

    // ------------------------------------------------------------------ accès et adresses inconnues

    @Test
    void accesReserveALAgentEtALAdministrateur() throws Exception {
        mvc.perform(get("/garanties")).andExpect(status().isFound())
                .andExpect(header().string("Location", "http://localhost/connexion"));
        mvc.perform(get("/garanties").session(client())).andExpect(status().isForbidden());
        mvc.perform(post("/garanties/nouveau").param("_csrf", JETON).param("nom", "Intrus").session(client()))
                .andExpect(status().isForbidden());
        verify(service, never()).enregistrerGarantie(any(), any(), anyMap());
    }

    @Test
    void postSansJetonEstRefuse() throws Exception {
        mvc.perform(post("/garanties/nouveau").param("nom", "Intrus").session(agent()))
                .andExpect(status().isForbidden());
        verify(service, never()).enregistrerGarantie(any(), any(), anyMap());
    }

    @Test
    void adresseInconnueDonne404EnGetEtEnPost() throws Exception {
        mvc.perform(get("/garanties/inconnue").session(agent())).andExpect(status().isNotFound());
        mvc.perform(post("/garanties/inconnue").param("_csrf", JETON).session(agent()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/garanties/supprimer").session(agent())).andExpect(status().isNotFound());
        mvc.perform(post("/garanties").param("_csrf", JETON).session(agent())).andExpect(status().isNotFound());
    }
}
