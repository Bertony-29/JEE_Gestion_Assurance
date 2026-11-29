<%--
  Tableau de bord statistique (module P5), page /statistiques, pour les rôles AGENT et ADMIN.
  Lit l'attribut "tableau" (TableauDeBord), les chaînes JSON json... et "estAdmin", posés par
  StatistiquesServlet. Le bloc « Indicateurs de performance » n'est affiché qu'à l'administrateur.

  Les blocs <script type="application/json"> reçoivent le JSON SANS <c:out> : c:out changerait les
  guillemets en &#034;, que le navigateur ne décode pas dans un <script>, et JSON.parse échouerait.
  L'échappement est fait côté Java par TableauDeBord.enJson.

  Les parcours lisent la valeur d'un chiffre clé sur la ligne qui suit son libellé (« >Chiffre d'affaires</span> ») :
  chaque libellé reste dans un <span> et sa valeur sur la ligne suivante, sans rien entre les deux.
  Mise en page et couleurs des graphiques : app.css, partie « Statistiques (graphiques) ».
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ga" tagdir="/WEB-INF/tags" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<fmt:setLocale value="fr_FR"/>

<div class="entete-page">
    <div>
        <p class="surtitre">PILOTAGE</p>
        <h1>Statistiques</h1>
        <p class="chapo">Statistiques clients, contrats et financières, calculées à l'ouverture de la page.</p>
    </div>
</div>

