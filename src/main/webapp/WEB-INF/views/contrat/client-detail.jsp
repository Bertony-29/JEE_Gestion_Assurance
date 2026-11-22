<%--
  Fiche d'un contrat du client connecté, en lecture seule (module P3), préparée par ClientContratServlet.
  Attribut : contrat.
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
            <h1>Contrat <c:out value="${contrat.numero}"/></h1>
            <p><a class="back-link" href="${ctx}/espace-client/contrats">Retour à mes contrats</a></p>
        </div>
    </div>

    <section class="contract-panel">
        <dl class="detail-list">
            <div><dt>Numéro</dt><dd><c:out value="${contrat.numero}"/></dd></div>
            <div><dt>Statut</dt><dd><span class="status-badge status-<c:out value='${contrat.statut}'/>"><c:out value="${contrat.statut.libelle}"/></span></dd></div>
            <div><dt>Type d'assurance</dt><dd><c:out value="${contrat.typeAssurance.nom}"/></dd></div>
            <div><dt>Début</dt><dd><ga:date valeur="${contrat.dateDebut}"/></dd></div>
            <div><dt>Fin</dt><dd><ga:date valeur="${contrat.dateFin}"/></dd></div>
            <div><dt>Prime</dt><dd><fmt:formatNumber value="${contrat.prime}" pattern="#,##0.00 €"/></dd></div>
        </dl>
    </section>

    <section class="contract-panel">
        <h2>Garanties du contrat</h2>
        <div class="contract-table-wrapper">
            <table class="contract-table">
                <thead>
                <tr>
                    <th>Garantie</th>
                    <th>Description</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="g" items="${contrat.garantiesTriees}">
                    <tr>
                        <td><c:out value="${g.nom}"/></td>
                        <td><c:out value="${g.description}"/></td>
                    </tr>
                </c:forEach>
                <c:if test="${empty contrat.garantiesTriees}">
                    <tr><td colspan="2" class="empty-table">Aucune garantie.</td></tr>
                </c:if>
                </tbody>
            </table>
        </div>
    </section>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
