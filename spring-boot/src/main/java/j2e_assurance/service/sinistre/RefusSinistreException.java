package j2e_assurance.service.sinistre;

import j2e_assurance.exceptions.RegleMetierException;

/**
 * Refus d'une opération sur un sinistre : règle métier non respectée,
 * ou donnée introuvable (ou appartenant à un autre client, traitée comme introuvable).
 */
public class RefusSinistreException extends RegleMetierException {

    private final String champ;
    private final boolean introuvable;

    private RefusSinistreException(String champ, String message, boolean introuvable) {
        super(message);
        this.champ = champ;
        this.introuvable = introuvable;
    }

    /**
     * Refus lié à une règle métier.
     *
     * @param champ champ du formulaire concerné (clé du message d'erreur)
     * @param message message affiché à l'utilisateur
     * @return l'exception
     */
    public static RefusSinistreException regle(String champ, String message) {
        return new RefusSinistreException(champ, message, false);
    }

    /**
     * Donnée introuvable ou hors de portée de l'utilisateur (réponse 404).
     *
     * @return l'exception
     */
    public static RefusSinistreException introuvable() {
        return new RefusSinistreException("introuvable", "Sinistre ou pièce introuvable.", true);
    }

    /**
     * @return le champ du formulaire concerné
     */
    public String getChamp() {
        return champ;
    }

    /**
     * @return true si la donnée est introuvable (réponse 404)
     */
    public boolean estIntrouvable() {
        return introuvable;
    }
}
