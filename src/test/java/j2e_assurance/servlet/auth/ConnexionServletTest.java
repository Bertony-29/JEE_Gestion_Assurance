package j2e_assurance.servlet.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Messages de la connexion : le refus d'un rôle sans espace se distingue de l'échec d'authentification. */
class ConnexionServletTest {

    @Test
    void leMessageDeRoleSansEspaceNommeLeRoleEtDiffereDeLEchecDAuthentification() {
        String message = ConnexionServlet.messageRoleSansEspace("COMPTABLE");
        assertTrue(message.contains("« COMPTABLE »"), message);
        assertTrue(message.contains("Contactez un administrateur."), message);
        assertNotEquals(ConnexionServlet.MESSAGE_ECHEC, message);
    }

    @Test
    void lEchecDAuthentificationGardeLeMessageUniqueDesParcours() {
        assertEquals("Identifiants incorrects.", ConnexionServlet.MESSAGE_ECHEC);
    }
}
