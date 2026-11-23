package j2e_assurance.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Écrit au démarrage une ligne qui dit sur quelle base l'application travaille (adresse JDBC, sans mot de passe),
 * comme le faisait l'écouteur JPA de la version J2EE.
 */
@Component
public class JournalDemarrage {

    private static final Logger JOURNAL = LoggerFactory.getLogger(JournalDemarrage.class);

    private final String adresse;

    /**
     * @param adresse adresse JDBC de la base ({@code spring.datasource.url})
     */
    public JournalDemarrage(@Value("${spring.datasource.url}") String adresse) {
        this.adresse = adresse;
    }

    /**
     * Journalise l'adresse de la base une fois l'application prête.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void journaliser() {
        JOURNAL.info("Application prête, base : {}", adresse);
    }
}
