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
import j2e_assurance.model.typeassurance.TypeAssurance;
import j2e_assurance.repository.utilisateur.UtilisateurRepository;
import j2e_assurance.security.Connexions;
import j2e_assurance.security.JetonCsrfRepository;
import j2e_assurance.security.RefusAccesHandler;
import j2e_assurance.security.UtilisateurConnecte;
import j2e_assurance.service.typeassurance.TypeAssuranceService;
import j2e_assurance.service.typeassurance.TypeAssuranceService.Suppression;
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
 * Types d'assurance sans base (service simulé) : 400 et formulaire réaffiché sur saisie refusée, 404 sur identifiant
 * inconnu ou invalide, 302 après création, modification, activation et suppression, accès réservé à l'administrateur.
 */
@WebMvcTest(TypesAssuranceController.class)
@Import({SecurityConfig.class, JetonCsrfRepository.class, RefusAccesHandler.class, Connexions.class, VueFormat.class})
class TypesAssuranceControllerTest {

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
    }

    private static MockHttpSession admin() {
        return SessionDeTest.session(1L, UtilisateurConnecte.ADMIN);
    }

    private static MockHttpSession agent() {
        return SessionDeTest.session(2L, UtilisateurConnecte.AGENT);
    }

    private static Garantie garantie(long id, String nom, String description) {
        Garantie garantie = new Garantie(nom, description);
        garantie.setId(id);
        return garantie;
    }

    private static TypeAssurance type(long id, String nom, String code) {
        TypeAssurance type = new TypeAssurance(nom, "Description du type", new BigDecimal("450.00"));
        type.setId(id);
        type.setCode(code);
        type.ajouterGarantie(garantie(10L, "Vol", "Vol du véhicule"));
        return type;
    }

    // ------------------------------------------------------------------ lecture

    @Test
    void listeDesTypesPourLAdministrateur() throws Exception {
        when(service.listerTypes()).thenReturn(List.of(type(1L, "Auto", "AUTO")));

        mvc.perform(get("/admin/types-assurance").session(admin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Auto")))
                .andExpect(content().string(containsString("pastille pastille-ACTIF")))
                .andExpect(content().string(containsString("/admin/types-assurance/detail?id=1")));
    }

    @Test
    void listeVideAfficheUnMessage() throws Exception {
        when(service.listerTypes()).thenReturn(List.of());

        mvc.perform(get("/admin/types-assurance").session(admin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Aucun type d'assurance.")));
    }

    @Test
    void detailAfficheLaPrimeIndicativeEtLeCalculPropre() throws Exception {
        when(service.trouverType(1L)).thenReturn(type(1L, "Auto", "AUTO"));

        mvc.perform(get("/admin/types-assurance/detail").param("id", "1").session(admin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Prime annuelle indicative")))
                .andExpect(content().string(containsString("Calcul propre à ce type")))
                .andExpect(content().string(containsString("data-confirmer=\"Supprimer ce type ?\"")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void detailAvecUnCodeInconnuUtiliseLeCalculParDefaut() throws Exception {
        when(service.trouverType(2L)).thenReturn(type(2L, "Cyber", "CYBER"));

        mvc.perform(get("/admin/types-assurance/detail").param("id", "2").session(admin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Calcul par défaut")));
    }

    @Test
    void detailDUnIdentifiantInconnuOuInvalideDonne404() throws Exception {
        mvc.perform(get("/admin/types-assurance/detail").param("id", "999999").session(admin()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/admin/types-assurance/detail").param("id", "abc").session(admin()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/admin/types-assurance/detail").session(admin())).andExpect(status().isNotFound());
    }

    @Test
    void formulaireDeCreationVideEtFormulaireDeModificationPrerempli() throws Exception {
        when(service.listerGaranties()).thenReturn(List.of(garantie(10L, "Vol", null), garantie(11L, "Incendie", null)));
        when(service.trouverType(1L)).thenReturn(type(1L, "Auto", "AUTO"));

        mvc.perform(get("/admin/types-assurance/nouveau").session(admin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nouveau type d'assurance")))
                .andExpect(content().string(containsString("name=\"garanties\"")));
        mvc.perform(get("/admin/types-assurance/modifier").param("id", "1").session(admin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Modifier le type d'assurance")))
                .andExpect(content().string(containsString("value=\"Auto\"")))
                .andExpect(content().string(containsString("/admin/types-assurance/modifier?id=1")))
                .andExpect(content().string(containsString("checked=\"checked\"")));
        mvc.perform(get("/admin/types-assurance/modifier").param("id", "999999").session(admin()))
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ écriture

    @Test
    void formulaireVideDonne400EtReafficheLesErreurs() throws Exception {
        mvc.perform(post("/admin/types-assurance/nouveau").param("_csrf", JETON).param("nom", "")
                        .param("prixBase", "100").session(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Ce champ est obligatoire")))
                .andExpect(content().string(containsString("class=\"field-error\"")));
        verify(service, never()).enregistrerType(any(), any(), anyMap());
    }

    @Test
    void prixEtCodeInvalidesDonnent400() throws Exception {
        mvc.perform(post("/admin/types-assurance/nouveau").param("_csrf", JETON).param("nom", "Nouveau")
                        .param("prixBase", "abc").session(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("doit être un nombre")))
                .andExpect(content().string(containsString("value=\"Nouveau\"")));
        mvc.perform(post("/admin/types-assurance/nouveau").param("_csrf", JETON).param("nom", "Nouveau")
                        .param("prixBase", "100").param("code", "1A").param("garanties", "x").session(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("commence par une lettre")))
                .andExpect(content().string(containsString("Une garantie cochée est invalide")));
    }

    @Test
    void refusDuServiceDonne400EtMessageSurLeChamp() throws Exception {
        when(service.enregistrerType(isNull(), any(), anyMap())).thenAnswer(appel -> {
            Map<String, String> erreurs = appel.getArgument(2);
            erreurs.put("nom", "Un type d'assurance porte déjà ce nom.");
            return null;
        });

        mvc.perform(post("/admin/types-assurance/nouveau").param("_csrf", JETON).param("nom", "auto")
                        .param("prixBase", "100").session(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("porte déjà ce nom")));
    }

    @Test
    void creationReussieRedirigeVersLeDetail() throws Exception {
        when(service.enregistrerType(isNull(), any(), anyMap())).thenReturn(7L);

        mvc.perform(post("/admin/types-assurance/nouveau").param("_csrf", JETON).param("nom", "Nouveau")
                        .param("prixBase", "100,50").param("code", "nouveau").param("garanties", "10", "11")
                        .session(admin()))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/admin/types-assurance/detail?id=7"));
    }

    @Test
    void modificationReussieEtTypeInconnu() throws Exception {
        when(service.trouverType(7L)).thenReturn(type(7L, "Auto", "AUTO"));
        when(service.enregistrerType(eq(7L), any(), anyMap())).thenReturn(7L);

        mvc.perform(post("/admin/types-assurance/modifier").param("_csrf", JETON).param("id", "7")
                        .param("nom", "Auto").param("prixBase", "450").session(admin()))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/admin/types-assurance/detail?id=7"));
        mvc.perform(post("/admin/types-assurance/modifier").param("_csrf", JETON).param("id", "999999")
                        .param("nom", "Auto").param("prixBase", "450").session(admin()))
                .andExpect(status().isNotFound());
    }

    @Test
    void activationAccepteeRefuseeOuInconnue() throws Exception {
        when(service.changerActivation(7L, false)).thenReturn(true);

        mvc.perform(post("/admin/types-assurance/activer").param("_csrf", JETON).param("id", "7")
                        .param("actif", "false").session(admin()))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/admin/types-assurance/detail?id=7"));
        mvc.perform(post("/admin/types-assurance/activer").param("_csrf", JETON).param("id", "7")
                        .param("actif", "peut-etre").session(admin()))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/admin/types-assurance/activer").param("_csrf", JETON).param("id", "999999")
                        .param("actif", "true").session(admin()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/admin/types-assurance/activer").param("_csrf", JETON).param("id", "abc")
                        .param("actif", "true").session(admin()))
                .andExpect(status().isNotFound());
    }

    @Test
    void suppressionSelonLIssue() throws Exception {
        when(service.supprimerType(1L)).thenReturn(Suppression.SUPPRIMEE);
        when(service.supprimerType(2L)).thenReturn(Suppression.UTILISEE);
        when(service.supprimerType(3L)).thenReturn(Suppression.INTROUVABLE);

        mvc.perform(post("/admin/types-assurance/supprimer").param("_csrf", JETON).param("id", "1")
                        .session(admin()))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/admin/types-assurance"));
        mvc.perform(post("/admin/types-assurance/supprimer").param("_csrf", JETON).param("id", "2")
                        .session(admin()))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/admin/types-assurance/detail?id=2"));
        mvc.perform(post("/admin/types-assurance/supprimer").param("_csrf", JETON).param("id", "3")
                        .session(admin()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/admin/types-assurance/supprimer").param("_csrf", JETON).param("id", "abc")
                        .session(admin()))
                .andExpect(status().isNotFound());
        verify(service, never()).supprimerType(isNull());
    }

    // ------------------------------------------------------------------ accès et adresses inconnues

    @Test
    void accesReserveALAdministrateur() throws Exception {
        mvc.perform(get("/admin/types-assurance")).andExpect(status().isFound())
                .andExpect(header().string("Location", "http://localhost/connexion"));
        mvc.perform(get("/admin/types-assurance").session(agent())).andExpect(status().isForbidden());
        mvc.perform(post("/admin/types-assurance/supprimer").param("_csrf", JETON).param("id", "1")
                        .session(agent()))
                .andExpect(status().isForbidden());
        verify(service, never()).supprimerType(any());
    }

    @Test
    void postSansJetonEstRefuse() throws Exception {
        mvc.perform(post("/admin/types-assurance/nouveau").param("nom", "Nouveau").param("prixBase", "100")
                        .session(admin()))
                .andExpect(status().isForbidden());
        verify(service, never()).enregistrerType(any(), any(), anyMap());
    }

    @Test
    void adresseInconnueDonne404EnGetEtEnPost() throws Exception {
        mvc.perform(get("/admin/types-assurance/inconnue").session(admin())).andExpect(status().isNotFound());
        mvc.perform(post("/admin/types-assurance/inconnue").param("_csrf", JETON).session(admin()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/admin/types-assurance/detail").param("_csrf", JETON).session(admin()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/admin/types-assurance/activer").session(admin())).andExpect(status().isNotFound());
    }
}
