package j2e_assurance.service.paiement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.persistence.EntityManagerFactory;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Tâche de fond du marquage des retards, sans base (transposé de {@code MarquageRetardsListenerTest}) : le service
 * est simulé, le journal est capté sur la sortie de l'application.
 */
@ExtendWith(OutputCaptureExtension.class)
class MarquageRetardsTest {

    @Test
    void unTourMarqueLesRetardsALaDateDuJourEtJournaliseLeNombre(CapturedOutput sortie) {
        PaiementService service = mock(PaiementService.class);
        when(service.marquerRetards(any())).thenReturn(3);

        new MarquageRetards(service).tour();

        verify(service).marquerRetards(LocalDate.now());
        assertTrue(sortie.getOut().contains("Marquage des retards : 3 paiement(s) passé(s) en retard."),
                "le succès est journalisé");
    }

    @Test
    void unTourEnEchecNEmpechePasLeSuivant(CapturedOutput sortie) {
        PaiementService service = mock(PaiementService.class);
        when(service.marquerRetards(any()))
                .thenThrow(new IllegalStateException("base injoignable"))
                .thenReturn(2);
        MarquageRetards marquage = new MarquageRetards(service);

        marquage.tour();
        marquage.tour();

        verify(service, times(2)).marquerRetards(any());
        assertTrue(sortie.getOut().contains("Marquage des retards impossible, nouvel essai au prochain tour."),
                "l'échec est journalisé");
        assertTrue(sortie.getOut().contains("2 paiement(s)"), "le tour suivant a eu lieu");
    }

    @Test
    void premierTourPeuApresLeDemarragePuisToutesLesHeures() throws NoSuchMethodException {
        Method tour = MarquageRetards.class.getMethod("tour");
        Scheduled planification = tour.getAnnotation(Scheduled.class);

        assertEquals(30, planification.initialDelay());
        assertEquals(3600, planification.fixedDelay());
        assertEquals(TimeUnit.SECONDS, planification.timeUnit());
    }

    @Test
    void laTacheNExisteQueSiLaProprieteLActive() {
        ApplicationContextRunner contexte = new ApplicationContextRunner()
                .withBean(EntityManagerFactory.class, () -> mock(EntityManagerFactory.class))
                .withBean(PaiementService.class, () -> mock(PaiementService.class))
                .withUserConfiguration(MarquageRetards.class);

        contexte.withPropertyValues("assurance.retards.actif=true")
                .run(c -> assertEquals(1, c.getBeanNamesForType(MarquageRetards.class).length));
        contexte.withPropertyValues("assurance.retards.actif=false")
                .run(c -> assertEquals(0, c.getBeanNamesForType(MarquageRetards.class).length));
        contexte.run(c -> assertEquals(0, c.getBeanNamesForType(MarquageRetards.class).length));
    }
}
