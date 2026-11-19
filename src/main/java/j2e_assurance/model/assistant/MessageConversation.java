package j2e_assurance.model.assistant;

import java.io.Serializable;
import java.io.Serial;
import java.time.LocalDateTime;

/**
 * Message affiché dans la conversation entre un client et l'assistant.
 * L'historique est gardé dans la session HTTP (borné), sans table en base.
 */
public class MessageConversation implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final Auteur auteur;
    private final String contenu;
    private final LocalDateTime dateCreation;

    public MessageConversation(Auteur auteur, String contenu) {
        this.auteur = auteur;
        this.contenu = contenu;
        this.dateCreation = LocalDateTime.now();
    }

    public Auteur getAuteur() {
        return auteur;
    }

    public String getContenu() {
        return contenu;
    }

    public LocalDateTime getDateCreation() {
        return dateCreation;
    }

    public boolean isClient() {
        return auteur == Auteur.CLIENT;
    }

    public enum Auteur {
        CLIENT,
        ASSISTANT
    }
}
