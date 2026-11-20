/*
 * Graphiques du tableau de bord (page /statistiques).
 * Chaque série arrive dans un bloc <script type="application/json" id="donnees-..."> écrit par la JSP,
 * au format [{"libelle":"2026-01","valeur":12.5}, ...]. Seule bibliothèque : Chart.js (fichier local assets/js/chart.umd.min.js).
 */

/**
 * Trace un graphique Chart.js dans le canvas idCanvas avec les données du bloc idDonnees.
 * Ne fait rien si l'un des deux manque (par exemple le graphique réservé à l'administrateur sur la page d'un agent).
 */
function tracer(idCanvas, idDonnees, type, libelle, options) {
    const bloc = document.getElementById(idDonnees);
    const canvas = document.getElementById(idCanvas);
    if (!bloc || !canvas) {
        return;
    }
    const serie = JSON.parse(bloc.textContent);
    new Chart(canvas, {
        type: type,
        data: {
            labels: serie.map(p => p.libelle),
            datasets: [{ label: libelle, data: serie.map(p => p.valeur) }]
        },
        options: Object.assign({ responsive: true, maintainAspectRatio: false }, options || {})
    });
}

document.addEventListener('DOMContentLoaded', function () {
    tracer('graphNouveauxClients', 'donnees-nouveaux-clients', 'bar', 'Nouveaux clients', { scales: { y: { ticks: { precision: 0 } } } });
    tracer('graphClientsType', 'donnees-clients-type', 'pie', 'Clients');
    tracer('graphContratsStatut', 'donnees-contrats-statut', 'bar', 'Contrats', { indexAxis: 'y', scales: { x: { ticks: { precision: 0 } } } });
    tracer('graphContratsMois', 'donnees-contrats-mois', 'line', 'Nouveaux contrats', { scales: { y: { ticks: { precision: 0 } } } });
    tracer('graphEncaisseMois', 'donnees-encaisse-mois', 'line', 'Encaissé (€)');
    tracer('graphPaiementsStatut', 'donnees-paiements-statut', 'bar', 'Montant (€)');
    tracer('graphPrimeType', 'donnees-prime-type', 'bar', 'Prime moyenne (€)');
});
