package j2e_assurance.persistence;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Configuration de connexion construite depuis les variables d'environnement.
 * <ul>
 *   <li>{@code SUPABASE_DB_URL} : adresse JDBC PostgreSQL (défaut : celle du groupe) ;</li>
 *   <li>{@code SUPABASE_DB_USER} : utilisateur (défaut : celui du groupe) ;</li>
 *   <li>{@code SUPABASE_DB_PASSWORD} : mot de passe, repli sur l'ancienne {@code SUPABASE_MOT_DE_PASSE} ;</li>
 *   <li>{@code ASSURANCE_HBM2DDL} (facultative) : {@code none}, {@code validate} ou {@code update} ;
 *       absente, la valeur de {@code persistence.xml} s'applique.</li>
 * </ul>
 * Le mot de passe n'est jamais écrit dans persistence.xml ni affiché dans les journaux.
 */
public final class DatabaseConfig {
    /** Adresse utilisée si {@code SUPABASE_DB_URL} est absente. */
    public static final String DEFAULT_URL =
            "jdbc:postgresql://aws-0-eu-west-1.pooler.supabase.com:5432/postgres"
                    + "?sslmode=require&connectTimeout=10&socketTimeout=30&tcpKeepAlive=true";
    /** Utilisateur utilisé si {@code SUPABASE_DB_USER} est absente. */
    public static final String DEFAULT_USER = "postgres.ijhizlqsurnohxecfryg";

    /** Valeurs admises pour {@code ASSURANCE_HBM2DDL}. */
    public static final Set<String> VALEURS_HBM2DDL = Set.of("none", "validate", "update");

    private final String url;
    private final String user;
    private final String password;
    private final String hbm2ddl;

    private DatabaseConfig(String url, String user, String password, String hbm2ddl) {
        this.url = exigerUrlJdbc(url);
        this.user = exigerValeur(user, "L'utilisateur PostgreSQL est obligatoire.");
        this.password = exigerSecret(password);
        this.hbm2ddl = verifierHbm2ddl(hbm2ddl);
    }

    /**
     * Construit la configuration depuis les variables d'environnement du processus.
     *
     * @return la configuration, ou vide si aucun mot de passe n'est défini
     */
    public static Optional<DatabaseConfig> depuisEnvironnement() {
        return depuisEnvironnement(System.getenv());
    }

    /**
     * Construit la configuration depuis un jeu de variables donné.
     *
     * @param environnement les variables (nom vers valeur)
     * @return la configuration, ou vide si aucun mot de passe n'est défini
     * @throws IllegalArgumentException si une valeur fournie est invalide
     */
    static Optional<DatabaseConfig> depuisEnvironnement(Map<String, String> environnement) {
        Objects.requireNonNull(environnement, "L'environnement est obligatoire.");
        String password = environnement.get("SUPABASE_DB_PASSWORD");
        if (password == null || password.isBlank()) {
            password = environnement.get("SUPABASE_MOT_DE_PASSE");
        }
        if (password == null || password.isBlank()) {
            return Optional.empty();
        }
        String url = valeurOuDefaut(environnement.get("SUPABASE_DB_URL"), DEFAULT_URL);
        String user = valeurOuDefaut(environnement.get("SUPABASE_DB_USER"), DEFAULT_USER);
        return Optional.of(new DatabaseConfig(url, user, password, environnement.get("ASSURANCE_HBM2DDL")));
    }

    /**
     * Construit une configuration explicite (tests avec base).
     *
     * @param url adresse JDBC PostgreSQL
     * @param user utilisateur
     * @param password mot de passe
     * @param hbm2ddl {@code none}, {@code validate}, {@code update} ou null pour la valeur de persistence.xml
     * @return la configuration
     * @throws IllegalArgumentException si une valeur est invalide
     */
    static DatabaseConfig explicite(String url, String user, String password, String hbm2ddl) {
        return new DatabaseConfig(url, user, password, hbm2ddl);
    }

    /**
     * Propriétés passées à l'unité de persistance ; elles remplacent celles de persistence.xml.
     *
     * @return les propriétés JPA
     */
    Map<String, Object> proprietesJpa() {
        Map<String, Object> proprietes = new LinkedHashMap<>();
        proprietes.put("jakarta.persistence.jdbc.url", url);
        proprietes.put("jakarta.persistence.jdbc.user", user);
        proprietes.put("jakarta.persistence.jdbc.password", password);
        if (hbm2ddl != null) {
            proprietes.put("hibernate.hbm2ddl.auto", hbm2ddl);
        }
        return proprietes;
    }

    /**
     * Description affichable dans un journal (utilisateur et hôte, jamais le mot de passe).
     *
     * @return la description
     */
    public String descriptionSecurisee() {
        return user + " via " + hoteDepuisUrl(url) + (hbm2ddl == null ? "" : " (hbm2ddl=" + hbm2ddl + ")");
    }

    private static String verifierHbm2ddl(String valeur) {
        String nettoyee = nettoyer(valeur).toLowerCase(Locale.ROOT);
        if (nettoyee.isEmpty()) {
            return null;
        }
        if (!VALEURS_HBM2DDL.contains(nettoyee)) {
            throw new IllegalArgumentException(
                    "ASSURANCE_HBM2DDL doit valoir none, validate ou update.");
        }
        return nettoyee;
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
