package j2e_assurance.service.assistant;

import j2e_assurance.model.assistant.ContexteClient;
import j2e_assurance.model.assistant.ContexteClient.ContratInfo;
import j2e_assurance.model.assistant.ContexteClient.EcheanceInfo;
import j2e_assurance.model.assistant.ContexteClient.GarantieInfo;
import j2e_assurance.model.assistant.ContexteClient.SinistreInfo;
import j2e_assurance.service.sinistre.ControlePieces;

/**
 * Met le contexte d'un client en texte simple, une donnée par ligne, pour l'appel à l'API.
 * Ni identifiant technique, ni adresse, ni courriel : seulement ce qui sert à répondre.
 */
public final class ContexteTexte {

    private ContexteTexte() {
    }

    /**
     * Décrit le contexte du client.
     *
     * @param contexte contexte du client (null : aucune donnée)
     * @return texte multiligne
     */
    public static String decrire(ContexteClient contexte) {
        if (contexte == null) {
            return "Aucune donnée disponible.\n";
        }
        StringBuilder t = new StringBuilder();
        t.append("Client : ").append(contexte.getPrenom()).append('\n');
        t.append("Contrats (").append(contexte.getNombreContrats()).append(") :\n");
        for (ContratInfo c : contexte.getContrats()) {
            t.append("- ").append(c.getNumero()).append(", ").append(c.getTypeAssurance())
                    .append(", statut ").append(c.getStatutLibelle())
                    .append(", du ").append(c.getDateDebut()).append(" au ").append(c.getDateFin())
                    .append(", prime ").append(c.getPrime()).append(" EUR, garanties : ");
            if (c.getGaranties().isEmpty()) {
                t.append("aucune");
            }
            for (int i = 0; i < c.getGaranties().size(); i++) {
                GarantieInfo g = c.getGaranties().get(i);
                t.append(i == 0 ? "" : " ; ").append(g.getNom());
                if (!g.getDescription().isBlank()) {
                    t.append(" (").append(g.getDescription()).append(')');
                }
            }
            t.append('\n');
        }
        t.append("Sinistres, du plus récent au plus ancien :\n");
        for (SinistreInfo s : contexte.getSinistres()) {
            t.append("- ").append(s.getNumero()).append(", contrat ").append(s.getNumeroContrat())
                    .append(", ").append(s.getTypeSinistre()).append(", survenu le ").append(s.getDateSinistre())
                    .append(", statut ").append(s.getStatutLibelle())
                    .append(", montant estimé ").append(s.getMontantEstime()).append(" EUR");
            if (s.getMontantIndemnisation() != null) {
                t.append(", indemnisé ").append(s.getMontantIndemnisation()).append(" EUR");
            }
            t.append('\n');
        }
        t.append("Prochaines échéances :\n");
        for (EcheanceInfo e : contexte.getProchainesEcheances()) {
            t.append("- ").append(e.getDateEcheance()).append(", ").append(e.getMontant())
                    .append(" EUR, contrat ").append(e.getNumeroContrat()).append('\n');
        }
        t.append("Paiements en retard :\n");
        for (EcheanceInfo e : contexte.getRetards()) {
            t.append("- ").append(e.getDateEcheance()).append(", ").append(e.getMontant())
                    .append(" EUR, contrat ").append(e.getNumeroContrat()).append('\n');
        }
        t.append("Catalogue des garanties :\n");
        for (GarantieInfo g : contexte.getCatalogue()) {
            t.append("- ").append(g.getNom()).append(" : ").append(g.getDescription()).append('\n');
        }
        t.append("Pièces justificatives acceptées : PDF, JPEG ou PNG, ").append(ControlePieces.MAX_PIECES)
                .append(" pièces au plus par sinistre, ").append(ControlePieces.TAILLE_MAX / (1024 * 1024))
                .append(" Mo au plus chacune.\n");
        return t.toString();
    }
}
