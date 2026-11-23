package j2e_assurance.controller.client;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import j2e_assurance.config.SecurityConfig;
import j2e_assurance.config.VueFormat;
import j2e_assurance.model.assistant.ContexteClient;
import j2e_assurance.model.assistant.MessageConversation;
import j2e_assurance.repository.assistant.ContexteClientRepository;
import j2e_assurance.repository.utilisateur.UtilisateurRepository;
import j2e_assurance.security.Connexions;
import j2e_assurance.security.JetonCsrfRepository;
import j2e_assurance.security.RefusAccesHandler;
import j2e_assurance.service.assistant.AssistantServiceFactory;
import j2e_assurance.support.SessionDeTest;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Assistant de l'espace client sans base (contexte du client et réponses simulés) : droits par rôle, question
 * acceptée puis historique en session, question refusée (400), limite de débit (429, comptée par client), effacement,
 * repli sur l'assistant local quand l'API est indisponible, attrape-tout limité à l'assistant.
 */
@WebMvcTest(AssistantController.class)
@Import({SecurityConfig.class, JetonCsrfRepository.class, RefusAccesHandler.class, Connexions.class, VueFormat.class,
        AssistantControllerTest.Assistant.class})
class AssistantControllerTest {

    private static final String ADRESSE = "/espace-client/assistant";
    private static final String HISTORIQUE = "historiqueAssistant";
    private static final String AVERTISSEMENT = "avertissementAssistant";
    private static final String QUESTION = "Quels sont mes contrats actifs ?";

    /** Compte les appels de l'assistant et peut simuler une panne de l'API. */
    @TestConfiguration
    static class Assistant {
        static final AtomicInteger APPELS = new AtomicInteger();
        static volatile RuntimeException panne;

        @Bean
        AssistantServiceFactory.Selection selection() {
            return new AssistantServiceFactory.Selection((question, contexte) -> {
                APPELS.incrementAndGet();
                if (panne != null) {
                    throw panne;
                }
                return "Réponse à : " + question;
            }, false, null);
        }
    }

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UtilisateurRepository utilisateurs;

    @MockitoBean
    private ContexteClientRepository contextes;

    @BeforeEach
    void preparer() {
        Assistant.APPELS.set(0);
        Assistant.panne = null;
        when(utilisateurs.roleSiActif(2L)).thenReturn(Optional.of("AGENT"));
        when(utilisateurs.roleSiActif(3L)).thenReturn(Optional.of("ADMIN"));
        when(contextes.charger(any(Long.class))).thenReturn(new ContexteClient(1L, "Sophie", "Martin",
                List.of(), List.of(), List.of(), List.of(), List.of()));
    }

    /** Session d'un client ; chaque test prend son propre identifiant, la limite de débit étant comptée par client. */
    private MockHttpSession client(long id) {
        when(utilisateurs.roleSiActif(id)).thenReturn(Optional.of("CLIENT"));
        return SessionDeTest.session(id, "CLIENT");
    }

    @SuppressWarnings("unchecked")
    private static List<MessageConversation> historique(MockHttpSession session) {
        return (List<MessageConversation>) session.getAttribute(HISTORIQUE);
    }

    @Test
    void unVisiteurAnonymeEstRenvoyeVersLaConnexion() throws Exception {
        mvc.perform(get(ADRESSE))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", endsWith("/connexion")));
    }

    @Test
    void unAgentEtUnAdministrateurSontRefuses() throws Exception {
        for (long id : new long[]{2L, 3L}) {
            String role = id == 2L ? "AGENT" : "ADMIN";
            mvc.perform(get(ADRESSE).session(SessionDeTest.session(id, role))).andExpect(status().isForbidden());
            mvc.perform(post(ADRESSE).session(SessionDeTest.session(id, role))
                            .param("_csrf", SessionDeTest.JETON).param("question", "Bonjour"))
                    .andExpect(status().isForbidden());
        }
        assertEquals(0, Assistant.APPELS.get());
    }

