package j2e_assurance.model.assistant;

import java.io.Serializable;
import java.io.Serial;
import java.time.LocalDateTime;

/**
 * Message affiché dans la conversation entre un client et l'assistant.
 * Cette première version est stockée dans la session HTTP. L'entité JPA
 * MessageIA sera ajoutée lorsque le schéma de base de données sera figé.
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
