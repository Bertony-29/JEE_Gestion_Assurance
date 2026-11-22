<%--
  Formulaire de renouvellement d'un contrat (module P3), préparé par ContratServlet.
  Attributs : contrat, form (dateDebut, dateFin, prime), erreurs.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ga" tagdir="/WEB-INF/tags" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<section class="contract-page contract-form-page">
    <div class="contract-heading">
        <div>
            <p class="eyebrow">GESTION DES CONTRATS</p>
            <h1>Renouveler le contrat <c:out value="${contrat.numero}"/></h1>
            <p><a class="back-link" href="${ctx}/contrats/${contrat.id}">Retour au contrat</a></p>
        </div>
    </div>

    <c:if test="${not empty erreurs.global}">
        <p class="alert alert-error"><c:out value="${erreurs.global}"/></p>
    </c:if>

    <section class="contract-panel">
        <dl class="detail-list">
            <div><dt>Numéro</dt><dd><c:out value="${contrat.numero}"/></dd></div>
            <div><dt>Client</dt><dd><c:out value="${contrat.client.prenom} ${contrat.client.nom}"/></dd></div>
            <div><dt>Type d'assurance</dt><dd><c:out value="${contrat.typeAssurance.nom}"/></dd></div>
            <div><dt>Fin actuelle</dt><dd><ga:date valeur="${contrat.dateFin}"/></dd></div>
        </dl>
        <h2>Garanties reprises</h2>
        <ul class="coverage-list">
            <c:forEach var="g" items="${contrat.garantiesTriees}">
                <li><c:out value="${g.nom}"/></li>
            </c:forEach>
            <c:if test="${empty contrat.garantiesTriees}"><li>Aucune garantie.</li></c:if>
        </ul>
    </section>

    <form class="contract-form contract-panel" method="post" action="${ctx}/contrats/${contrat.id}/renouveler">
        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
        <input type="hidden" name="version" value="${contrat.version}">
        <div class="form-grid">
            <label>
                <span>Date de début *</span>
                <input type="date" name="dateDebut" required value="<c:out value='${form.dateDebut}'/>">
                <c:if test="${not empty erreurs.dateDebut}"><small class="field-error"><c:out value="${erreurs.dateDebut}"/></small></c:if>
            </label>
            <label>
                <span>Date de fin *</span>
                <input type="date" name="dateFin" required value="<c:out value='${form.dateFin}'/>">
                <c:if test="${not empty erreurs.dateFin}"><small class="field-error"><c:out value="${erreurs.dateFin}"/></small></c:if>
            </label>
            <label>
                <span>Prime annuelle (€) *</span>
                <input type="text" name="prime" inputmode="decimal" required value="<c:out value='${form.prime}'/>" placeholder="750,00">
                <c:if test="${not empty erreurs.prime}"><small class="field-error"><c:out value="${erreurs.prime}"/></small></c:if>
            </label>
        </div>
        <div class="form-actions">
            <a class="secondary-button" href="${ctx}/contrats/${contrat.id}">Annuler</a>
            <button class="primary-button button-reset" type="submit">Renouveler le contrat</button>
        </div>
    </form>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
