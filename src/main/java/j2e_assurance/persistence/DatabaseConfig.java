package j2e_assurance.persistence;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Configuration de connexion construite depuis les variables d'environnement.
 * Le mot de passe n'est jamais écrit dans persistence.xml ni affiché dans les journaux.
 */
public final class DatabaseConfig {
    public static final String DEFAULT_URL =
            "jdbc:postgresql://aws-0-eu-west-1.pooler.supabase.com:5432/postgres"
                    + "?sslmode=require&connectTimeout=10&socketTimeout=30&tcpKeepAlive=true";
    public static final String DEFAULT_USER = "postgres.ijhizlqsurnohxecfryg";

    private final String url;
    private final String user;
    private final String password;

    private DatabaseConfig(String url, String user, String password) {
        this.url = exigerUrlJdbc(url);
        this.user = exigerValeur(user, "L'utilisateur PostgreSQL est obligatoire.");
        this.password = exigerSecret(password);
    }

    public static Optional<DatabaseConfig> depuisEnvironnement() {
        return depuisEnvironnement(System.getenv());
    }

    static Optional<DatabaseConfig> depuisEnvironnement(Map<String, String> environnement) {
        Objects.requireNonNull(environnement, "L'environnement est obligatoire.");
        String password = environnement.get("SUPABASE_DB_PASSWORD");
        if (password == null || password.isBlank()) {
            return Optional.empty();
        }
        String url = valeurOuDefaut(environnement.get("SUPABASE_DB_URL"), DEFAULT_URL);
        String user = valeurOuDefaut(environnement.get("SUPABASE_DB_USER"), DEFAULT_USER);
        return Optional.of(new DatabaseConfig(url, user, password));
    }

    Map<String, Object> proprietesJpa() {
        Map<String, Object> proprietes = new LinkedHashMap<>();
        proprietes.put("jakarta.persistence.jdbc.url", url);
        proprietes.put("jakarta.persistence.jdbc.user", user);
        proprietes.put("jakarta.persistence.jdbc.password", password);
        // Le schéma est partagé avec les autres parties : aucune mutation automatique.
        proprietes.put("hibernate.hbm2ddl.auto", "none");
        return proprietes;
    }

    public String descriptionSecurisee() {
        return user + " via " + hoteDepuisUrl(url);
    }

    private static String exigerUrlJdbc(String valeur) {
        String nettoyee = exigerValeur(valeur, "L'URL PostgreSQL est obligatoire.");
        if (!nettoyee.startsWith("jdbc:postgresql://")) {
            throw new IllegalArgumentException("L'URL doit utiliser JDBC PostgreSQL.");
        }
        return nettoyee;
    }

    private static String exigerValeur(String valeur, String message) {
        String nettoyee = nettoyer(valeur);
        if (nettoyee.isEmpty()) {
            throw new IllegalArgumentException(message);
        }
        return nettoyee;
    }

    private static String exigerSecret(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException("Le mot de passe PostgreSQL est obligatoire.");
        }
        // Ne pas normaliser un secret : les espaces peuvent faire partie du mot de passe.
        return valeur;
    }

    private static String valeurOuDefaut(String valeur, String valeurParDefaut) {
        String nettoyee = nettoyer(valeur);
        return nettoyee.isEmpty() ? valeurParDefaut : nettoyee;
    }

    private static String nettoyer(String valeur) {
        return valeur == null ? "" : valeur.trim();
    }

    private static String hoteDepuisUrl(String url) {
        String sansPrefixe = url.substring("jdbc:postgresql://".length());
        int fin = sansPrefixe.indexOf('/');
        return fin >= 0 ? sansPrefixe.substring(0, fin) : sansPrefixe;
    }

    @Override
    public String toString() {
        return "DatabaseConfig{" + descriptionSecurisee() + ", password=***}";
    }
}
