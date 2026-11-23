<%--
  Liste des sinistres côté agent et admin (module P4), préparée par AgentSinistresServlet.
  Attributs : sinistres, statuts (tableau d'énumération), statutChoisi ("" = tous), contratId (Long ou null),
  q (numéro ou nom du client recherché), traitePar (Map identifiant du sinistre vers « Prénom Nom » de l'agent
  qui l'a traité en dernier, voir SinistreService.agentsAyantTraite), et ceux du layout commun (pageTitle, activePage).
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
            <p class="eyebrow">GESTION DES SINISTRES</p>
            <h1>Sinistres</h1>
            <p>Filtrez par statut, par contrat, par numéro de sinistre ou par nom du client.</p>
        </div>
    </div>

    <form class="contract-filters" method="get" action="${ctx}/sinistres">
        <label>
            <span>Numéro ou nom du client</span>
            <input type="text" name="q" value="<c:out value='${q}'/>">
        </label>
        <label>
            <span>Statut</span>
            <select name="statut">
                <option value="">Tous</option>
                <c:forEach var="s" items="${statuts}">
                    <option value="<c:out value='${s.name()}'/>" ${s.name() == statutChoisi ? 'selected' : ''}><c:out value="${s.libelle}"/></option>
                </c:forEach>
            </select>
        </label>
        <label>
            <span>Contrat (identifiant)</span>
            <input type="number" min="1" name="contratId" value="<c:out value='${contratId}'/>">
        </label>
        <button class="secondary-button" type="submit">Filtrer</button>
    </form>

    <section class="contract-panel">
        <div class="contract-table-wrapper">
            <table class="contract-table">
                <thead>
                <tr>
                    <th>Numéro</th>
                    <th>Client</th>
                    <th>Contrat</th>
                    <th>Date du sinistre</th>
                    <th>Type</th>
                    <th>Montant estimé</th>
                    <th>Statut</th>
                    <th>Traité par</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="s" items="${sinistres}">
                    <tr>
                        <td><a class="table-link" href="${ctx}/sinistres/<c:out value='${s.id}'/>"><c:out value="${s.numero}"/></a></td>
                        <td><c:out value="${s.contrat.client.prenom} ${s.contrat.client.nom}"/></td>
                        <td><a class="table-link" href="${ctx}/sinistres?contratId=<c:out value='${s.contrat.id}'/>"><c:out value="${s.contrat.numero}"/></a></td>
                        <td><ga:date valeur="${s.dateSinistre}"/></td>
                        <td><c:out value="${s.typeSinistreLibelle}"/></td>
                        <td class="sans-retour"><fmt:formatNumber value="${s.montantEstime}" pattern="#,##0.00 €"/></td>
                        <td><span class="pastille pastille-<c:out value='${s.statut}'/>"><c:out value="${s.statut.libelle}"/></span></td>
                        <td data-libelle="Traité par"><c:choose>
                            <c:when test="${not empty traitePar[s.id]}"><c:out value="${traitePar[s.id]}"/></c:when>
                            <c:otherwise><span class="muted-text">Pas encore traité</span></c:otherwise>
                        </c:choose></td>
                    </tr>
                </c:forEach>
                <c:if test="${empty sinistres}">
                    <tr><td class="empty-table" colspan="8">Aucun sinistre.</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </section>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
