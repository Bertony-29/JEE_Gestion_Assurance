package j2e_assurance.filter;

import j2e_assurance.filter.FiltreAcces.Decision;
import j2e_assurance.persistence.BaseIndisponibleException;
import j2e_assurance.util.SessionUtil;
import jakarta.persistence.PersistenceException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.hibernate.exception.JDBCConnectionException;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Table des adresses et des droits du filtre commun (section 6 du contrat). */
class FiltreAccesTest {

    @Test
    void lesAdressesPubliquesSontOuvertes() {
        for (String chemin : new String[] {"/", "/index.jsp", "/connexion", "/inscription", "/deconnexion",
                "/assets/css/app.css", "/assets"}) {
            assertTrue(FiltreAcces.estPublique(chemin), chemin);
            assertEquals(Decision.AUTORISE, FiltreAcces.decider("GET", chemin, null, false), chemin);
        }
        assertFalse(FiltreAcces.estPublique("/assetsx"));
        assertFalse(FiltreAcces.estPublique("/connexion/autre"));
    }

    @Test
    void sansSessionOnPartVersLaConnexion() {
        for (String chemin : new String[] {"/profil", "/admin", "/agent/clients", "/espace-client", "/contrats",
                "/paiements", "/statistiques", "/inconnue"}) {
            assertEquals(Decision.CONNEXION, FiltreAcces.decider("GET", chemin, null, false), chemin);
        }
    }

    @Test
    void chaqueAdresseExigeSonRole() {
        verifier("/profil", "CLIENT", "AGENT", "ADMIN");
        verifier("/profil/mot-de-passe", "CLIENT", "AGENT", "ADMIN");
        verifier("/admin", "ADMIN");
        verifier("/admin/utilisateurs/3", "ADMIN");
        verifier("/admin/roles", "ADMIN");
        verifier("/admin/types-assurance/nouveau", "ADMIN");
        verifier("/agent", "AGENT");
        verifier("/agent/clients/7", "AGENT");
        verifier("/garanties", "AGENT", "ADMIN");
        verifier("/contrats/12", "AGENT", "ADMIN");
        verifier("/sinistres", "AGENT", "ADMIN");
        verifier("/paiements/generer", "AGENT", "ADMIN");
        verifier("/statistiques", "AGENT", "ADMIN");
        verifier("/espace-client", "CLIENT");
        verifier("/espace-client/contrats/4", "CLIENT");
        verifier("/espace-client/sinistres", "CLIENT");
        verifier("/espace-client/paiements/payer", "CLIENT");
        verifier("/espace-client/assistant", "CLIENT");
    }

    @Test
    void lAdministrateurConsulteContratsEtSinistresSansEcrire() {
        assertEquals(Set.of("AGENT"), FiltreAcces.rolesAutorises("POST", "/contrats/activer"));
        assertEquals(Set.of("AGENT"), FiltreAcces.rolesAutorises("POST", "/sinistres/statut"));
        assertEquals(Decision.INTERDIT, FiltreAcces.decider("POST", "/contrats", "ADMIN", true));
        assertEquals(Decision.AUTORISE, FiltreAcces.decider("POST", "/contrats", "AGENT", true));
        assertEquals(Decision.AUTORISE, FiltreAcces.decider("GET", "/sinistres/3", "ADMIN", true));
    }

    @Test
    void lesPrefixesNeDebordentPas() {
        assertEquals(Set.of(), FiltreAcces.rolesAutorises("GET", "/administration"));
        assertEquals(Set.of(), FiltreAcces.rolesAutorises("GET", "/agents"));
        assertEquals(Set.of(), FiltreAcces.rolesAutorises("GET", "/espace-clients"));
    }

    @Test
    void trouveLaBaseIndisponibleDansLesCauses() {
        BaseIndisponibleException cause = new BaseIndisponibleException("base absente");
        assertSame(cause, FiltreAcces.trouverBaseIndisponible(cause));
        assertSame(cause, FiltreAcces.trouverBaseIndisponible(new ServletException("jsp", cause)));
        assertSame(cause, FiltreAcces.trouverBaseIndisponible(
                new RuntimeException(new IllegalStateException(cause))));
        assertNull(FiltreAcces.trouverBaseIndisponible(new IllegalStateException("autre")));
    }

    @Test
    void leCheminEstCeluiQueTomcatAResolu() {
        assertEquals("/admin/utilisateurs", FiltreAcces.cheminResolu("/admin", "/utilisateurs"));
        assertEquals("/admin", FiltreAcces.cheminResolu("/admin", null));
        assertEquals("/", FiltreAcces.cheminResolu("", "/"));
        assertEquals("/", FiltreAcces.cheminResolu("", null));
        assertEquals(Decision.INTERDIT, FiltreAcces.decider("GET",
                FiltreAcces.cheminResolu("/admin", null), "CLIENT", true));
    }

