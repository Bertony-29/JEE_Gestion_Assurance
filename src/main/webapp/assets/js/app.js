/*
 * Confort de l'interface. Rien ici n'est indispensable : sans JavaScript, toutes les pages et
 * tous les formulaires fonctionnent, et le thème suit simplement celui du système.
 *
 *  1. Thème clair ou sombre : applique le choix mémorisé avant le premier affichage, puis
 *     branche l'interrupteur de l'en-tête.
 *  2. Confirmation : un formulaire qui porte data-confirmer="question" ouvre la fenêtre du pied de page.
 *     data-confirmer-non="libellé" renomme le bouton qui ferme sans rien faire (« Annuler » par défaut),
 *     pour une action qui est elle-même une annulation.
 *  3. Envoi en cours : le bouton d'un formulaire envoyé affiche un petit anneau.
 */
(function () {
    'use strict';

    var CLE = 'ga-theme';
    var racine = document.documentElement;
    var systemeSombre = window.matchMedia('(prefers-color-scheme: dark)');

    function lireChoix() {
        try { return window.localStorage.getItem(CLE); } catch (e) { return null; }
    }
    function ecrireChoix(valeur) {
        try {
            if (valeur) { window.localStorage.setItem(CLE, valeur); } else { window.localStorage.removeItem(CLE); }
        } catch (e) { /* stockage refusé : le choix ne vaut que pour cette page */ }
    }
    function appliquer(choix) {
        if (choix === 'light' || choix === 'dark') { racine.setAttribute('data-theme', choix); }
        else { racine.removeAttribute('data-theme'); }
    }
    function estSombre() {
        var force = racine.getAttribute('data-theme');
        return force ? force === 'dark' : systemeSombre.matches;
    }

    // 1. Avant le premier affichage : pas d'éclair de thème au chargement.
    appliquer(lireChoix());

    document.addEventListener('DOMContentLoaded', function () {
        // ---- Interrupteur de thème
        var bascule = document.querySelector('[data-bascule-theme]');
        function refleter() { if (bascule) { bascule.setAttribute('aria-checked', estSombre() ? 'true' : 'false'); } }
        if (bascule) {
            bascule.hidden = false;
            refleter();
            bascule.addEventListener('click', function () {
                var voulu = estSombre() ? 'light' : 'dark';
                // Si le choix rejoint le thème du système, on oublie le choix : l'appli suit de nouveau le système.
                var memoire = (voulu === 'dark') === systemeSombre.matches ? null : voulu;
                function changer() { appliquer(memoire); ecrireChoix(memoire); refleter(); }
                if (document.startViewTransition) { document.startViewTransition(changer); } else { changer(); }
            });
            systemeSombre.addEventListener('change', refleter);
        }

        // ---- Fenêtre de confirmation
        var fenetre = document.getElementById('confirmation');
        if (fenetre && typeof fenetre.showModal === 'function') {
            var texte = fenetre.querySelector('[data-confirmation-texte]');
            var non = fenetre.querySelector('[data-confirmation-non]');
            var libelleNon = non.textContent;
            var enAttente = null;
            document.addEventListener('submit', function (evenement) {
                var formulaire = evenement.target;
                if (!formulaire.hasAttribute('data-confirmer') || formulaire.hasAttribute('data-confirme')) { return; }
                evenement.preventDefault();
                enAttente = { formulaire: formulaire, bouton: evenement.submitter };
                texte.textContent = formulaire.getAttribute('data-confirmer');
                non.textContent = formulaire.getAttribute('data-confirmer-non') || libelleNon;
                fenetre.showModal();
            });
            non.addEventListener('click', function () { fenetre.close(); });
            fenetre.querySelector('[data-confirmation-oui]').addEventListener('click', function () {
                fenetre.close();
                if (!enAttente) { return; }
                enAttente.formulaire.setAttribute('data-confirme', '');
                if (enAttente.formulaire.requestSubmit) { enAttente.formulaire.requestSubmit(enAttente.bouton || undefined); }
                else { enAttente.formulaire.submit(); }
            });
            fenetre.addEventListener('close', function () { if (enAttente && !enAttente.formulaire.hasAttribute('data-confirme')) { enAttente = null; } });
        }

        // ---- Envoi en cours
        document.addEventListener('submit', function (evenement) {
            if (evenement.defaultPrevented) { return; }
            var bouton = evenement.submitter;
            if (bouton && bouton.classList.contains('bouton')) { bouton.setAttribute('aria-busy', 'true'); }
        });
        // Retour arrière du navigateur : la page revient telle quelle, on retire l'anneau.
        window.addEventListener('pageshow', function () {
            var occupes = document.querySelectorAll('.bouton[aria-busy="true"]');
            for (var i = 0; i < occupes.length; i++) { occupes[i].removeAttribute('aria-busy'); }
            var confirmes = document.querySelectorAll('form[data-confirme]');
            for (var j = 0; j < confirmes.length; j++) { confirmes[j].removeAttribute('data-confirme'); }
        });
    });
})();
