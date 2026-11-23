package j2e_assurance.controller.sinistre;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import j2e_assurance.config.SecurityConfig;
import j2e_assurance.config.VueFormat;
import j2e_assurance.model.contrat.Contrat;
import j2e_assurance.model.sinistre.PieceJustificative;
import j2e_assurance.model.sinistre.Sinistre;
import j2e_assurance.model.utilisateur.Utilisateur;
import j2e_assurance.repository.utilisateur.UtilisateurRepository;
import j2e_assurance.security.Connexions;
import j2e_assurance.security.JetonCsrfRepository;
import j2e_assurance.security.RefusAccesHandler;
import j2e_assurance.service.sinistre.ControlePieces;
import j2e_assurance.service.sinistre.RefusSinistreException;
import j2e_assurance.service.sinistre.SinistreService;
import j2e_assurance.service.sinistre.StockagePieces;
import j2e_assurance.support.SessionDeTest;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockPart;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Adresses du client sous {@code /espace-client/sinistres}, sans base : service simulé, sécurité et vues réelles.
 */
@WebMvcTest(ClientSinistresController.class)
@Import({SecurityConfig.class, JetonCsrfRepository.class, RefusAccesHandler.class, Connexions.class, VueFormat.class})
class ClientSinistresControllerTest {

    private static final long CLIENT = 1L;
    private static final byte[] PDF = "%PDF-1.4\ncontenu".getBytes(StandardCharsets.US_ASCII);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UtilisateurRepository utilisateurs;

    @MockitoBean
    private SinistreService service;

    @TempDir
    Path dossierPieces;

    @BeforeEach
    void comptes() {
        when(utilisateurs.roleSiActif(CLIENT)).thenReturn(Optional.of("CLIENT"));
        when(utilisateurs.roleSiActif(2L)).thenReturn(Optional.of("AGENT"));
        // sans contrat actif, la page n'affiche pas le formulaire (ni ses messages d'erreur)
        when(service.contratsDeclarables(CLIENT)).thenReturn(List.of(sinistre().getContrat()));
    }

    private static MockHttpSession client() {
        return SessionDeTest.session(CLIENT, "CLIENT");
    }

