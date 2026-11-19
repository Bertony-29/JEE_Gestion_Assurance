<%--
  Tableau de bord statistique (module P5), page /statistiques, pour les rôles AGENT et ADMIN.
  Lit l'attribut "tableau" (TableauDeBord), les chaînes JSON json... et "estAdmin", posés par
  StatistiquesServlet. Le bloc « Indicateurs de performance » n'est affiché qu'à l'administrateur.

  Les blocs <script type="application/json"> reçoivent le JSON SANS <c:out> : c:out changerait les
  guillemets en &#034;, que le navigateur ne décode pas dans un <script>, et JSON.parse échouerait.
  L'échappement est fait côté Java par TableauDeBord.enJson.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<fmt:setLocale value="fr_FR"/>
<%-- Seule mise en page propre à P5 : la grille des graphiques et la hauteur fixe dont Chart.js a besoin. --%>
<style>
    .graphiques { display: grid; grid-template-columns: repeat(auto-fit, minmax(320px, 1fr)); gap: 18px; }
    .zone-graphique { position: relative; height: 260px; margin-top: 14px; }
</style>

<section class="contract-page">
    <div class="contract-heading">
        <div>
            <p class="eyebrow">PILOTAGE</p>
            <h1>Statistiques</h1>
            <p>Statistiques clients, contrats et financières, calculées à l'ouverture de la page.</p>
        </div>
    </div>

    <h2>Chiffres clés</h2>
    <div class="summary-grid">
        <article class="summary-card">
            <span class="card-label">Clients</span>
            <strong><c:out value="${tableau.clients.total_clients}"/></strong>
            <span><c:out value="${tableau.clients.clients_actifs}"/> actifs, <c:out value="${tableau.clients.clients_inactifs}"/> inactifs</span>
        </article>
        <article class="summary-card">
            <span class="card-label">Contrats actifs</span>
            <strong><c:out value="${tableau.contrats.actifs}"/></strong>
            <span><c:out value="${tableau.contrats.expires}"/> expirés, <c:out value="${tableau.contrats.resilies}"/> résiliés</span>
        </article>
        <article class="summary-card">
            <span class="card-label">Primes annuelles attendues</span>
            <strong class="amount"><fmt:formatNumber value="${tableau.primesAnnuellesAttendues}" minFractionDigits="2" maxFractionDigits="2"/>&nbsp;€</strong>
            <span>Somme des primes des contrats actifs</span>
        </article>
        <article class="summary-card">
            <span class="card-label">Encaissé</span>
            <strong class="amount"><fmt:formatNumber value="${tableau.resultatTechnique.encaisse}" minFractionDigits="2" maxFractionDigits="2"/>&nbsp;€</strong>
            <span>Paiements payés, toutes périodes</span>
        </article>
        <article class="summary-card">
            <span class="card-label">Indemnisations versées</span>
            <strong class="amount"><fmt:formatNumber value="${tableau.indemnisations.total_indemnise}" minFractionDigits="2" maxFractionDigits="2"/>&nbsp;€</strong>
            <span><c:out value="${tableau.indemnisations.nb_sinistres_indemnises}"/> sinistres indemnisés</span>
        </article>
        <article class="summary-card">
            <span class="card-label">Résultat technique</span>
            <strong class="amount"><fmt:formatNumber value="${tableau.resultatTechnique.resultat}" minFractionDigits="2" maxFractionDigits="2"/>&nbsp;€</strong>
            <span>Encaissé moins indemnisé</span>
        </article>
        <article class="summary-card">
            <span class="card-label">Taux de recouvrement</span>
            <strong class="amount">
                <c:choose>
                    <c:when test="${empty tableau.tauxRecouvrement}">non calculable</c:when>
                    <c:otherwise><fmt:formatNumber value="${tableau.tauxRecouvrement}" minFractionDigits="1" maxFractionDigits="1"/>&nbsp;%</c:otherwise>
                </c:choose>
            </strong>
            <span>Part payée des échéances échues</span>
        </article>
    </div>

    <h2>Graphiques</h2>
    <div class="graphiques">
        <section class="panel">
            <h2>Nouveaux clients par mois</h2>
            <div class="zone-graphique"><canvas id="graphNouveauxClients"></canvas></div>
        </section>
        <section class="panel">
            <h2>Clients par type d'assurance</h2>
            <div class="zone-graphique"><canvas id="graphClientsType"></canvas></div>
        </section>
        <section class="panel">
            <h2>Contrats par statut</h2>
            <div class="zone-graphique"><canvas id="graphContratsStatut"></canvas></div>
        </section>
        <section class="panel">
            <h2>Nouveaux contrats par mois</h2>
            <div class="zone-graphique"><canvas id="graphContratsMois"></canvas></div>
        </section>
        <section class="panel">
            <h2>Encaissé par mois (€)</h2>
            <div class="zone-graphique"><canvas id="graphEncaisseMois"></canvas></div>
        </section>
        <section class="panel">
            <h2>Montants des paiements par statut (€)</h2>
            <div class="zone-graphique"><canvas id="graphPaiementsStatut"></canvas></div>
        </section>
    </div>

    <script type="application/json" id="donnees-nouveaux-clients">${jsonNouveauxClients}</script>
    <script type="application/json" id="donnees-clients-type">${jsonClientsType}</script>
    <script type="application/json" id="donnees-contrats-statut">${jsonContratsStatut}</script>
    <script type="application/json" id="donnees-contrats-mois">${jsonContratsMois}</script>
    <script type="application/json" id="donnees-encaisse-mois">${jsonEncaisseMois}</script>
    <script type="application/json" id="donnees-paiements-statut">${jsonPaiementsStatut}</script>

    <section class="contract-panel">
        <h2>Clients à relancer</h2>
        <c:choose>
            <c:when test="${empty tableau.retardsParClient}">
                <p class="muted-text">Aucun paiement en retard.</p>
            </c:when>
            <c:otherwise>
                <div class="contract-table-wrapper">
                    <table class="contract-table">
                        <thead>
                        <tr>
                            <th>Client</th>
                            <th>Email</th>
                            <th>Échéances en retard</th>
                            <th>Montant en retard</th>
                            <th>Plus ancienne échéance</th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="r" items="${tableau.retardsParClient}">
                            <tr>
                                <td><c:out value="${r.prenom} ${r.nom}"/></td>
                                <td><c:out value="${r.email}"/></td>
                                <td><c:out value="${r.nb_en_retard}"/></td>
                                <td><fmt:formatNumber value="${r.montant_en_retard}" minFractionDigits="2" maxFractionDigits="2"/>&nbsp;€</td>
                                <td><c:out value="${r.plus_ancienne_echeance}"/></td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:otherwise>
        </c:choose>
    </section>

    <c:if test="${estAdmin}">
        <h2>Indicateurs de performance</h2>
        <div class="summary-grid">
            <article class="summary-card">
                <span class="card-label">Taux de résiliation</span>
                <strong class="amount">
                    <c:choose>
                        <c:when test="${empty tableau.tauxResiliation}">non calculable</c:when>
                        <c:otherwise><fmt:formatNumber value="${tableau.tauxResiliation}" minFractionDigits="1" maxFractionDigits="1"/>&nbsp;%</c:otherwise>
                    </c:choose>
                </strong>
                <span>Part des contrats commencés sur 12 mois déjà résiliés. Il mesure la fidélité des clients.</span>
            </article>
            <article class="summary-card">
                <span class="card-label">Taux de paiements en retard</span>
                <strong class="amount">
                    <c:choose>
                        <c:when test="${empty tableau.tauxRetard}">non calculable</c:when>
                        <c:otherwise><fmt:formatNumber value="${tableau.tauxRetard}" minFractionDigits="1" maxFractionDigits="1"/>&nbsp;%</c:otherwise>
                    </c:choose>
                </strong>
                <span>Part des échéances en retard. Un taux qui monte annonce des impayés.</span>
            </article>
            <article class="summary-card">
                <span class="card-label">Taux d'acceptation des sinistres</span>
                <strong class="amount">
                    <c:choose>
                        <c:when test="${empty tableau.tauxAcceptationSinistres}">non calculable</c:when>
                        <c:otherwise><fmt:formatNumber value="${tableau.tauxAcceptationSinistres}" minFractionDigits="1" maxFractionDigits="1"/>&nbsp;%</c:otherwise>
                    </c:choose>
                </strong>
                <span>Part des sinistres tranchés qui ont été acceptés. Un taux bas peut signaler des déclarations hors garantie.</span>
            </article>
            <article class="summary-card">
                <span class="card-label">Ratio sinistres / primes</span>
                <strong class="amount">
                    <c:choose>
                        <c:when test="${empty tableau.ratioSinistresPrimes}">non calculable</c:when>
                        <c:otherwise><fmt:formatNumber value="${tableau.ratioSinistresPrimes}" minFractionDigits="1" maxFractionDigits="1"/>&nbsp;%</c:otherwise>
                    </c:choose>
                </strong>
                <span>Part des primes encaissées sur 12 mois reversée en indemnisations. Au-dessus de 100 %, la compagnie verse plus qu'elle n'encaisse.</span>
            </article>
        </div>

        <div class="graphiques">
            <section class="panel">
                <h2>Prime annuelle moyenne par type (€)</h2>
                <div class="zone-graphique"><canvas id="graphPrimeType"></canvas></div>
                <p class="muted-text">Prime annuelle moyenne des contrats, tous statuts, par type d'assurance.</p>
            </section>
        </div>
        <script type="application/json" id="donnees-prime-type">${jsonPrimeType}</script>
    </c:if>
</section>

<%-- Chart.js est servi en fichier local (aucun CDN). --%>
<script src="${pageContext.request.contextPath}/assets/js/chart.umd.min.js"></script>
<script src="${pageContext.request.contextPath}/assets/js/statistiques.js"></script>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
