package j2e_assurance.config;

import jakarta.servlet.MultipartConfigElement;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Découpage des formulaires avec fichiers par Tomcat, comme dans la version J2EE ({@code @MultipartConfig} de la
 * servlet des sinistres) : l'API {@code Part} reste utilisée ({@code request.getParts()}).
 *
 * <p>Le résolveur de Spring est coupé ({@code spring.servlet.multipart.enabled=false}) : avec lui, un fichier trop
 * gros échouerait avant le contrôleur, alors que la version J2EE réaffiche le formulaire avec « trop volumineux ».
 * Spring Boot pose ce réglage sur le {@code DispatcherServlet}, ce qui permet aussi au filtre anti-falsification de
 * lire le jeton d'un formulaire avec fichiers.</p>
 */
@Configuration
public class MultipartConfig {

    /** Taille maximale d'un fichier acceptée par le conteneur (le contrôle métier s'arrête à 5 Mo). */
    public static final long TAILLE_FICHIER_CONTENEUR = 6L * 1024 * 1024;
    /** Taille maximale d'un envoi complet. */
    public static final long TAILLE_REQUETE_CONTENEUR = 32L * 1024 * 1024;
    /** Au-delà, une partie est écrite sur disque pendant le découpage. */
    private static final int SEUIL_DISQUE = 1024 * 1024;

    /**
     * Réglage du découpage (dossier temporaire du conteneur, comme avant).
     *
     * @return le réglage lu par Spring Boot pour le {@code DispatcherServlet}
     */
    @Bean
    public MultipartConfigElement multipartConfigElement() {
        return new MultipartConfigElement("", TAILLE_FICHIER_CONTENEUR, TAILLE_REQUETE_CONTENEUR, SEUIL_DISQUE);
    }
}