    @Test
    void lesAdressesAvecPointVirguleOuRemonteeSontRefusees() {
        assertTrue(FiltreAcces.adresseSuspecte("/admin;x"));
        assertTrue(FiltreAcces.adresseSuspecte("/assets/..;/admin"));
        assertTrue(FiltreAcces.adresseSuspecte("/assets/../admin"));
        assertTrue(FiltreAcces.adresseSuspecte("/assets/%2e%2e/admin"));
        assertTrue(FiltreAcces.adresseSuspecte("/assets/%2E%2e/admin"));
        assertFalse(FiltreAcces.adresseSuspecte("/admin/utilisateurs"));
        assertFalse(FiltreAcces.adresseSuspecte("/assets/css/app.css"));
        assertFalse(FiltreAcces.adresseSuspecte("/espace-client/sinistres/piece"));
    }

    @Test
    void leRoleEstReluEnBaseACHaqueRequete() {
        assertEquals("AGENT", FiltreAcces.roleAJour(Optional.of("AGENT")));
        assertEquals("CLIENT", FiltreAcces.roleAJour(Optional.of("CLIENT")));
        assertNull(FiltreAcces.roleAJour(Optional.empty()), "compte désactivé ou introuvable");
        assertNull(FiltreAcces.roleAJour(Optional.of("STAGIAIRE")), "rôle hors CLIENT, AGENT, ADMIN");
    }

    @Test
    void uneConnexionPerdueEnCoursDeRouteEstUneBaseIndisponible() {
        SQLTransientConnectionException delai = new SQLTransientConnectionException(
                "GestionAssurancePool - Connection is not available, request timed out after 10000ms.", "08001");
        assertNotNull(FiltreAcces.trouverBaseIndisponible(
                new JDBCConnectionException("Unable to acquire JDBC Connection", delai)));
        assertNotNull(FiltreAcces.trouverBaseIndisponible(
                new PersistenceException(new SQLException("Connection refused", "08006"))));
        assertNull(FiltreAcces.trouverBaseIndisponible(
                new PersistenceException(new SQLException("duplicate key", "23505"))));
    }

    @Test
    void laBaseTombeeApresLeDemarrageDonne503EtNon500() throws Exception {
        FiltreAcces filtre = new FiltreAcces(id -> {
            throw new JDBCConnectionException("Unable to acquire JDBC Connection",
                    new SQLTransientConnectionException("Connection is not available, request timed out", "08001"));
        });
        filtre.init(proxy(FilterConfig.class, (m, a) -> "getServletContext".equals(m)
                ? proxy(ServletContext.class, (m2, a2) -> null) : null));

        Map<String, Object> attributs = new HashMap<>(Map.of(SessionUtil.UTILISATEUR_ID, 7L,
                SessionUtil.ROLE, SessionUtil.CLIENT));
        HttpSession session = proxy(HttpSession.class,
                (m, a) -> "getAttribute".equals(m) ? attributs.get((String) a[0]) : null);
        HttpServletRequest requete = proxy(HttpServletRequest.class, (m, a) -> switch (m) {
            case "getCharacterEncoding" -> "UTF-8";
            case "getRequestURI" -> "/j2e_assurance/profil";
            case "getServletPath" -> "/profil";
            case "getMethod" -> "GET";
            case "getContextPath" -> "/j2e_assurance";
            case "getSession" -> session;
            default -> null;
        });
        Integer[] erreur = {null};
        HttpServletResponse reponse = proxy(HttpServletResponse.class, (m, a) -> switch (m) {
            case "sendError" -> {
                erreur[0] = (Integer) a[0];
                yield null;
            }
            case "isCommitted" -> false;
            default -> null;
        });
        boolean[] suite = {false};
        FilterChain chaine = (req, resp) -> suite[0] = true;

        filtre.doFilter(requete, reponse, chaine);

        assertEquals(HttpServletResponse.SC_SERVICE_UNAVAILABLE, erreur[0]);
        assertFalse(suite[0], "la requête ne va pas plus loin");
    }

    /** Objet simulé : chaque appel est confié à {@code reponse} (nom de méthode, arguments). */
    private static <T> T proxy(Class<T> type, BiFunction<String, Object[], Object> reponse) {
        return type.cast(Proxy.newProxyInstance(FiltreAccesTest.class.getClassLoader(), new Class<?>[] {type},
                (objet, methode, arguments) -> reponse.apply(methode.getName(), arguments)));
    }

    private static void verifier(String chemin, String... autorises) {
        Set<String> attendus = Set.of(autorises);
        for (String role : new String[] {"CLIENT", "AGENT", "ADMIN"}) {
            Decision attendue = attendus.contains(role) ? Decision.AUTORISE : Decision.INTERDIT;
            assertEquals(attendue, FiltreAcces.decider("GET", chemin, role, true), chemin + " pour " + role);
        }
    }
}