    @Test
    void leClientVoitLaConversationVideEtLesSixSuggestions() throws Exception {
        mvc.perform(get(ADRESSE).session(client(101L)))
                .andExpect(status().isOk())
                .andExpect(view().name("client/assistant"))
                .andExpect(model().attribute("assistantIaActive", false))
                .andExpect(model().attribute("longueurMax", 500))
                .andExpect(content().string(containsString("Comment puis-je vous aider ?")))
                .andExpect(content().string(containsString("Mode démonstration")))
                .andExpect(content().string(containsString("Bienvenue dans votre assistant")))
                .andExpect(content().string(containsString("name=\"question\" value=\"Où en est mon dernier sinistre ?\"")))
                .andExpect(content().string(not(containsString("Nouvelle conversation"))))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void uneQuestionValideEstRepondueGardeeEnSessionPuisAffichee() throws Exception {
        MockHttpSession session = client(102L);
        mvc.perform(post(ADRESSE).session(session).param("_csrf", SessionDeTest.JETON).param("question", "  " + QUESTION + " "))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(ADRESSE));

        List<MessageConversation> messages = historique(session);
        assertEquals(2, messages.size());
        assertEquals(MessageConversation.Auteur.CLIENT, messages.get(0).getAuteur());
        assertEquals(QUESTION, messages.get(0).getContenu());
        assertEquals(MessageConversation.Auteur.ASSISTANT, messages.get(1).getAuteur());
        assertEquals("Réponse à : " + QUESTION, messages.get(1).getContenu());

        mvc.perform(get(ADRESSE).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("chat-message chat-message-client")))
                .andExpect(content().string(containsString("chat-message chat-message-assistant")))
                .andExpect(content().string(containsString("Réponse à : Quels sont mes contrats actifs ?")))
                .andExpect(content().string(containsString("Nouvelle conversation")));
    }

    @Test
    void lHistoriqueEstBorneAVingtMessages() throws Exception {
        MockHttpSession session = client(103L);
        for (int i = 1; i <= 11; i++) {
            mvc.perform(post(ADRESSE).session(session).param("_csrf", SessionDeTest.JETON).param("question", "Question " + i))
                    .andExpect(status().isFound());
        }
        List<MessageConversation> messages = historique(session);
        assertEquals(AssistantController.NOMBRE_MAX_MESSAGES, messages.size());
        assertEquals("Question 2", messages.get(0).getContenu());
        assertEquals("Réponse à : Question 11", messages.get(messages.size() - 1).getContenu());
    }

    @Test
    void uneQuestionVideOuDeSeulsEspacesEstRefusee() throws Exception {
        MockHttpSession session = client(104L);
        for (String saisie : new String[]{"", "     "}) {
            mvc.perform(post(ADRESSE).session(session).param("_csrf", SessionDeTest.JETON).param("question", saisie))
                    .andExpect(status().isBadRequest())
                    .andExpect(view().name("client/assistant"))
                    .andExpect(content().string(containsString("Veuillez saisir une question.")));
        }
        mvc.perform(post(ADRESSE).session(session).param("_csrf", SessionDeTest.JETON))
                .andExpect(status().isBadRequest());
        assertEquals(0, Assistant.APPELS.get());
        assertEquals(List.of(), historique(session), "aucun message gardé après les refus");
    }

    @Test
    void uneQuestionDeCinqCentUneCaracteresEstRefuseeEtGardeeDansLeChamp() throws Exception {
        String longue = "a".repeat(501);
        mvc.perform(post(ADRESSE).session(client(105L)).param("_csrf", SessionDeTest.JETON).param("question", longue))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("ne doit pas dépasser 500 caractères")))
                .andExpect(content().string(containsString(">" + longue + "</textarea>")));
        assertEquals(0, Assistant.APPELS.get());
    }

    @Test
    void uneQuestionAvecUneBaliseEstEchappeeALAffichage() throws Exception {
        MockHttpSession session = client(106L);
        mvc.perform(post(ADRESSE).session(session).param("_csrf", SessionDeTest.JETON)
                        .param("question", "<script>alert(1)</script> contrats"))
                .andExpect(status().isFound());
        mvc.perform(get(ADRESSE).session(session))
                .andExpect(content().string(containsString("&lt;script&gt;")))
                .andExpect(content().string(not(containsString("<script>alert(1)"))));
    }

    @Test
    void laTreiziemeQuestionDeLaMinuteRecoitUn429SansAppelDeLAssistant() throws Exception {
        MockHttpSession session = client(107L);
        for (int i = 1; i <= 12; i++) {
            mvc.perform(post(ADRESSE).session(session).param("_csrf", SessionDeTest.JETON).param("question", QUESTION + " (" + i + ")"))
                    .andExpect(status().isFound());
        }
        mvc.perform(post(ADRESSE).session(session).param("_csrf", SessionDeTest.JETON).param("question", QUESTION + " (13)"))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().string(containsString("Trop de questions ont été envoyées.")))
                .andExpect(content().string(containsString(">" + QUESTION + " (13)</textarea>")));
        assertEquals(12, Assistant.APPELS.get());
    }

    @Test
    void laLimiteSuitLeClientEtNonLaSession() throws Exception {
        for (int i = 1; i <= 12; i++) {
            mvc.perform(post(ADRESSE).session(client(108L)).param("_csrf", SessionDeTest.JETON).param("question", QUESTION))
                    .andExpect(status().isFound());
        }
        // Nouvelle session du même client : la limite reste atteinte.
        mvc.perform(post(ADRESSE).session(client(108L)).param("_csrf", SessionDeTest.JETON).param("question", QUESTION))
                .andExpect(status().isTooManyRequests());
        // Un autre client garde sa propre limite.
        mvc.perform(post(ADRESSE).session(client(109L)).param("_csrf", SessionDeTest.JETON).param("question", QUESTION))
                .andExpect(status().isFound());
    }

    @Test
    void effacerVideLHistoriqueEtLAvertissementPuisRedirige() throws Exception {
        MockHttpSession session = client(110L);
        mvc.perform(post(ADRESSE).session(session).param("_csrf", SessionDeTest.JETON).param("question", QUESTION))
                .andExpect(status().isFound());
        assertNotNull(session.getAttribute(HISTORIQUE));
        session.setAttribute(AVERTISSEMENT, "Une réponse locale a été utilisée.");

        mvc.perform(post(ADRESSE).session(session).param("_csrf", SessionDeTest.JETON).param("action", "effacer"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(ADRESSE));
        assertNull(session.getAttribute(HISTORIQUE));
        assertNull(session.getAttribute(AVERTISSEMENT));
        assertEquals(1, Assistant.APPELS.get());

        mvc.perform(get(ADRESSE).session(session))
                .andExpect(content().string(containsString("Bienvenue dans votre assistant")))
                .andExpect(content().string(not(containsString("Nouvelle conversation"))));
    }

    @Test
    void sansJetonOuAvecUnJetonFauxLaQuestionEstRefuseeEtRienNEstGarde() throws Exception {
        MockHttpSession session = client(111L);
        mvc.perform(post(ADRESSE).session(session).param("question", QUESTION)).andExpect(status().isForbidden());
        mvc.perform(post(ADRESSE).session(session).param("_csrf", "faux").param("question", QUESTION))
                .andExpect(status().isForbidden());
        assertEquals(0, Assistant.APPELS.get());
        assertNull(session.getAttribute(HISTORIQUE));
    }

    @Test
    void quandLApiEstIndisponibleLaReponseVientDeLAssistantLocalAvecUnAvertissementAffichePuisConsomme() throws Exception {
        Assistant.panne = new IllegalStateException("panne simulée");
        MockHttpSession session = client(112L);
        mvc.perform(post(ADRESSE).session(session).param("_csrf", SessionDeTest.JETON).param("question", QUESTION))
                .andExpect(status().isFound());

        List<MessageConversation> messages = historique(session);
        assertEquals(2, messages.size());
        assertFalse(messages.get(1).getContenu().startsWith("Réponse à"), "réponse de l'assistant local");
        assertEquals("Le service distant est temporairement indisponible : une réponse locale a été utilisée.",
                session.getAttribute(AVERTISSEMENT));

        mvc.perform(get(ADRESSE).session(session))
                .andExpect(content().string(containsString("class=\"form-warning\"")))
                .andExpect(content().string(containsString("Le service distant est temporairement indisponible")));
        mvc.perform(get(ADRESSE).session(session))
                .andExpect(content().string(not(containsString("form-warning"))));
    }

    @Test
    void lesAdressesInconnuesSousLAssistantRepondent404() throws Exception {
        MockHttpSession session = client(113L);
        mvc.perform(get(ADRESSE + "/inconnue").session(session)).andExpect(status().isNotFound());
        mvc.perform(post(ADRESSE + "/inconnue").session(session).param("_csrf", SessionDeTest.JETON))
                .andExpect(status().isNotFound());
    }
}
