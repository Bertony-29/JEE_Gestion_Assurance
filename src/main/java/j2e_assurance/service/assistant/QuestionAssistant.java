package j2e_assurance.service.assistant;

/**
 * Règles de validation d'une question posée à l'assistant (contrôle côté serveur).
 */
public final class QuestionAssistant {

    /** Longueur maximale d'une question, en caractères. */
    public static final int LONGUEUR_MAX = 500;

    private QuestionAssistant() {
    }

    /**
     * Nettoie une saisie : espaces de début et de fin retirés, null devient vide.
     *
     * @param brute saisie brute
     * @return la question nettoyée
     */
    public static String nettoyer(String brute) {
        return brute == null ? "" : brute.trim();
    }

    /**
     * Vérifie une question nettoyée.
     *
     * @param question question nettoyée
     * @return le message d'erreur, ou null si la question est acceptée
     */
    public static String erreur(String question) {
        if (question == null || question.isEmpty()) {
            return "Veuillez saisir une question.";
        }
        if (question.length() > LONGUEUR_MAX) {
            return "La question ne doit pas dépasser " + LONGUEUR_MAX + " caractères.";
        }
        return null;
    }
}
