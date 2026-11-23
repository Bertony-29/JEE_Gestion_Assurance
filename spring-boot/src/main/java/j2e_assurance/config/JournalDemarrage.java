package j2e_assurance.config;

import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import com.zaxxer.hikari.HikariDataSource;

/**
 * Écrit au démarrage une ligne qui dit sur quelle base l'application travaille (adresse sans mot de passe), comme le
 * faisait l'écouteur JPA de la version J2EE.
 */
@Component
public class JournalDemarrage {

    private static final Logger JOURNAL = LoggerFactory.getLogger(JournalDemarrage.class);

    private final DataSource source;

    /**
     * @param source source de données de l'application
     */
    public JournalDemarrage(DataSource source) {
        this.source = source;
    }

    /**
     * Journalise l'adresse de la base une fois l'application prête.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void journaliser() {
        String adresse = source instanceof HikariDataSource hikari ? hikari.getJdbcUrl() : source.getClass().getName();
        JOURNAL.info("Application prête, base : {}", adresse);
    }
}
