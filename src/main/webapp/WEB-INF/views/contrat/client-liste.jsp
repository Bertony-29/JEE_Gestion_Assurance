<%--
  Liste des contrats du client connecté (module P3), préparée par ClientContratServlet.
  Attribut : contrats.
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
            <p class="eyebrow">ESPACE CLIENT</p>
            <h1>Mes contrats</h1>
            <p>Consultez vos contrats et leurs garanties, du plus récent au plus ancien (date de début).</p>
        </div>
    </div>

    <section class="contract-panel">
        <div class="contract-table-wrapper">
            <table class="contract-table">
                <thead>
                <tr>
                    <th>Numéro</th>
                    <th>Type</th>
                    <th>Début</th>
                    <th>Fin</th>
                    <th>Prime</th>
                    <th>Statut</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="c" items="${contrats}">
                    <tr>
                        <td><a class="table-link" href="${ctx}/espace-client/contrats/${c.id}"><c:out value="${c.numero}"/></a></td>
                        <td><c:out value="${c.typeAssurance.nom}"/></td>
                        <td><ga:date valeur="${c.dateDebut}"/></td>
                        <td><ga:date valeur="${c.dateFin}"/></td>
                        <td class="sans-retour"><fmt:formatNumber value="${c.prime}" pattern="#,##0.00 €"/></td>
                        <td><span class="status-badge status-<c:out value='${c.statut}'/>"><c:out value="${c.statut.libelle}"/></span></td>
                    </tr>
                </c:forEach>
                <c:if test="${empty contrats}">
                    <tr><td colspan="6" class="empty-table">Vous n'avez aucun contrat.</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </section>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
