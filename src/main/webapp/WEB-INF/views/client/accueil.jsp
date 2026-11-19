<%--
  Accueil de l'espace client, préparé par AccueilClientServlet.
  Attributs : contexte (ContexteClient), contratsActifs (List<ContratInfo>), derniersSinistres (List<SinistreInfo>).
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<fmt:setLocale value="fr_FR"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<section class="hero">
    <div>
        <p class="eyebrow">Espace client</p>
        <h1>Bonjour <c:out value="${contexte.prenom}"/></h1>
        <p>Retrouvez ici l'essentiel de vos contrats, sinistres et paiements.</p>
    </div>
    <a class="primary-button" href="${ctx}/espace-client/assistant">Poser une question</a>
</section>

<section class="content-grid">
    <article class="panel" id="contrats">
        <div class="panel-heading">
            <div>
                <p class="eyebrow">Contrats</p>
                <h2>Mes contrats</h2>
            </div>
        </div>
        <p>
            Nombre de contrats : <strong><c:out value="${contexte.nombreContrats}"/></strong>,
            dont <strong><c:out value="${contratsActifs.size()}"/></strong> actif(s).
        </p>
        <c:choose>
            <c:when test="${empty contratsActifs}">
                <p class="muted-text">Aucun contrat actif.</p>
            </c:when>
            <c:otherwise>
                <div class="contract-table-wrapper">
                    <table class="contract-table">
                        <thead>
                        <tr>
                            <th>Numéro</th>
                            <th>Type</th>
                            <th>Échéance</th>
                            <th>Prime</th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="contrat" items="${contratsActifs}">
                            <tr>
                                <td><c:out value="${contrat.numero}"/></td>
                                <td><c:out value="${contrat.typeAssurance}"/></td>
                                <td><c:out value="${contrat.dateFin}"/></td>
                                <td><fmt:formatNumber value="${contrat.prime}" pattern="#,##0.00 €"/></td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:otherwise>
        </c:choose>
        <p><a class="table-link" href="${ctx}/espace-client/contrats">Voir mes contrats</a></p>
    </article>

    <article class="panel" id="sinistres">
        <div class="panel-heading">
            <div>
                <p class="eyebrow">Sinistres</p>
                <h2>Mes derniers sinistres</h2>
            </div>
        </div>
        <p>Sinistres en cours : <strong><c:out value="${contexte.nombreSinistresEnCours}"/></strong></p>
        <c:choose>
            <c:when test="${empty derniersSinistres}">
                <p class="muted-text">Aucun sinistre déclaré.</p>
            </c:when>
            <c:otherwise>
                <div class="contract-table-wrapper">
                    <table class="contract-table">
                        <thead>
                        <tr>
                            <th>Numéro</th>
                            <th>Contrat</th>
                            <th>Type</th>
                            <th>Date</th>
                            <th>Statut</th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="sinistre" items="${derniersSinistres}">
                            <tr>
                                <td><c:out value="${sinistre.numero}"/></td>
                                <td><c:out value="${sinistre.numeroContrat}"/></td>
                                <td><c:out value="${sinistre.typeSinistre}"/></td>
                                <td><c:out value="${sinistre.dateSinistre}"/></td>
                                <td><c:out value="${sinistre.statutLibelle}"/></td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:otherwise>
        </c:choose>
        <p><a class="table-link" href="${ctx}/espace-client/sinistres">Voir mes sinistres</a></p>
    </article>
</section>

<section class="content-grid">
    <article class="panel" id="paiements">
        <div class="panel-heading">
            <div>
                <p class="eyebrow">Paiements</p>
                <h2>Prochaines échéances</h2>
            </div>
        </div>
        <c:choose>
            <c:when test="${empty contexte.prochainesEcheances}">
                <p class="muted-text">Aucune échéance à venir.</p>
            </c:when>
            <c:otherwise>
                <div class="contract-table-wrapper">
                    <table class="contract-table">
                        <thead>
                        <tr>
                            <th>Date</th>
                            <th>Montant</th>
                            <th>Contrat</th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="echeance" items="${contexte.prochainesEcheances}">
                            <tr>
                                <td><c:out value="${echeance.dateEcheance}"/></td>
                                <td><fmt:formatNumber value="${echeance.montant}" pattern="#,##0.00 €"/></td>
                                <td><c:out value="${echeance.numeroContrat}"/></td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:otherwise>
        </c:choose>

        <c:choose>
            <c:when test="${empty contexte.retards}">
                <p class="muted-text">Aucun paiement en retard.</p>
            </c:when>
            <c:otherwise>
                <h3>Paiements en retard</h3>
                <div class="contract-table-wrapper">
                    <table class="contract-table">
                        <thead>
                        <tr>
                            <th>Date</th>
                            <th>Montant</th>
                            <th>Contrat</th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="retard" items="${contexte.retards}">
                            <tr>
                                <td><c:out value="${retard.dateEcheance}"/></td>
                                <td><fmt:formatNumber value="${retard.montant}" pattern="#,##0.00 €"/></td>
                                <td><c:out value="${retard.numeroContrat}"/></td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:otherwise>
        </c:choose>
        <p><a class="table-link" href="${ctx}/espace-client/paiements">Voir mes paiements</a></p>
    </article>

    <article class="panel">
        <div class="panel-heading">
            <div>
                <p class="eyebrow">Liens rapides</p>
                <h2>Que souhaitez-vous faire ?</h2>
            </div>
        </div>
        <div class="quick-actions">
            <a href="${ctx}/espace-client/sinistres/declarer"><span class="action-icon">+</span><span><strong>Déclarer un sinistre</strong></span></a>
            <a href="${ctx}/espace-client/assistant"><span class="action-icon">?</span><span><strong>Assistant</strong></span></a>
            <a href="${ctx}/profil"><span class="action-icon">P</span><span><strong>Mon profil</strong></span></a>
        </div>
    </article>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