<div class="pile-large statistiques">
    <%-- Chiffres clés : le résultat en vedette, suivi des deux montants dont il est la différence. --%>
    <section class="pile" aria-labelledby="titre-chiffres">
        <h2 id="titre-chiffres" class="stats-intertitre">Chiffres clés</h2>
        <div class="grille-chiffres stats-chiffres">
            <article class="carte carte-inverse chiffre stats-vedette">
                <span class="chiffre-libelle">Résultat technique</span>
                <p class="chiffre-valeur num"><fmt:formatNumber value="${tableau.resultatTechnique.resultat}" minFractionDigits="2" maxFractionDigits="2"/>&nbsp;<span class="chiffre-unite">€</span></p>
                <p class="chiffre-note">Chiffre d'affaires moins indemnisations</p>
            </article>
            <article class="carte chiffre">
                <span class="chiffre-libelle">Chiffre d'affaires</span>
                <p class="chiffre-valeur num"><fmt:formatNumber value="${tableau.resultatTechnique.encaisse}" minFractionDigits="2" maxFractionDigits="2"/>&nbsp;<span class="chiffre-unite">€</span></p>
                <p class="chiffre-note">Paiements payés, toutes périodes</p>
            </article>
            <article class="carte chiffre">
                <span class="chiffre-libelle">Indemnisations versées</span>
                <p class="chiffre-valeur num"><fmt:formatNumber value="${tableau.indemnisations.total_indemnise}" minFractionDigits="2" maxFractionDigits="2"/>&nbsp;<span class="chiffre-unite">€</span></p>
                <p class="chiffre-note"><span class="num"><c:out value="${tableau.indemnisations.nb_sinistres_indemnises}"/></span> sinistres indemnisés</p>
            </article>
            <article class="carte chiffre">
                <span class="chiffre-libelle">Clients</span>
                <p class="chiffre-valeur num"><c:out value="${tableau.clients.total_clients}"/></p>
                <p class="chiffre-note"><span class="num"><c:out value="${tableau.clients.clients_actifs}"/></span> actifs, <span class="num"><c:out value="${tableau.clients.clients_inactifs}"/></span> inactifs</p>
            </article>
            <article class="carte chiffre">
                <span class="chiffre-libelle">Contrats actifs</span>
                <p class="chiffre-valeur num"><c:out value="${tableau.contrats.actifs}"/></p>
                <p class="chiffre-note"><span class="num"><c:out value="${tableau.contrats.expires}"/></span> expirés, <span class="num"><c:out value="${tableau.contrats.resilies}"/></span> résiliés</p>
            </article>
            <article class="carte chiffre">
                <span class="chiffre-libelle">Primes annuelles attendues</span>
                <p class="chiffre-valeur num"><fmt:formatNumber value="${tableau.primesAnnuellesAttendues}" minFractionDigits="2" maxFractionDigits="2"/>&nbsp;<span class="chiffre-unite">€</span></p>
                <p class="chiffre-note">Somme des primes des contrats actifs</p>
            </article>
            <article class="carte chiffre">
                <span class="chiffre-libelle">Taux de recouvrement</span>
                <p class="chiffre-valeur num">
                    <c:choose>
                        <c:when test="${empty tableau.tauxRecouvrement}"><span class="stats-indisponible">non calculable</span></c:when>
                        <c:otherwise><fmt:formatNumber value="${tableau.tauxRecouvrement}" minFractionDigits="1" maxFractionDigits="1"/>&nbsp;<span class="chiffre-unite">%</span></c:otherwise>
                    </c:choose>
                </p>
                <p class="chiffre-note">Part payée des échéances échues</p>
            </article>
        </div>
    </section>

    <%-- Graphiques : chaque canvas est dessiné par statistiques.js ; sans script, la carte garde son titre. --%>
    <section class="pile" aria-labelledby="titre-graphiques">
        <h2 id="titre-graphiques" class="stats-intertitre">Graphiques</h2>
        <div class="grille-cartes stats-graphiques">
            <section class="carte stats-graphique">
                <div class="carte-titre"><h3>Nouveaux clients par mois</h3></div>
                <div class="stats-zone"><canvas id="graphNouveauxClients" role="img" aria-label="Histogramme du nombre de nouveaux clients par mois"></canvas></div>
            </section>
            <section class="carte stats-graphique">
                <div class="carte-titre"><h3>Clients par type d'assurance</h3></div>
                <div class="stats-zone"><canvas id="graphClientsType" role="img" aria-label="Anneau de répartition des clients par type d'assurance"></canvas></div>
            </section>
            <section class="carte stats-graphique">
                <div class="carte-titre"><h3>Contrats par statut</h3></div>
                <div class="stats-zone"><canvas id="graphContratsStatut" role="img" aria-label="Barres horizontales du nombre de contrats par statut"></canvas></div>
            </section>
            <section class="carte stats-graphique">
                <div class="carte-titre"><h3>Contrats par type d'assurance</h3></div>
                <div class="stats-zone"><canvas id="graphContratsType" role="img" aria-label="Barres horizontales du nombre de contrats par type d'assurance, tous statuts"></canvas></div>
            </section>
            <section class="carte stats-graphique">
                <div class="carte-titre"><h3>Nouveaux contrats par mois</h3></div>
                <div class="stats-zone"><canvas id="graphContratsMois" role="img" aria-label="Courbe du nombre de nouveaux contrats par mois"></canvas></div>
            </section>
            <section class="carte stats-graphique">
                <div class="carte-titre"><h3>Encaissé par mois (€)</h3></div>
                <div class="stats-zone"><canvas id="graphEncaisseMois" role="img" aria-label="Courbe des montants encaissés par mois, en euros"></canvas></div>
            </section>
            <section class="carte stats-graphique">
                <div class="carte-titre"><h3>Indemnisations par mois (€)</h3></div>
                <div class="stats-zone"><canvas id="graphIndemnisationsMois" role="img" aria-label="Courbe des montants indemnisés par mois de déclaration du sinistre, en euros"></canvas></div>
            </section>
            <section class="carte stats-graphique">
                <div class="carte-titre"><h3>Montants des paiements par statut (€)</h3></div>
                <div class="stats-zone"><canvas id="graphPaiementsStatut" role="img" aria-label="Histogramme des montants des paiements par statut, en euros"></canvas></div>
            </section>
        </div>
    </section>

    <script type="application/json" id="donnees-nouveaux-clients">${jsonNouveauxClients}</script>
    <script type="application/json" id="donnees-clients-type">${jsonClientsType}</script>
    <script type="application/json" id="donnees-contrats-statut">${jsonContratsStatut}</script>
    <script type="application/json" id="donnees-contrats-mois">${jsonContratsMois}</script>
    <script type="application/json" id="donnees-encaisse-mois">${jsonEncaisseMois}</script>
    <script type="application/json" id="donnees-paiements-statut">${jsonPaiementsStatut}</script>
    <script type="application/json" id="donnees-contrats-type">${jsonContratsType}</script>
    <script type="application/json" id="donnees-indemnisations-mois">${jsonIndemnisationsMois}</script>

    <section class="pile" aria-labelledby="titre-relances">
        <h2 id="titre-relances" class="stats-intertitre">Clients à relancer</h2>
        <c:choose>
            <c:when test="${empty tableau.retardsParClient}">
                <p class="alerte alerte-succes">Aucun paiement en retard.</p>
            </c:when>
            <c:otherwise>
                <div class="tableau-cadre">
                    <table class="tableau tableau-cartes">
                        <thead>
                        <tr>
                            <th>Client</th>
                            <th>Email</th>
                            <th class="num">Échéances en retard</th>
                            <th class="num">Montant en retard</th>
                            <th class="num">Plus ancienne échéance</th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="r" items="${tableau.retardsParClient}">
                            <tr>
                                <td class="fort" data-libelle="Client"><c:out value="${r.prenom} ${r.nom}"/></td>
                                <td data-libelle="Email"><c:out value="${r.email}"/></td>
                                <td class="num" data-libelle="Échéances en retard"><c:out value="${r.nb_en_retard}"/></td>
                                <td class="num" data-libelle="Montant en retard"><fmt:formatNumber value="${r.montant_en_retard}" minFractionDigits="2" maxFractionDigits="2"/>&nbsp;€</td>
                                <td class="num" data-libelle="Plus ancienne échéance"><ga:date valeur="${r.plus_ancienne_echeance}"/></td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:otherwise>
        </c:choose>
    </section>

    <c:if test="${estAdmin}">
        <%-- Réservé à l'administrateur : quatre taux à gauche, la prime moyenne par type à droite. --%>
        <section class="pile" aria-labelledby="titre-performance">
            <h2 id="titre-performance" class="stats-intertitre">Indicateurs de performance</h2>
            <div class="stats-performance">
                <div class="grille-chiffres stats-taux">
                    <article class="carte chiffre">
                        <span class="chiffre-libelle">Taux de résiliation</span>
                        <p class="chiffre-valeur num">
                            <c:choose>
                                <c:when test="${empty tableau.tauxResiliation}"><span class="stats-indisponible">non calculable</span></c:when>
                                <c:otherwise><fmt:formatNumber value="${tableau.tauxResiliation}" minFractionDigits="1" maxFractionDigits="1"/>&nbsp;<span class="chiffre-unite">%</span></c:otherwise>
                            </c:choose>
                        </p>
                        <p class="chiffre-note">Part des contrats commencés sur 12 mois déjà résiliés. Il mesure la fidélité des clients.</p>
                    </article>
                    <article class="carte chiffre">
                        <span class="chiffre-libelle">Taux de paiements en retard</span>
                        <p class="chiffre-valeur num">
                            <c:choose>
                                <c:when test="${empty tableau.tauxRetard}"><span class="stats-indisponible">non calculable</span></c:when>
                                <c:otherwise><fmt:formatNumber value="${tableau.tauxRetard}" minFractionDigits="1" maxFractionDigits="1"/>&nbsp;<span class="chiffre-unite">%</span></c:otherwise>
                            </c:choose>
                        </p>
                        <p class="chiffre-note">Part des échéances en retard. Un taux qui monte annonce des impayés.</p>
                    </article>
                    <article class="carte chiffre">
                        <span class="chiffre-libelle">Taux d'acceptation des sinistres</span>
                        <p class="chiffre-valeur num">
                            <c:choose>
                                <c:when test="${empty tableau.tauxAcceptationSinistres}"><span class="stats-indisponible">non calculable</span></c:when>
                                <c:otherwise><fmt:formatNumber value="${tableau.tauxAcceptationSinistres}" minFractionDigits="1" maxFractionDigits="1"/>&nbsp;<span class="chiffre-unite">%</span></c:otherwise>
                            </c:choose>
                        </p>
                        <p class="chiffre-note">Part des sinistres tranchés qui ont été acceptés. Un taux bas peut signaler des déclarations hors garantie.</p>
                    </article>
                    <article class="carte chiffre">
                        <span class="chiffre-libelle">Ratio sinistres / primes</span>
                        <p class="chiffre-valeur num">
                            <c:choose>
                                <c:when test="${empty tableau.ratioSinistresPrimes}"><span class="stats-indisponible">non calculable</span></c:when>
                                <c:otherwise><fmt:formatNumber value="${tableau.ratioSinistresPrimes}" minFractionDigits="1" maxFractionDigits="1"/>&nbsp;<span class="chiffre-unite">%</span></c:otherwise>
                            </c:choose>
                        </p>
                        <p class="chiffre-note">Part des primes encaissées sur 12 mois reversée en indemnisations. Au-dessus de 100 %, la compagnie verse plus qu'elle n'encaisse.</p>
                    </article>
                </div>
                <section class="carte stats-graphique">
                    <div class="carte-titre"><h3>Prime annuelle moyenne par type (€)</h3></div>
                    <div class="stats-zone"><canvas id="graphPrimeType" role="img" aria-label="Barres horizontales de la prime annuelle moyenne par type d'assurance, en euros"></canvas></div>
                    <p class="texte-doux texte-petit">Prime annuelle moyenne des contrats, tous statuts, par type d'assurance.</p>
                </section>
            </div>
            <script type="application/json" id="donnees-prime-type">${jsonPrimeType}</script>
        </section>
    </c:if>
</div>

<%-- Chart.js est servi en fichier local (aucun CDN). --%>
<script src="${pageContext.request.contextPath}/assets/js/chart.umd.min.js"></script>
<script src="${pageContext.request.contextPath}/assets/js/statistiques.js"></script>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
