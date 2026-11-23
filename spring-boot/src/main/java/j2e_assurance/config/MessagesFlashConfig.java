package j2e_assurance.config;

import j2e_assurance.util.GestionnaireFlashUnique;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.DispatcherServlet;

/**
 * Remplace le gestionnaire des messages flash de Spring MVC par {@link GestionnaireFlashUnique} (un seul message à
 * la fois, le dernier). Spring MVC déclare déjà un bean {@code flashMapManager} : il est substitué après sa création
 * plutôt que redéclaré (la redéfinition de beans est refusée par Spring Boot).
 */
@Configuration
public class MessagesFlashConfig {

    /**
     * Substitue le gestionnaire des messages flash.
     *
     * @return le post-traitement des beans
     */
    @Bean
    public static BeanPostProcessor gestionnaireFlashUnique() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String nom) {
                return DispatcherServlet.FLASH_MAP_MANAGER_BEAN_NAME.equals(nom) ? new GestionnaireFlashUnique() : bean;
            }
        };
    }
}
