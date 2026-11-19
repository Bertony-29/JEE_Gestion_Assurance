package j2e_assurance.service.assistant;

import j2e_assurance.model.assistant.ContexteClient;
import j2e_assurance.model.assistant.ContexteClient.ContratInfo;
import j2e_assurance.model.assistant.ContexteClient.EcheanceInfo;
import j2e_assurance.model.assistant.ContexteClient.GarantieInfo;
import j2e_assurance.model.assistant.ContexteClient.SinistreInfo;
import j2e_assurance.service.sinistre.ControlePieces;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Assistant local, sans appel réseau : utilisé sans clé d'API et en repli quand l'API ne répond pas.
 * Il reconnaît les questions d'exemple du sujet par mots-clés et répond avec les données réelles du
 * client : contrats actifs, garanties de l'assurance automobile, déclaration d'un sinistre, documents
 * à fournir, différence entre deux garanties, état du dernier sinistre ; ainsi que ses échéances.
 */
public class AssistantServiceSimule implements AssistantService {

    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Override
    public String repondre(String question, ContexteClient contexte) {
        String q = normaliser(question);

        if (q.contains("difference") || q.contains("comparer") || q.contains("compar")) {
            return differenceGaranties(q, contexte);
        }
        if (q.contains("document") || q.contains("piece") || q.contains("fournir") || q.contains("justificati")) {
            return documents(contexte);
        }
        if (q.contains("sinistre") && (q.contains("declarer") || q.contains("declaration"))) {
            return declarerSinistre(contexte);
        }
        if (q.contains("sinistre")) {
            return dernierSinistre(contexte);
        }
        if (q.contains("garantie") || q.contains("couvert") || q.contains("couvre")) {
            return garanties(q, contexte);
        }
        if (q.contains("paiement") || q.contains("echeance") || q.contains("payer") || q.contains("retard")) {
            return echeances(contexte);
        }
        if (q.contains("contrat")) {
            return contratsActifs(contexte);
        }
        return "Je peux répondre sur vos contrats actifs, les garanties de vos assurances, la déclaration "
                + "d'un sinistre, les documents à fournir, la différence entre deux garanties, l'état de votre "
                + "dernier sinistre et vos prochaines échéances.";
    }

    private static String contratsActifs(ContexteClient contexte) {
        List<ContratInfo> actifs = contexte.getContratsActifs();
        if (actifs.isEmpty()) {
            return "Vous n'avez aucun contrat actif pour le moment (" + contexte.getNombreContrats()
                    + " contrat(s) au total). Le détail est dans « Mes contrats ».";
        }
        String liste = actifs.stream()
                .map(c -> c.getNumero() + " (" + c.getTypeAssurance() + ", du " + date(c.getDateDebut())
                        + " au " + date(c.getDateFin()) + ", prime de " + montant(c.getPrime()) + ")")
                .collect(Collectors.joining(" ; "));
        return "Vous avez " + actifs.size() + " contrat(s) actif(s) : " + liste + ".";
    }

    private static String garanties(String q, ContexteClient contexte) {
        boolean auto = q.contains("auto") || q.contains("voiture") || q.contains("vehicule");
        List<ContratInfo> cibles = new ArrayList<>();
        for (ContratInfo c : contexte.getContrats()) {
            boolean typeAuto = normaliser(c.getTypeAssurance()).contains("auto");
            if ((!auto || typeAuto) && (c.isActif() || auto)) {
                cibles.add(c);
            }
        }
        if (auto) {
            List<ContratInfo> actifs = cibles.stream().filter(ContratInfo::isActif).toList();
            if (!actifs.isEmpty()) {
                cibles = actifs;
            }
        }
        if (cibles.isEmpty()) {
            return auto ? "Vous n'avez pas de contrat d'assurance automobile."
                    : "Vous n'avez aucun contrat actif, donc aucune garantie en cours.";
        }
        StringBuilder reponse = new StringBuilder();
        for (ContratInfo c : cibles) {
            if (reponse.length() > 0) {
                reponse.append(' ');
            }
            reponse.append("Votre contrat ").append(c.getNumero()).append(" (").append(c.getTypeAssurance())
                    .append(", ").append(c.getStatutLibelle().toLowerCase(Locale.FRENCH)).append(") ");
            if (c.getGaranties().isEmpty()) {
                reponse.append("ne comporte aucune garantie enregistrée.");
            } else {
                reponse.append("comprend : ").append(c.getGaranties().stream()
                        .map(AssistantServiceSimule::garantieDecrite)
                        .collect(Collectors.joining(" ; "))).append('.');
            }
        }
        return reponse.toString();
    }

