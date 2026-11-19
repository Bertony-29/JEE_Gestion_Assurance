package j2e_assurance.service.contrat.demo;

import j2e_assurance.dto.contrat.ContratForm;
import j2e_assurance.dto.contrat.ContratVue;
import j2e_assurance.model.contrat.StatutContrat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Adaptateur mémoire temporaire de la P3. Son API correspond aux futurs cas
 * d'utilisation JPA afin que les servlets et JSP n'aient pas à être réécrites.
 */
public class ContratDemoService {
    private static final ContratDemoService INSTANCE = new ContratDemoService(true);

    private final AtomicLong sequence = new AtomicLong();
    private final Map<Long, ContratVue> contrats = new LinkedHashMap<>();

    public ContratDemoService() {
        this(true);
    }

    ContratDemoService(boolean avecDonneesInitiales) {
        if (avecDonneesInitiales) initialiserDonnees();
    }

    public static ContratDemoService getInstance() { return INSTANCE; }

    public synchronized List<ContratVue> rechercher(String terme, StatutContrat statut) {
        String recherche = terme == null ? "" : terme.trim().toLowerCase(Locale.ROOT);
        return contrats.values().stream()
                .filter(c -> statut == null || c.getStatut() == statut)
                .filter(c -> recherche.isBlank()
                        || c.getNumero().toLowerCase(Locale.ROOT).contains(recherche)
                        || c.getClientNom().toLowerCase(Locale.ROOT).contains(recherche)
                        || c.getTypeAssurance().toLowerCase(Locale.ROOT).contains(recherche))
                .sorted(Comparator.comparing(ContratVue::getDateDebut).reversed())
                .toList();
    }

    public synchronized Optional<ContratVue> trouver(Long id) {
        return Optional.ofNullable(contrats.get(id));
    }

    public synchronized ContratVue creer(ContratForm form) {
        exigerFormulaireValide(form);
        exigerNumeroDisponible(form.getNumero(), null);
        long id = sequence.incrementAndGet();
        ContratVue contrat = depuisForm(id, form, StatutContrat.EN_ATTENTE, null);
        contrats.put(id, contrat);
        return contrat;
    }

    public synchronized ContratVue modifier(Long id, ContratForm form) {
        exigerFormulaireValide(form);
        ContratVue actuel = exigerContrat(id);
        if (!actuel.isModifiable()) {
            throw new IllegalStateException("Seul un contrat en attente peut être modifié.");
        }
        exigerNumeroDisponible(form.getNumero(), id);
        ContratVue modifie = depuisForm(id, form, actuel.getStatut(),
                actuel.getNumeroContratPrecedent());
        contrats.put(id, modifie);
        return modifie;
    }

    public synchronized ContratVue changerStatut(Long id, StatutContrat nouveauStatut) {
        ContratVue actuel = exigerContrat(id);
        if (!actuel.getStatut().peutPasserA(nouveauStatut)) {
            throw new IllegalStateException("Transition interdite : " + actuel.getStatut()
                    + " -> " + nouveauStatut);
        }
        ContratVue modifie = copierAvecStatut(actuel, nouveauStatut);
        contrats.put(id, modifie);
        return modifie;
    }

    public synchronized ContratVue renouveler(Long id, ContratForm form) {
        exigerFormulaireValide(form);
        ContratVue precedent = exigerContrat(id);
        if (!precedent.isRenouvelable()) {
            throw new IllegalStateException("Seul un contrat actif ou expiré peut être renouvelé.");
        }
        if (!form.getDateDebutValeur().isAfter(precedent.getDateFin())) {
            throw new IllegalArgumentException(
                    "Le renouvellement doit commencer après la fin du contrat précédent.");
        }
        boolean dejaRenouvele = contrats.values().stream()
                .anyMatch(c -> precedent.getNumero().equals(c.getNumeroContratPrecedent()));
        if (dejaRenouvele) {
            throw new IllegalStateException("Ce contrat possède déjà un renouvellement.");
        }
        exigerNumeroDisponible(form.getNumero(), null);
        long nouveauId = sequence.incrementAndGet();
        ContratVue renouvellement = depuisForm(nouveauId, form, StatutContrat.EN_ATTENTE,
                precedent.getNumero());
        contrats.put(nouveauId, renouvellement);
        return renouvellement;
    }

    private ContratVue exigerContrat(Long id) {
        ContratVue contrat = contrats.get(id);
        if (contrat == null) throw new IllegalArgumentException("Contrat introuvable : " + id);
        return contrat;
    }

    private void exigerNumeroDisponible(String numero, Long idIgnore) {
        boolean existe = contrats.values().stream().anyMatch(c ->
                (idIgnore == null || !c.getId().equals(idIgnore))
                        && c.getNumero().equalsIgnoreCase(numero));
        if (existe) throw new IllegalArgumentException("Ce numéro de contrat existe déjà.");
    }

    private static void exigerFormulaireValide(ContratForm form) {
        if (!form.valider().isEmpty()) {
            throw new IllegalArgumentException("Le formulaire contient des données invalides.");
        }
    }

    private static ContratVue depuisForm(long id, ContratForm form, StatutContrat statut,
                                         String numeroPrecedent) {
        return new ContratVue(id, form.getNumero().toUpperCase(Locale.ROOT),
                form.getClientNom(), form.getTypeAssurance(), form.getDateDebutValeur(),
                form.getDateFinValeur(), form.getPrimeValeur(), statut,
                form.getGarantiesValeurs(), numeroPrecedent);
    }

    private static ContratVue copierAvecStatut(ContratVue c, StatutContrat statut) {
        return new ContratVue(c.getId(), c.getNumero(), c.getClientNom(),
                c.getTypeAssurance(), c.getDateDebut(), c.getDateFin(), c.getPrime(),
                statut, c.getGaranties(), c.getNumeroContratPrecedent());
    }

    private void initialiserDonnees() {
        ajouterExemple("AUTO-2026-1042", "Ryan Martin", "Automobile",
                LocalDate.of(2026, 1, 15), LocalDate.of(2027, 1, 14),
                new BigDecimal("684.90"), StatutContrat.ACTIF,
                List.of("Responsabilité civile", "Vol", "Assistance"));
        ajouterExemple("HAB-2026-0318", "Ryan Martin", "Habitation",
                LocalDate.of(2026, 3, 1), LocalDate.of(2027, 2, 28),
                new BigDecimal("289.00"), StatutContrat.ACTIF,
                List.of("Incendie", "Dégâts des eaux", "Assistance"));
        ajouterExemple("VOY-2027-0007", "Camille Durand", "Voyage",
                LocalDate.of(2027, 4, 10), LocalDate.of(2027, 5, 2),
                new BigDecimal("79.90"), StatutContrat.EN_ATTENTE,
                List.of("Accident", "Assistance"));
    }

    private void ajouterExemple(String numero, String client, String type, LocalDate debut,
                                LocalDate fin, BigDecimal prime, StatutContrat statut,
                                List<String> garanties) {
        long id = sequence.incrementAndGet();
        contrats.put(id, new ContratVue(id, numero, client, type, debut, fin, prime,
                statut, new ArrayList<>(garanties), null));
    }
}
