package j2e_assurance.servlet.paiement;

import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tâche de fond du marquage des retards, sans Tomcat ni base : la tâche est remplacée par un
 * compteur et le contexte par un faux qui garde les messages journalisés.
 */
class MarquageRetardsListenerTest {

    /** Messages reçus par {@code ServletContext.log}. */
    private final List<String> journal = new CopyOnWriteArrayList<>();

    @Test
    void laTacheEstLanceeAuDemarrage() throws InterruptedException {
        CountDownLatch lancee = new CountDownLatch(1);
        MarquageRetardsListener ecouteur = new MarquageRetardsListener(() -> {
            lancee.countDown();
            return 0;
        }, 0, 1, TimeUnit.HOURS);

        ecouteur.contextInitialized(evenement());
        try {
            assertTrue(lancee.await(5, TimeUnit.SECONDS), "premier tour lancé dès le démarrage");
        } finally {
            ecouteur.contextDestroyed(evenement());
        }
    }

    @Test
    void unTourEnEchecNEmpechePasLeSuivant() throws InterruptedException {
        AtomicInteger tours = new AtomicInteger();
        CountDownLatch deuxiemeTour = new CountDownLatch(1);
        MarquageRetardsListener ecouteur = new MarquageRetardsListener(() -> {
            if (tours.incrementAndGet() == 1) {
                throw new IllegalStateException("base injoignable");
            }
            deuxiemeTour.countDown();
            return 3;
        }, 0, 10, TimeUnit.MILLISECONDS);

        ecouteur.contextInitialized(evenement());
        try {
            assertTrue(deuxiemeTour.await(5, TimeUnit.SECONDS), "le tour suivant doit avoir lieu");
        } finally {
            ecouteur.contextDestroyed(evenement());
        }
        assertTrue(journal.stream().anyMatch(m -> m.contains("impossible")), "l'échec est journalisé");
        assertTrue(journal.stream().anyMatch(m -> m.contains("3 paiement(s)")), "le succès est journalisé");
    }

    @Test
    void lArretTermineLExecuteur() {
        MarquageRetardsListener ecouteur = new MarquageRetardsListener(() -> 0, 1, 1, TimeUnit.HOURS);
        ecouteur.contextInitialized(evenement());
        assertFalse(ecouteur.estArrete());

        ecouteur.contextDestroyed(evenement());

        assertTrue(ecouteur.estArrete(), "plus aucun tour après l'arrêt de l'application");
    }

    /** Événement portant un faux contexte qui ne sait que journaliser. */
    private ServletContextEvent evenement() {
        ServletContext contexte = (ServletContext) Proxy.newProxyInstance(
                ServletContext.class.getClassLoader(), new Class<?>[] {ServletContext.class},
                (proxy, methode, args) -> {
                    if (methode.getName().equals("log")) {
                        journal.add((String) args[0]);
                    }
                    return null;
                });
        return new ServletContextEvent(contexte);
    }
}
