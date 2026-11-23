package j2e_assurance.service.sinistre;

/**
 * Fichier envoyé par le client, lu en mémoire avant contrôle et enregistrement.
 */
public class PieceRecue {

    private final String nomOrigine;
    private final byte[] contenu;

    /**
     * @param nomOrigine nom du fichier tel qu'envoyé par le navigateur
     * @param contenu octets du fichier
     */
    public PieceRecue(String nomOrigine, byte[] contenu) {
        this.nomOrigine = nomOrigine == null ? "" : nomOrigine;
        this.contenu = contenu == null ? new byte[0] : contenu;
    }

    /**
     * @return le nom d'origine, non nettoyé
     */
    public String getNomOrigine() {
        return nomOrigine;
    }

    /**
     * @return les octets du fichier
     */
    public byte[] getContenu() {
        return contenu;
    }
}
