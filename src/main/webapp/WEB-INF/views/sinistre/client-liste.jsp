<%--
  Liste des sinistres du client connecté (module P4), préparée par ClientSinistresServlet.
  Attributs : sinistres, statuts (tableau d'énumération), statutChoisi ("" = tous), et ceux du layout
  commun (pageTitle, activePage).
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ga" tagdir="/WEB-INF/tags" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<fmt:setLocale value="fr_FR"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<section class="contract-page">
    <div class="contract-heading">
        <div>
            <p class="eyebrow">MES SINISTRES</p>
            <h1>Mes sinistres</h1>
            <p>Suivez l'avancement de vos déclarations.</p>
        </div>
        <div class="contract-heading-actions">
            <a class="primary-button" href="${ctx}/espace-client/sinistres/declarer">Déclarer un sinistre</a>
        </div>
    </div>

    <form class="contract-filters" method="get" action="${ctx}/espace-client/sinistres">
        <label>
            <span>Statut</span>
            <select name="statut">
                <option value="">Tous</option>
                <c:forEach var="s" items="${statuts}">
                    <option value="<c:out value='${s.name()}'/>" ${s.name() == statutChoisi ? 'selected' : ''}><c:out value="${s.libelle}"/></option>
                </c:forEach>
            </select>
        </label>
        <button class="secondary-button" type="submit">Filtrer</button>
    </form>

    <section class="contract-panel">
        <c:choose>
            <c:when test="${empty sinistres}">
                <p class="muted-text">Aucun sinistre.</p>
            </c:when>
            <c:otherwise>
                <div class="contract-table-wrapper">
                    <table class="contract-table">
                        <thead>
                        <tr>
                            <th>Numéro</th>
                            <th>Contrat</th>
                            <th>Date du sinistre</th>
                            <th>Type</th>
                            <th>Montant estimé</th>
                            <th>Statut</th>
                            <th>Indemnisation</th>
                        </tr>
                        </thead>
                        <tbody>
                        <c:forEach var="s" items="${sinistres}">
                            <tr>
                                <td><a class="table-link" href="${ctx}/espace-client/sinistres/<c:out value='${s.id}'/>"><c:out value="${s.numero}"/></a></td>
                                <td><c:out value="${s.contrat.numero}"/></td>
                                <td><ga:date valeur="${s.dateSinistre}"/></td>
                                <td><c:out value="${s.typeSinistreLibelle}"/></td>
                                <td class="sans-retour"><fmt:formatNumber value="${s.montantEstime}" pattern="#,##0.00 €"/></td>
                                <td><span class="pastille pastille-<c:out value='${s.statut}'/>"><c:out value="${s.statut.libelle}"/></span></td>
                                <td class="sans-retour">
                                    <c:if test="${not empty s.montantIndemnisation}">
                                        <fmt:formatNumber value="${s.montantIndemnisation}" pattern="#,##0.00 €"/>
                                    </c:if>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:otherwise>
        </c:choose>
    </section>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
