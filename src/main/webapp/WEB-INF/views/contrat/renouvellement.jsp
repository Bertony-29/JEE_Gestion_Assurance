<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="contract-page contract-form-page">
    <a class="back-link" href="${pageContext.request.contextPath}/contrats/${contrat.id}">← Annuler</a>
    <div class="contract-heading">
        <div>
            <p class="eyebrow">RENOUVELLEMENT</p>
            <h1>Renouveler <c:out value="${contrat.numero}" /></h1>
            <p>Un nouveau contrat sera créé et relié à celui-ci pour conserver l’historique.</p>
        </div>
    </div>

    <c:if test="${not empty erreurGlobale}"><p class="alert alert-error"><c:out value="${erreurGlobale}" /></p></c:if>

    <form class="contract-panel contract-form" method="post" action="${pageContext.request.contextPath}/contrats/${contrat.id}/renouveler">
        <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
        <div class="renewal-summary">
            <span>Client <strong><c:out value="${contrat.clientNom}" /></strong></span>
            <span>Type <strong><c:out value="${contrat.typeAssurance}" /></strong></span>
            <span>Fin actuelle <strong>${contrat.dateFin}</strong></span>
        </div>
        <div class="form-grid">
            <label class="form-field-wide">
                <span>Nouveau numéro *</span>
                <input name="numero" maxlength="50" required value="<c:out value='${form.numero}'/>">
                <c:if test="${not empty erreurs.numero}"><small class="field-error"><c:out value="${erreurs.numero}" /></small></c:if>
            </label>
            <label>
                <span>Nouvelle date de début *</span>
                <input type="date" name="dateDebut" required value="<c:out value='${form.dateDebut}'/>">
                <c:if test="${not empty erreurs.dateDebut}"><small class="field-error"><c:out value="${erreurs.dateDebut}" /></small></c:if>
            </label>
            <label>
                <span>Nouvelle date de fin *</span>
                <input type="date" name="dateFin" required value="<c:out value='${form.dateFin}'/>">
                <c:if test="${not empty erreurs.dateFin}"><small class="field-error"><c:out value="${erreurs.dateFin}" /></small></c:if>
            </label>
            <label class="form-field-wide">
                <span>Nouvelle prime (€) *</span>
                <input name="prime" inputmode="decimal" required value="<c:out value='${form.prime}'/>">
                <c:if test="${not empty erreurs.prime}"><small class="field-error"><c:out value="${erreurs.prime}" /></small></c:if>
            </label>
        </div>
        <div class="form-actions">
            <a class="secondary-button" href="${pageContext.request.contextPath}/contrats/${contrat.id}">Annuler</a>
            <button class="primary-button button-reset" type="submit">Créer le renouvellement</button>
        </div>
    </form>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