    private static String declarerSinistre(ContexteClient contexte) {
        List<ContratInfo> actifs = contexte.getContratsActifs();
        String contrats = actifs.isEmpty()
                ? "Vous n'avez actuellement aucun contrat actif : une déclaration n'est possible que sur un contrat actif."
                : "Contrat(s) sur lesquels déclarer : "
                + actifs.stream().map(ContratInfo::getNumero).collect(Collectors.joining(", ")) + ".";
        return "Pour déclarer un sinistre : ouvrez « Mes sinistres » puis « Déclarer un sinistre », choisissez "
                + "le contrat actif concerné, indiquez la date (ni future, ni hors de la période du contrat), le "
                + "type, une description et le montant estimé, puis joignez vos pièces justificatives. "
                + contrats + " Vous suivez ensuite son état depuis « Mes sinistres ».";
    }

    private static String documents(ContexteClient contexte) {
        SinistreInfo dernier = contexte.getDernierSinistre();
        String suite = dernier == null ? ""
                : " Pour votre sinistre " + dernier.getNumero() + " (" + dernier.getStatutLibelle()
                + "), vous pouvez ajouter des pièces tant qu'il est déclaré ou en analyse.";
        return "Joignez les pièces qui prouvent le sinistre : constat amiable, dépôt de plainte en cas de vol, "
                + "photos des dégâts, factures ou devis de réparation. L'application accepte jusqu'à "
                + ControlePieces.MAX_PIECES + " pièces par sinistre, au format PDF, JPEG ou PNG, de "
                + (ControlePieces.TAILLE_MAX / (1024 * 1024)) + " Mo au plus chacune." + suite;
    }

    private static String differenceGaranties(String q, ContexteClient contexte) {
        List<GarantieInfo> citees = new ArrayList<>();
        for (GarantieInfo g : contexte.getCatalogue()) {
            if (q.contains(normaliser(g.getNom()))) {
                citees.add(g);
            }
        }
        if (citees.size() < 2) {
            for (ContratInfo c : contexte.getContratsActifs()) {
                for (GarantieInfo g : c.getGaranties()) {
                    if (citees.size() < 2 && citees.stream().noneMatch(x -> x.getNom().equals(g.getNom()))) {
                        citees.add(g);
                    }
                }
            }
        }
        if (citees.size() < 2) {
            return "Citez deux garanties parmi : " + contexte.getCatalogue().stream()
                    .map(GarantieInfo::getNom).collect(Collectors.joining(", ")) + ".";
        }
        GarantieInfo a = citees.get(0);
        GarantieInfo b = citees.get(1);
        return "Différence entre « " + a.getNom() + " » et « " + b.getNom() + " » : " + garantieDecrite(a)
                + " ; alors que " + garantieDecrite(b) + ". Pour en comparer d'autres, citez leur nom parmi : "
                + contexte.getCatalogue().stream().map(GarantieInfo::getNom).collect(Collectors.joining(", "))
                + ".";
    }

    private static String dernierSinistre(ContexteClient contexte) {
        SinistreInfo s = contexte.getDernierSinistre();
        if (s == null) {
            return "Vous n'avez déclaré aucun sinistre.";
        }
        String reponse = "Votre dernier sinistre, " + s.getNumero() + " (" + s.getTypeSinistre()
                + ", survenu le " + date(s.getDateSinistre()) + ", contrat " + s.getNumeroContrat()
                + "), est au statut « " + s.getStatutLibelle() + " ». Montant estimé : "
                + montant(s.getMontantEstime()) + ".";
        if (s.getMontantIndemnisation() != null) {
            reponse += " Montant indemnisé : " + montant(s.getMontantIndemnisation()) + ".";
        }
        return reponse;
    }

    private static String echeances(ContexteClient contexte) {
        StringBuilder reponse = new StringBuilder();
        List<EcheanceInfo> prochaines = contexte.getProchainesEcheances();
        if (prochaines.isEmpty()) {
            reponse.append("Vous n'avez aucune échéance à venir.");
        } else {
            EcheanceInfo e = prochaines.get(0);
            reponse.append("Votre prochaine échéance : ").append(montant(e.getMontant())).append(" le ")
                    .append(date(e.getDateEcheance())).append(" (contrat ").append(e.getNumeroContrat()).append(").");
        }
        List<EcheanceInfo> retards = contexte.getRetards();
        if (!retards.isEmpty()) {
            BigDecimal total = retards.stream().map(EcheanceInfo::getMontant).reduce(BigDecimal.ZERO, BigDecimal::add);
            reponse.append(" Attention : ").append(retards.size()).append(" paiement(s) en retard pour un total de ")
                    .append(montant(total)).append('.');
        }
        return reponse.toString();
    }

    private static String garantieDecrite(GarantieInfo g) {
        return g.getDescription().isBlank() ? g.getNom() : g.getNom() + " (" + g.getDescription() + ")";
    }

    private static String date(LocalDate date) {
        return date == null ? "date inconnue" : FORMAT_DATE.format(date);
    }

    private static String montant(BigDecimal montant) {
        return montant == null ? "inconnu" : String.format(Locale.FRANCE, "%.2f €", montant);
    }

    private static String normaliser(String valeur) {
        String sansAccents = Normalizer.normalize(valeur == null ? "" : valeur, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sansAccents.toLowerCase(Locale.FRENCH);
    }
}
