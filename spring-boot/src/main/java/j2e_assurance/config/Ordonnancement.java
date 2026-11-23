package j2e_assurance.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Active les tâches planifiées ({@code @Scheduled}), qui remplacent l'écouteur de démarrage de la version J2EE
 * (passage des échéances en retard). Chaque tâche est conditionnée par sa propriété ({@code assurance.retards.actif}).
 */
@Configuration
@EnableScheduling
public class Ordonnancement {
}
