package j2e_assurance.persistence;

import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import java.util.Optional;

/** Initialise et ferme proprement JPA avec le cycle de vie de Tomcat. */
@WebListener
public final class JpaContextListener implements ServletContextListener {
    public static final String ATTRIBUT_CONNEXION_ACTIVE = "connexionBaseActive";

    @Override
    public void contextInitialized(ServletContextEvent event) {
        ServletContext contexte = event.getServletContext();
        Optional<DatabaseConfig> configuration = DatabaseConfig.depuisEnvironnement();
        if (configuration.isEmpty()) {
            contexte.setAttribute(ATTRIBUT_CONNEXION_ACTIVE, false);
            contexte.log("Base Supabase non configurée : mode démonstration conservé.");
            return;
        }

        try {
            JpaManager.initialiser(configuration.orElseThrow());
            contexte.setAttribute(ATTRIBUT_CONNEXION_ACTIVE, true);
            contexte.log("Connexion Supabase active : "
                    + configuration.orElseThrow().descriptionSecurisee());
        } catch (RuntimeException exception) {
            contexte.setAttribute(ATTRIBUT_CONNEXION_ACTIVE, false);
            contexte.log("Connexion Supabase indisponible : mode démonstration conservé.", exception);
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        JpaManager.fermer();
    }
}
