package j2e_assurance.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests de {@link FiltreCsrf} sans conteneur : session, requête et réponse sont simulées par des proxys
 * qui ne répondent qu'aux méthodes utilisées par le filtre.
 */
class FiltreCsrfTest {

    /** Session simulée : une table d'attributs. */
    private static HttpSession session() {
        Map<String, Object> attributs = new HashMap<>();
        return (HttpSession) Proxy.newProxyInstance(FiltreCsrfTest.class.getClassLoader(),
                new Class<?>[]{HttpSession.class}, (proxy, methode, arguments) -> switch (methode.getName()) {
                    case "getAttribute" -> attributs.get((String) arguments[0]);
                    case "setAttribute" -> attributs.put((String) arguments[0], arguments[1]);
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == arguments[0];
                    default -> null;
                });
    }

    /** Requête simulée ; {@code session} vaut {@code null} tant qu'aucune n'est créée. */
    private static final class Requete {
        HttpSession session;
        final Map<String, String> parametres = new HashMap<>();
        final Map<String, String> entetes = new HashMap<>();
        final String methode;
        final String chemin;

        Requete(String methode, String chemin, HttpSession session) {
            this.methode = methode;
            this.chemin = chemin;
            this.session = session;
        }

        HttpServletRequest proxy() {
            return (HttpServletRequest) Proxy.newProxyInstance(FiltreCsrfTest.class.getClassLoader(),
                    new Class<?>[]{HttpServletRequest.class}, (proxy, m, arguments) -> switch (m.getName()) {
                        case "getMethod" -> methode;
                        case "getServletPath" -> chemin;
                        case "getParameter" -> parametres.get((String) arguments[0]);
                        case "getHeader" -> entetes.get((String) arguments[0]);
                        case "getSession" -> {
                            boolean creer = arguments == null || (Boolean) arguments[0];
                            if (session == null && creer) {
                                session = session();
                            }
                            yield session;
                        }
                        default -> null;
                    });
        }
    }

    /** Réponse simulée : retient le code d'erreur envoyé. */
    private static final class Reponse {
        Integer erreur;

        HttpServletResponse proxy() {
            return (HttpServletResponse) Proxy.newProxyInstance(FiltreCsrfTest.class.getClassLoader(),
                    new Class<?>[]{HttpServletResponse.class}, (proxy, m, arguments) -> {
                        if ("sendError".equals(m.getName())) {
                            erreur = (Integer) arguments[0];
                        }
                        return null;
                    });
        }
    }

    /** Passe une requête dans le filtre ; rend vrai si la suite de la chaîne a été appelée. */
    private static boolean filtrer(Requete requete, Reponse reponse) throws Exception {
        boolean[] suite = {false};
        FilterChain chaine = (req, resp) -> suite[0] = true;
        new FiltreCsrf().doFilter(requete.proxy(), reponse.proxy(), chaine);
        return suite[0];
    }

    @Test
    void seulesLesMethodesQuiModifientSontControlees() {
        assertFalse(FiltreCsrf.controleExige("GET"));
        assertFalse(FiltreCsrf.controleExige("head"));
        assertFalse(FiltreCsrf.controleExige("OPTIONS"));
        assertTrue(FiltreCsrf.controleExige("POST"));
        assertTrue(FiltreCsrf.controleExige("PUT"));
        assertTrue(FiltreCsrf.controleExige("DELETE"));
        assertTrue(FiltreCsrf.controleExige("PATCH"));
    }

    @Test
    void leJetonEstCreeUneFoisParSession() {
        HttpSession session = session();
        String jeton = FiltreCsrf.jeton(session);
        assertEquals(43, jeton.length(), "32 octets en Base64 sans remplissage");
        assertEquals(jeton, FiltreCsrf.jeton(session));
        assertEquals(jeton, session.getAttribute(FiltreCsrf.ATTRIBUT_SESSION));
        assertNotEquals(jeton, FiltreCsrf.jeton(session()), "deux sessions, deux jetons");
    }

