package j2e_assurance.service.paiement;

import java.time.LocalDate;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Marque les retards de paiement en tâche de fond, pour qu'aucun affichage (GET) n'écrive en base (remplace
 * {@code MarquageRetardsListener}).
 *
 * <p>Peu après le démarrage de l'application, un tour passe {@code EN_RETARD} les paiements {@code EN_ATTENTE} dont
 * l'échéance est dépassée ({@link PaiementService#marquerRetards(LocalDate)}), puis recommence une heure après la fin
 * du tour précédent. Un retard apparaît donc au plus une heure après le passage de l'échéance, ce qui suffit :
 * l'échéance se compte en jours. Si la base n'est pas joignable, le tour est journalisé et le suivant réessaie.</p>
 *
 * <p>Bean créé seulement si {@code assurance.retards.actif} vaut {@code true} (faux dans les tests sur base, qui ne
 * doivent pas voir la table changer pendant qu'ils tournent). Les tâches planifiées sont activées par
 * {@code config/Ordonnancement}.</p>
 */
@Component
@ConditionalOnProperty(name = "assurance.retards.actif", havingValue = "true")
public class MarquageRetards {

    /** Attente avant le premier tour, en secondes. */
    static final long DELAI_INITIAL_SECONDES = 30;

    /** Écart entre la fin d'un tour et le début du suivant, en secondes (une heure). */
    static final long PERIODE_SECONDES = 3600;

    private static final Logger JOURNAL = LoggerFactory.getLogger(MarquageRetards.class);

    private final PaiementService paiementService;

    /**
     * @param paiementService service des paiements, qui ouvre la transaction du marquage
     */
    public MarquageRetards(PaiementService paiementService) {
        this.paiementService = paiementService;
    }

    /**
     * Un tour : marque les retards à la date du jour et journalise le résultat. Toute exception est attrapée et
     * journalisée : le tour suivant réessaie.
     */
    @Scheduled(initialDelay = DELAI_INITIAL_SECONDES, fixedDelay = PERIODE_SECONDES, timeUnit = TimeUnit.SECONDS)
    public void tour() {
        try {
            int nb = paiementService.marquerRetards(LocalDate.now());
            if (nb > 0) {
                JOURNAL.info("Marquage des retards : {} paiement(s) passé(s) en retard.", nb);
            }
        } catch (RuntimeException e) {
            JOURNAL.warn("Marquage des retards impossible, nouvel essai au prochain tour.", e);
        }
    }
}
