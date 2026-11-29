/*
 * Graphiques du tableau de bord (page /statistiques).
 * Chaque série arrive dans un bloc <script type="application/json" id="donnees-..."> écrit par la JSP,
 * au format [{"libelle":"2026-01","valeur":12.5}, ...]. Seule bibliothèque : Chart.js (fichier local assets/js/chart.umd.min.js).
 *
 * Couleurs : elles viennent des jetons de la feuille (app.css, partie « Statistiques »). Une sonde cachée prend
 * le jeton pour couleur, le navigateur le résout (oklch, light-dark), puis un canevas d'un pixel le convertit en
 * rgba, seul format que Chart.js sait éclaircir ou rendre transparent.
 * Les graphiques sont redessinés quand le thème change (interrupteur de l'en-tête ou réglage du système).
 * Sans JavaScript, la page garde ses chiffres clés et son tableau : seuls les dessins manquent.
 */
(function () {
    'use strict';

    if (typeof Chart === 'undefined') {
        return;
    }

    /* Ce que trace la page : un graphique par canvas, dans l'ordre de la vue. */
    var DEFINITIONS = [
        { canvas: 'graphNouveauxClients', donnees: 'donnees-nouveaux-clients', type: 'bar', libelle: 'Nouveaux clients', unite: 'nombre', couleur: 'accent' },
        { canvas: 'graphClientsType', donnees: 'donnees-clients-type', type: 'doughnut', libelle: 'Clients', unite: 'nombre', couleur: 'categories' },
        { canvas: 'graphContratsStatut', donnees: 'donnees-contrats-statut', type: 'bar', horizontal: true, libelle: 'Contrats', unite: 'nombre', couleur: 'statuts' },
        { canvas: 'graphContratsType', donnees: 'donnees-contrats-type', type: 'bar', horizontal: true, libelle: 'Contrats', unite: 'nombre', couleur: 'categories' },
        { canvas: 'graphContratsMois', donnees: 'donnees-contrats-mois', type: 'line', libelle: 'Nouveaux contrats', unite: 'nombre', couleur: 'accent' },
        { canvas: 'graphEncaisseMois', donnees: 'donnees-encaisse-mois', type: 'line', libelle: 'Encaissé (€)', unite: 'euros', couleur: 'succes' },
        { canvas: 'graphIndemnisationsMois', donnees: 'donnees-indemnisations-mois', type: 'line', libelle: 'Indemnisé (€)', unite: 'euros', couleur: 'violet' },
        { canvas: 'graphPaiementsStatut', donnees: 'donnees-paiements-statut', type: 'bar', libelle: 'Montant (€)', unite: 'euros', couleur: 'statuts' },
        { canvas: 'graphPrimeType', donnees: 'donnees-prime-type', type: 'bar', horizontal: true, libelle: 'Prime moyenne (€)', unite: 'euros', couleur: 'categories' }
    ];

    /* Un statut garde la couleur de sa pastille d'un bout à l'autre de l'application. */
    var TEINTE_STATUT = {
        ACTIF: 'succes', PAYE: 'succes', ACCEPTE: 'succes',
        EN_ATTENTE: 'attente', EN_ANALYSE: 'attente',
        SUSPENDU: 'alerte',
        EN_RETARD: 'danger', RESILIE: 'danger', REFUSE: 'danger',
        DECLARE: 'accent', INDEMNISE: 'violet',
        EXPIRE: 'neutre', ANNULE: 'neutre'
    };
    /* Les statuts arrivent en code (EN_RETARD) : on affiche leur nom. Un code inconnu reste tel quel. */
    var NOM_STATUT = {
        ACTIF: 'Actif', SUSPENDU: 'Suspendu', EXPIRE: 'Expiré', RESILIE: 'Résilié', EN_ATTENTE: 'En attente',
        PAYE: 'Payé', EN_RETARD: 'En retard', ANNULE: 'Annulé', DECLARE: 'Déclaré', EN_ANALYSE: 'En analyse',
        ACCEPTE: 'Accepté', REFUSE: 'Refusé', INDEMNISE: 'Indemnisé'
    };
    /* Types d'assurance : couleurs prises dans cet ordre ; un type garde la sienne d'un graphique à l'autre. */
    var CATEGORIES = ['accent', 'violet', 'succes', 'attente', 'alerte', 'danger'];
    var categorieDe = {};

    var nombre = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 0 });
    var euros = new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR', minimumFractionDigits: 2, maximumFractionDigits: 2 });
    var eurosCourts = new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR', notation: 'compact', maximumFractionDigits: 1 });
    var moisCourt = new Intl.DateTimeFormat('fr-FR', { month: 'short' });
    var moisLong = new Intl.DateTimeFormat('fr-FR', { month: 'long', year: 'numeric' });

    var racine = document.documentElement;
    var mouvementReduit = window.matchMedia('(prefers-reduced-motion: reduce)');
    var systemeSombre = window.matchMedia('(prefers-color-scheme: dark)');
    var graphiques = [];
    var conteneur;
    var pixel;

    /**
     * Résout une couleur CSS (un jeton) en rgba(...) ; opacite (0 à 1) multiplie sa transparence.
     * Une sonde neuve à chaque lecture : une sonde réutilisée déclencherait une transition de couleur
     * (la feuille en pose une très courte sur tout élément quand le mouvement est réduit) et rendrait l'ancienne.
     */
    function couleur(expression, opacite) {
        var sonde = document.createElement('span');
        sonde.className = 'stats-sonde';
        sonde.setAttribute('aria-hidden', 'true');
        sonde.style.color = expression;
        conteneur.appendChild(sonde);
        var calculee = getComputedStyle(sonde).color;
        sonde.remove();
        pixel.clearRect(0, 0, 1, 1);
        pixel.fillStyle = calculee;
        pixel.fillRect(0, 0, 1, 1);
        var d = pixel.getImageData(0, 0, 1, 1).data;
        var alpha = (d[3] / 255) * (opacite === undefined ? 1 : opacite);
        return 'rgba(' + d[0] + ', ' + d[1] + ', ' + d[2] + ', ' + alpha.toFixed(3) + ')';
    }

    /** Toutes les couleurs d'un dessin, lues dans le thème courant. */
    function palette() {
        var p = {};
        ['accent', 'succes', 'violet', 'attente', 'alerte', 'danger', 'neutre'].forEach(function (nom) {
            p[nom] = couleur('var(--serie-' + nom + ')');
        });
        p.texte = couleur('var(--texte)');
        p.texteDoux = couleur('var(--texte-doux)');
        p.trait = couleur('var(--trait)');
        p.traitFort = couleur('var(--trait-fort)');
        p.surface = couleur('var(--sureleve)');
        p.bulle = couleur('var(--inverse-fond)');
        p.surBulle = couleur('var(--sur-accent)');
        return p;
    }

    /** Nom de la teinte d'un point : celle du graphique, de son statut ou de son type d'assurance. */
    function teinte(def, code) {
        if (def.couleur === 'statuts') {
            return TEINTE_STATUT[code] || 'neutre';
        }
        if (def.couleur === 'categories') {
            if (!categorieDe[code]) {
                categorieDe[code] = CATEGORIES[Object.keys(categorieDe).length % CATEGORIES.length];
            }
            return categorieDe[code];
        }
        return def.couleur;
    }

    /** Libellé lisible : « 2026-01 » devient « janv. », « EN_RETARD » devient « En retard ». */
    function lisible(code, long) {
        var m = /^(\d{4})-(\d{2})$/.exec(code);
        if (m) {
            var date = new Date(Number(m[1]), Number(m[2]) - 1, 1);
            return long ? moisLong.format(date) : moisCourt.format(date);
        }
        return NOM_STATUT[code] || code;
    }

    /** Légende de l'anneau : à droite quand la carte est large, dessous sur téléphone. */
    function positionLegende(largeur) {
        return largeur < 420 ? 'bottom' : 'right';
    }

    /** Trace un graphique ; ne fait rien si le canvas ou ses données manquent (graphique réservé à l'administrateur). */
    function construire(def, p, anime) {
        var bloc = document.getElementById(def.donnees);
        var canvas = document.getElementById(def.canvas);
        if (!bloc || !canvas) {
            return null;
        }
        var serie = JSON.parse(bloc.textContent);
        var codes = serie.map(function (point) { return point.libelle; });
        var valeurs = serie.map(function (point) { return point.valeur; });
        var teintes = codes.map(function (code) { return teinte(def, code); });
        var format = def.unite === 'euros' ? euros : nombre;
        var nomSerie = def.libelle.replace(' (€)', '');

        var jeu = { label: def.libelle, data: valeurs };
        if (def.type === 'bar') {
            jeu.backgroundColor = teintes.map(function (t) { return p[t]; });
            jeu.hoverBackgroundColor = teintes.map(function (t) { return couleur('var(--serie-' + t + ')', 0.82); });
            jeu.borderRadius = 7;
            jeu.borderSkipped = 'start';
            jeu.maxBarThickness = def.horizontal ? 22 : 34;
            jeu.categoryPercentage = 0.72;
            jeu.barPercentage = 0.88;
        } else if (def.type === 'line') {
            var trait = p[def.couleur];
            var haut = couleur('var(--serie-' + def.couleur + ')', 0.26);
            var bas = couleur('var(--serie-' + def.couleur + ')', 0);
            jeu.borderColor = trait;
            jeu.borderWidth = 2.5;
            jeu.cubicInterpolationMode = 'monotone';
            jeu.fill = 'origin';
            /* Fond dégradé léger, du trait vers le transparent, recalculé à chaque taille de zone. */
            jeu.backgroundColor = function (contexte) {
                var zone = contexte.chart.chartArea;
                if (!zone) {
                    return null;
                }
                var degrade = contexte.chart.ctx.createLinearGradient(0, zone.top, 0, zone.bottom);
                degrade.addColorStop(0, haut);
                degrade.addColorStop(1, bas);
                return degrade;
            };
            /* Seul le dernier mois porte un point, comme une valeur « à ce jour ». */
            jeu.pointRadius = valeurs.map(function (v, i) { return i === valeurs.length - 1 ? 3.5 : 0; });
            jeu.pointBackgroundColor = trait;
            jeu.pointBorderColor = p.surface;
            jeu.pointBorderWidth = 2;
            jeu.pointHoverRadius = 5;
            jeu.pointHoverBackgroundColor = trait;
            jeu.pointHoverBorderColor = p.surface;
            jeu.pointHoverBorderWidth = 2;
        } else {
            jeu.backgroundColor = teintes.map(function (t) { return p[t]; });
            jeu.borderColor = p.surface;
            jeu.borderWidth = 3;
            jeu.hoverOffset = 6;
            jeu.borderRadius = 4;
        }

        var options = {
            responsive: true,
            maintainAspectRatio: false,
            animation: anime ? { duration: 700, easing: 'easeOutQuart' } : false,
            layout: { padding: { top: 6, right: 4 } },
            plugins: {
                legend: { display: false },
                tooltip: {
                    backgroundColor: p.bulle,
                    titleColor: p.surBulle,
                    bodyColor: p.surBulle,
                    borderColor: p.traitFort,
                    borderWidth: 1,
                    cornerRadius: 12,
                    padding: { x: 12, y: 10 },
                    caretSize: 0,
                    caretPadding: 10,
                    titleFont: { weight: '600' },
                    titleMarginBottom: 4,
                    usePointStyle: true,
                    boxWidth: 8,
                    boxHeight: 8,
                    boxPadding: 6,
                    callbacks: {
                        title: function (elements) {
                            return elements.length ? lisible(codes[elements[0].dataIndex], true) : '';
                        },
                        label: function (element) {
                            var texte = nomSerie + ' : ' + format.format(element.parsed[def.horizontal ? 'x' : 'y']);
                            if (def.type === 'doughnut') {
                                var total = valeurs.reduce(function (a, b) { return a + b; }, 0);
                                texte = format.format(element.parsed) + (total ? ' (' + Math.round(element.parsed * 100 / total) + ' %)' : '');
                            }
                            return texte;
                        }
                    }
                }
            }
        };

        if (def.type === 'doughnut') {
            options.cutout = '66%';
            options.plugins.legend = {
                display: true,
                position: positionLegende(canvas.parentNode.clientWidth),
                labels: { color: p.texte, usePointStyle: true, pointStyle: 'circle', boxWidth: 8, boxHeight: 8, padding: 14 }
            };
            options.onResize = function (graphique, taille) {
                var position = positionLegende(taille.width);
                if (graphique.options.plugins.legend.position !== position) {
                    graphique.options.plugins.legend.position = position;
                    graphique.update('none');
                }
            };
        } else {
            /* Graduations entières pour les comptes, montants abrégés (« 12 k€ ») pour les euros. */
            var axeValeurs = {
                beginAtZero: true,
                border: { display: false },
                grid: { color: p.trait, drawTicks: false },
                ticks: {
                    padding: 8,
                    maxTicksLimit: 5,
                    callback: function (valeur) {
                        return def.unite === 'euros' ? eurosCourts.format(valeur) : nombre.format(valeur);
                    }
                }
            };
            if (def.unite === 'nombre') {
                Object.assign(axeValeurs.ticks, { precision: 0 });
            }
            var axeLibelles = {
                border: { display: false },
                grid: { display: false },
                ticks: {
                    padding: 6,
                    maxRotation: 0,
                    autoSkipPadding: 10
                }
            };
            options.indexAxis = def.horizontal ? 'y' : 'x';
            options.interaction = { mode: 'index', intersect: false, axis: def.horizontal ? 'y' : 'x' };
            options.scales = def.horizontal ? { x: axeValeurs, y: axeLibelles } : { x: axeLibelles, y: axeValeurs };
        }

        return new Chart(canvas, {
            type: def.type,
            data: { labels: codes.map(function (code) { return lisible(code, false); }), datasets: [jeu] },
            options: options
        });
    }

    /** (Re)dessine tous les graphiques avec les couleurs du thème courant. */
    function dessiner(anime) {
        graphiques.forEach(function (graphique) { graphique.destroy(); });
        graphiques = [];
        var p = palette();
        Chart.defaults.color = p.texteDoux;
        Chart.defaults.font.family = getComputedStyle(document.body).fontFamily;
        Chart.defaults.font.size = 12;
        DEFINITIONS.forEach(function (def) {
            var graphique = construire(def, p, anime);
            if (graphique) {
                graphiques.push(graphique);
            }
        });
    }

    /* Changement de thème : on attend une image (styles recalculés) puis on redessine, sans animation. */
    var demande = null;
    function redessiner() {
        if (demande) {
            cancelAnimationFrame(demande);
        }
        demande = requestAnimationFrame(function () {
            demande = null;
            dessiner(false);
        });
    }

    document.addEventListener('DOMContentLoaded', function () {
        conteneur = document.querySelector('.statistiques') || document.body;
        pixel = document.createElement('canvas').getContext('2d', { willReadFrequently: true });
        pixel.canvas.width = 1;
        pixel.canvas.height = 1;

        dessiner(!mouvementReduit.matches);
        new MutationObserver(redessiner).observe(racine, { attributes: true, attributeFilter: ['data-theme'] });
        systemeSombre.addEventListener('change', redessiner);
    });
})();