    @Test
    void leJetonDoitEtreCeluiDeLaSession() {
        HttpSession session = session();
        String jeton = FiltreCsrf.jeton(session);
        assertTrue(FiltreCsrf.jetonValide(session, jeton));
        assertFalse(FiltreCsrf.jetonValide(session, null));
        assertFalse(FiltreCsrf.jetonValide(session, ""));
        assertFalse(FiltreCsrf.jetonValide(session, jeton + "x"));
        assertFalse(FiltreCsrf.jetonValide(session, FiltreCsrf.jeton(session())), "jeton d'une autre session");
        assertFalse(FiltreCsrf.jetonValide(null, jeton), "pas de session");
        assertFalse(FiltreCsrf.jetonValide(session(), jeton), "session sans jeton");
    }

    @Test
    void unChangementDIdentifiantDeSessionDonneUnJetonNeuf() {
        HttpSession session = session();
        String avant = FiltreCsrf.jeton(session);
        new FiltreCsrf().sessionIdChanged(new HttpSessionEvent(session), "ancien");
        String apres = FiltreCsrf.jeton(session);
        assertNotEquals(avant, apres);
        assertFalse(FiltreCsrf.jetonValide(session, avant));
        assertTrue(FiltreCsrf.jetonValide(session, apres));
    }

    @Test
    void unePageDemandeeEnGetCreeLeJetonEtPasse() throws Exception {
        Requete requete = new Requete("GET", "/connexion", null);
        Reponse reponse = new Reponse();
        assertTrue(filtrer(requete, reponse));
        assertNull(reponse.erreur);
        assertNotNull(requete.session);
        assertNotNull(requete.session.getAttribute(FiltreCsrf.ATTRIBUT_SESSION));
    }

    @Test
    void uneRessourceStatiqueNeCreePasDeSession() throws Exception {
        Requete requete = new Requete("GET", "/assets/js/assistant.js", null);
        assertTrue(filtrer(requete, new Reponse()));
        assertNull(requete.session);
    }

    @Test
    void unPostSansJetonRecoit403() throws Exception {
        HttpSession session = session();
        FiltreCsrf.jeton(session);
        Reponse reponse = new Reponse();
        assertFalse(filtrer(new Requete("POST", "/profil", session), reponse));
        assertEquals(HttpServletResponse.SC_FORBIDDEN, reponse.erreur);
    }

    @Test
    void unPostSansSessionRecoit403() throws Exception {
        Requete requete = new Requete("POST", "/connexion", null);
        requete.parametres.put(FiltreCsrf.PARAMETRE, "nimporte");
        Reponse reponse = new Reponse();
        assertFalse(filtrer(requete, reponse));
        assertEquals(HttpServletResponse.SC_FORBIDDEN, reponse.erreur);
    }

    @Test
    void unPostAvecUnJetonFauxOuDUneAutreSessionRecoit403() throws Exception {
        HttpSession session = session();
        FiltreCsrf.jeton(session);
        for (String faux : new String[]{"faux", FiltreCsrf.jeton(session())}) {
            Requete requete = new Requete("POST", "/profil", session);
            requete.parametres.put(FiltreCsrf.PARAMETRE, faux);
            Reponse reponse = new Reponse();
            assertFalse(filtrer(requete, reponse));
            assertEquals(HttpServletResponse.SC_FORBIDDEN, reponse.erreur);
        }
    }

    @Test
    void unPostAvecLeBonJetonPasseParLeChampOuParLEnTete() throws Exception {
        HttpSession session = session();
        String jeton = FiltreCsrf.jeton(session);

        Requete parChamp = new Requete("POST", "/profil", session);
        parChamp.parametres.put(FiltreCsrf.PARAMETRE, jeton);
        Reponse reponse = new Reponse();
        assertTrue(filtrer(parChamp, reponse));
        assertNull(reponse.erreur);

        Requete parEntete = new Requete("DELETE", "/profil", session);
        parEntete.entetes.put(FiltreCsrf.ENTETE, jeton);
        assertTrue(filtrer(parEntete, new Reponse()));
    }
}
