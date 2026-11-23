package j2e_assurance.servlet.paiement;

import j2e_assurance.service.paiement.PaiementService;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import java.time.LocalDate;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.IntSupplier;

/**
 * Marque les retards de paiement en tâche de fond, pour qu'aucun affichage (GET) n'écrive en base.
 *
 * Au démarrage de l'application, un fil unique passe {@code EN_RETARD} les paiements
 * {@code EN_ATTENTE} dont l'échéance est dépassée ({@link PaiementService#marquerRetards(LocalDate)}),
 * puis recommence toutes les heures. Un retard apparaît donc au plus une heure après le passage
 * de l'échéance, ce qui suffit : l'échéance se compte en jours.
 *
 * Le premier tour attend quelques secondes : l'ordre des écouteurs n'est pas garanti et la
 * connexion est ouverte par {@code JpaContextListener}. Si la base n'est pas joignable, le tour
 * est journalisé et le suivant réessaie : une exception non attrapée arrêterait tous les tours.
 */
@WebListener
public class MarquageRetardsListener implements ServletContextListener {

    /** Attente avant le premier tour, en secondes. */
    static final long DELAI_INITIAL_SECONDES = 30;

    /** Écart entre la fin d'un tour et le début du suivant, en secondes (une heure). */
    static final long PERIODE_SECONDES = 3600;

    /** Nom du fil de la tâche, visible dans les outils de diagnostic de la JVM. */
    static final String NOM_FIL = "marquage-retards";

    private final IntSupplier marquage;
    private final long delaiInitial;
    private final long periode;
    private final TimeUnit unite;
    private ScheduledExecutorService executeur;

    /**
     * Écouteur créé par Tomcat : marque les retards en base à la date du jour.
     */
    public MarquageRetardsListener() {
        this(() -> new PaiementService().marquerRetards(LocalDate.now()),
                DELAI_INITIAL_SECONDES, PERIODE_SECONDES, TimeUnit.SECONDS);
    }

    /**
     * Écouteur avec une tâche et des délais choisis, pour les tests sans Tomcat ni base.
     *
     * @param marquage     tâche d'un tour, qui rend le nombre de paiements passés en retard
     * @param delaiInitial attente avant le premier tour
     * @param periode      écart entre deux tours
     * @param unite        unité des deux délais
     */
    MarquageRetardsListener(IntSupplier marquage, long delaiInitial, long periode, TimeUnit unite) {
        this.marquage = marquage;
        this.delaiInitial = delaiInitial;
        this.periode = periode;
        this.unite = unite;
    }

    /**
     * Lance le fil de marquage : premier tour après le délai initial, puis un tour par période.
     *
     * @param event événement de démarrage, qui donne le contexte où journaliser
     */
    @Override
    public void contextInitialized(ServletContextEvent event) {
        ServletContext contexte = event.getServletContext();
        executeur = Executors.newSingleThreadScheduledExecutor(tache -> {
            Thread fil = new Thread(tache, NOM_FIL);
            fil.setDaemon(true);
            return fil;
        });
        executeur.scheduleWithFixedDelay(() -> tour(contexte), delaiInitial, periode, unite);
    }

    /**
     * Arrête le fil de marquage, en interrompant un tour en cours.
     *
     * @param event événement d'arrêt de l'application
     */
    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if (executeur == null) {
            return;
        }
        executeur.shutdownNow();
        try {
            executeur.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Indique si le fil est arrêté (pour les tests). */
    boolean estArrete() {
        return executeur != null && executeur.isTerminated();
    }

    /**
     * Un tour : marque les retards et journalise le résultat. Toute exception est attrapée et
     * journalisée, sinon l'exécuteur annulerait sans bruit les tours suivants.
     */
    private void tour(ServletContext contexte) {
        try {
            int nb = marquage.getAsInt();
            if (nb > 0) {
                contexte.log("Marquage des retards : " + nb + " paiement(s) passé(s) en retard.");
            }
        } catch (RuntimeException e) {
            contexte.log("Marquage des retards impossible, nouvel essai au prochain tour.", e);
        }
    }
}