    /** Sinistre de démonstration (identifiant 7), contrat et client renseignés. */
    static Sinistre sinistre() {
        Utilisateur client = new Utilisateur("Martin", "Sophie");
        client.setEmail("sophie.martin@exemple.fr");
        ReflectionTestUtils.setField(client, "id", CLIENT);
        Contrat contrat = new Contrat("CT-TEST-0001", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31),
                new BigDecimal("120.00"), client, 1L);
        ReflectionTestUtils.setField(contrat, "id", 3L);
        Sinistre sinistre = new Sinistre();
        ReflectionTestUtils.setField(sinistre, "id", 7L);
        sinistre.setNumero("SIN-2026-ABCDEF12");
        sinistre.setContrat(contrat);
        sinistre.setDateSinistre(LocalDate.of(2026, 3, 14));
        sinistre.setTypeSinistre("DEGATS_DES_EAUX");
        sinistre.setDescription("Fuite sous l'évier de la cuisine");
        sinistre.setMontantEstime(new BigDecimal("1234.50"));
        return sinistre;
    }

    @Test
    void laListeAfficheLesSinistresDuClientAvecLeursLibelles() throws Exception {
        when(service.listerPourClient(CLIENT, null)).thenReturn(List.of(sinistre()));
        mvc.perform(get("/espace-client/sinistres").session(client()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("SIN-2026-ABCDEF12")))
                .andExpect(content().string(containsString("class=\"pastille pastille-DECLARE\">Déclaré<")))
                .andExpect(content().string(containsString("Dégâts des eaux")))
                .andExpect(content().string(containsString("14/03/2026")))
                .andExpect(content().string(containsString("1 234,50")));
    }

    @Test
    void leDetailAfficheLeFormulaireDePiecesAvecLeJetonDansLAdresse() throws Exception {
        when(service.trouverPourClient(CLIENT, 7L)).thenReturn(sinistre());
        mvc.perform(get("/espace-client/sinistres/7").session(client()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sinistre SIN-2026-ABCDEF12")))
                .andExpect(content().string(containsString(
                        "/espace-client/sinistres/7/pieces?_csrf=" + SessionDeTest.JETON)));
    }

    @Test
    void unIdentifiantNonNumeriqueDonne404() throws Exception {
        mvc.perform(get("/espace-client/sinistres/abc").session(client()))
                .andExpect(status().isNotFound());
        verify(service, never()).trouverPourClient(any(), any());
    }

    @Test
    void leSinistreDUnAutreClientDonne404() throws Exception {
        when(service.trouverPourClient(CLIENT, 8L)).thenThrow(RefusSinistreException.introuvable());
        mvc.perform(get("/espace-client/sinistres/8").session(client()))
                .andExpect(status().isNotFound());
    }

    @Test
    void uneAdresseInconnueDonne404EnLectureCommeEnEcriture() throws Exception {
        mvc.perform(get("/espace-client/sinistres/7/inconnu").session(client()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/espace-client/sinistres/inconnu").param("_csrf", SessionDeTest.JETON)
                        .session(client()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/espace-client/sinistres").param("_csrf", SessionDeTest.JETON).session(client()))
                .andExpect(status().isNotFound());
    }

    @Test
    void unAgentEstRefuseSurLEspaceClient() throws Exception {
        mvc.perform(get("/espace-client/sinistres").session(SessionDeTest.session(2L, "AGENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void leFormulaireDeDeclarationPorteLeJetonDansLAdresse() throws Exception {
        Sinistre exemple = sinistre();
        when(service.contratsDeclarables(CLIENT)).thenReturn(List.of(exemple.getContrat()));
        mvc.perform(get("/espace-client/sinistres/declarer").session(client()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "/espace-client/sinistres/declarer?_csrf=" + SessionDeTest.JETON)))
                .andExpect(content().string(containsString("enctype=\"multipart/form-data\"")))
                .andExpect(content().string(containsString("CT-TEST-0001 (du 01/01/2026 au 31/12/2026)")));
    }

    @Test
    void uneDeclarationSansContratNonMultipartRepond400() throws Exception {
        mvc.perform(post("/espace-client/sinistres/declarer").param("_csrf", SessionDeTest.JETON)
                        .session(client()))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("encodage multipart/form-data")))
                .andExpect(content().string(containsString("Choisissez un contrat.")));
        verify(service, never()).declarer(any(), any(), anyList());
    }

    @Test
    void uneDeclarationMultipartSansContratReafficheLeFormulaire() throws Exception {
        mvc.perform(multipart("/espace-client/sinistres/declarer").param("_csrf", SessionDeTest.JETON)
                        .param("dateSinistre", LocalDate.now().minusDays(1).toString())
                        .param("typeSinistre", "VOL")
                        .param("description", "Vol du vélo dans le garage")
                        .param("montantEstime", "300")
                        .session(client()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Choisissez un contrat.")))
                .andExpect(content().string(containsString("Vol du vélo dans le garage")));
        verify(service, never()).declarer(any(), any(), anyList());
    }

    @Test
    void uneDeclarationValideRedirigeVersLeSuivi() throws Exception {
        when(service.declarer(eq(CLIENT), any(), anyList())).thenReturn(sinistre());
        mvc.perform(multipart("/espace-client/sinistres/declarer")
                        .part(new MockPart("pieces", "constat.pdf", PDF))
                        .param("_csrf", SessionDeTest.JETON)
                        .param("contratId", "3")
                        .param("dateSinistre", LocalDate.now().minusDays(1).toString())
                        .param("typeSinistre", "VOL")
                        .param("description", "Vol du vélo dans le garage")
                        .param("montantEstime", "300,00")
                        .session(client()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/espace-client/sinistres/7"));
    }

    @Test
    void uneDeclarationSansJetonEstRefusee() throws Exception {
        mvc.perform(multipart("/espace-client/sinistres/declarer").param("contratId", "3").session(client()))
                .andExpect(status().isForbidden());
        verify(service, never()).declarer(any(), any(), anyList());
    }

    @Test
    void unAjoutDePieceRefuseReafficheLeSuiviAvecLeMessage() throws Exception {
        Sinistre exemple = sinistre();
        when(service.trouverPourClient(CLIENT, 7L)).thenReturn(exemple);
        doThrow(RefusSinistreException.regle("pieces",
                        "Le fichier « virus.exe » n'est pas permis : seuls les PDF, JPEG et PNG sont acceptés."))
                .when(service).ajouterPieces(eq(CLIENT), eq(7L), anyList());
        mvc.perform(multipart("/espace-client/sinistres/7/pieces")
                        .part(new MockPart("pieces", "virus.exe", new byte[]{'M', 'Z'}))
                        .param("_csrf", SessionDeTest.JETON)
                        .session(client()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("seuls les PDF, JPEG et PNG")));
    }

    @Test
    void leTelechargementPoseLeTypeEtLeNomDeLaPiece() throws Exception {
        StockagePieces stockage = new StockagePieces(dossierPieces);
        PieceJustificative piece = new PieceJustificative();
        piece.setNomFichier("constat amiable.pdf");
        piece.setTypeMime(ControlePieces.PDF);
        piece.setCheminStockage(stockage.enregistrer(PDF, ControlePieces.PDF));
        when(service.trouverPiece(CLIENT, 5L)).thenReturn(piece);
        when(service.getStockage()).thenReturn(stockage);
        mvc.perform(get("/espace-client/sinistres/pieces/5").session(client()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("application/pdf")))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"constat amiable.pdf\"; filename*=UTF-8''constat%20amiable.pdf"))
                .andExpect(content().bytes(PDF));
    }

    @Test
    void laPieceDUnAutreClientDonne404() throws Exception {
        when(service.trouverPiece(CLIENT, 6L)).thenThrow(RefusSinistreException.introuvable());
        mvc.perform(get("/espace-client/sinistres/pieces/6").session(client()))
                .andExpect(status().isNotFound())
                .andExpect(header().doesNotExist("Content-Disposition"));
    }
}
