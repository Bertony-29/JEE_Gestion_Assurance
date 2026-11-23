package j2e_assurance;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.context.ApplicationPidFileWriter;

/**
 * Point d'entree de la version Spring Boot de l'application de gestion d'assurance.
 *
 * <p>Le chemin de contexte, les adresses, les noms de champs et les textes sont ceux de la version J2EE, ce qui
 * permet de rejouer les memes parcours. Le numero du processus est ecrit dans le fichier designe par la propriete
 * {@code spring.pid.file} : l'outillage local s'en sert pour arreter l'application.</p>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class AssuranceSpringApplication {

    /**
     * Demarre l'application.
     *
     * @param args arguments de la ligne de commande (par exemple {@code --server.port=8085})
     */
    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(AssuranceSpringApplication.class);
        application.addListeners(new ApplicationPidFileWriter());
        application.run(args);
    }
}
