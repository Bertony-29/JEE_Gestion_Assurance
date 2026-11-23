package j2e_assurance.controller.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Limite de questions de l'assistant, comptée par client et non par session (sans base).
 */
class AssistantControllerLimiteTest {

    @Test
    void laLimiteSuitLeClientEtSeLibereApresUneMinute() {
        Long client = -101L;
        long debut = 1_000_000L;
        for (int i = 0; i < 12; i++) {
            assertTrue(AssistantController.requeteAutorisee(client, debut + i));
        }
        // Une nouvelle session du même client ne remet pas le compte à zéro.
        assertFalse(AssistantController.requeteAutorisee(client, debut + 30_000L));
        // Un autre client garde sa propre limite.
        assertTrue(AssistantController.requeteAutorisee(-102L, debut + 30_000L));
        // Une minute après la première question, une place se libère.
        assertTrue(AssistantController.requeteAutorisee(client, debut + 60_000L));
    }
}
