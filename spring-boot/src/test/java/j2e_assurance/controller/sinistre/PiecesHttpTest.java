package j2e_assurance.controller.sinistre;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests de {@link PiecesHttp#estMultipart(HttpServletRequest)} sans conteneur : la requête est
 * simulée par un proxy qui ne répond qu'à {@code getContentType()}.
 */
class PiecesHttpTest {

    private static HttpServletRequest requete(String typeContenu) {
        return (HttpServletRequest) Proxy.newProxyInstance(PiecesHttpTest.class.getClassLoader(),
                new Class<?>[]{HttpServletRequest.class},
                (proxy, methode, arguments) -> "getContentType".equals(methode.getName()) ? typeContenu : null);
    }

    @Test
    void reconnaitUnEnvoiMultipart() {
        assertTrue(PiecesHttp.estMultipart(requete("multipart/form-data; boundary=----abc")));
        assertTrue(PiecesHttp.estMultipart(requete("Multipart/Form-Data; boundary=x")));
    }

    @Test
    void refuseUnEnvoiNonMultipart() {
        assertFalse(PiecesHttp.estMultipart(requete("application/x-www-form-urlencoded")));
        assertFalse(PiecesHttp.estMultipart(requete("text/plain")));
        assertFalse(PiecesHttp.estMultipart(requete(null)));
    }
}
