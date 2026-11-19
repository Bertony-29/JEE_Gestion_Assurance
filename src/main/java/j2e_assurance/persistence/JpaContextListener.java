package j2e_assurance.persistence;

import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import java.util.Optional;

/**
 * Ouvre l'unique EntityManagerFactory au démarrage de l'application et la ferme à l'arrêt.
 * Si la base n'est pas joignable, l'application démarre quand même : les pages qui ont besoin
 * de la base répondent 503 jusqu'à ce qu'elle le redevienne.
 */
@WebListener
public final class JpaContextListener implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent event) {
        ServletContext contexte = event.getServletContext();
        Optional<DatabaseConfig> configuration;
        try {
            configuration = DatabaseConfig.depuisEnvironnement();
        } catch (IllegalArgumentException exception) {
            contexte.log("Configuration de la base invalide : " + exception.getMessage());
            return;
        }
        if (configuration.isEmpty()) {
            contexte.log("Base de données non configurée (SUPABASE_DB_PASSWORD absente) : "
                    + "les pages qui en dépendent répondront 503.");
            return;
        }

        try {
            JpaManager.initialiser(configuration.orElseThrow());
            contexte.log("Connexion PostgreSQL active : " + configuration.orElseThrow().descriptionSecurisee());
        } catch (RuntimeException exception) {
            contexte.log("Connexion PostgreSQL indisponible : les pages qui en dépendent répondront 503.",
                    exception);
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        JpaManager.fermer();
    }
}
