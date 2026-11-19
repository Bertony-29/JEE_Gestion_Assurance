<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<c:choose>
    <c:when test="${modeFormulaire == 'modifier'}">
        <c:set var="formAction" value="/contrats/${contrat.id}/modifier" />
        <c:set var="cancelLink" value="/contrats/${contrat.id}" />
    </c:when>
    <c:otherwise>
        <c:set var="formAction" value="/contrats/nouveau" />
        <c:set var="cancelLink" value="/contrats" />
    </c:otherwise>
</c:choose>

<section class="contract-page contract-form-page">
    <a class="back-link" href="${pageContext.request.contextPath}${cancelLink}">← Annuler</a>
    <div class="contract-heading">
        <div>
            <p class="eyebrow">${modeFormulaire == 'modifier' ? 'MODIFICATION' : 'NOUVEAU CONTRAT'}</p>
            <h1>${modeFormulaire == 'modifier' ? 'Modifier le contrat' : 'Créer un contrat'}</h1>
            <p>Les données sont vérifiées avant leur enregistrement.</p>
        </div>
    </div>

    <c:if test="${not empty erreurGlobale}"><p class="alert alert-error"><c:out value="${erreurGlobale}" /></p></c:if>

    <form class="contract-panel contract-form" method="post"
          action="${pageContext.request.contextPath}${formAction}">
        <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
        <div class="form-grid">
            <label>
                <span>Numéro du contrat *</span>
                <input name="numero" maxlength="50" required value="<c:out value='${form.numero}'/>" placeholder="AUTO-2027-0001">
                <c:if test="${not empty erreurs.numero}"><small class="field-error"><c:out value="${erreurs.numero}" /></small></c:if>
            </label>
            <label>
                <span>Client *</span>
                <input name="clientNom" maxlength="100" required value="<c:out value='${form.clientNom}'/>" placeholder="Prénom Nom">
                <c:if test="${not empty erreurs.clientNom}"><small class="field-error"><c:out value="${erreurs.clientNom}" /></small></c:if>
            </label>
            <label>
                <span>Type d’assurance *</span>
                <select name="typeAssurance" required>
                    <option value="">Sélectionner</option>
                    <c:forEach items="${['Automobile','Habitation','Santé','Voyage','Professionnelle']}" var="type">
                        <option value="${type}" ${form.typeAssurance == type ? 'selected' : ''}>${type}</option>
                    </c:forEach>
                </select>
                <c:if test="${not empty erreurs.typeAssurance}"><small class="field-error"><c:out value="${erreurs.typeAssurance}" /></small></c:if>
            </label>
            <label>
                <span>Prime annuelle (€) *</span>
                <input name="prime" inputmode="decimal" required value="<c:out value='${form.prime}'/>" placeholder="750,00">
                <c:if test="${not empty erreurs.prime}"><small class="field-error"><c:out value="${erreurs.prime}" /></small></c:if>
            </label>
            <label>
                <span>Date de début *</span>
                <input type="date" name="dateDebut" required value="<c:out value='${form.dateDebut}'/>">
                <c:if test="${not empty erreurs.dateDebut}"><small class="field-error"><c:out value="${erreurs.dateDebut}" /></small></c:if>
            </label>
            <label>
                <span>Date de fin *</span>
                <input type="date" name="dateFin" required value="<c:out value='${form.dateFin}'/>">
                <c:if test="${not empty erreurs.dateFin}"><small class="field-error"><c:out value="${erreurs.dateFin}" /></small></c:if>
            </label>
            <label class="form-field-wide">
                <span>Garanties</span>
                <input name="garanties" value="<c:out value='${form.garanties}'/>" placeholder="Responsabilité civile, Vol, Assistance">
                <small>Séparez les garanties par une virgule. Elles seront reliées à la P2 lors de l’intégration.</small>
            </label>
        </div>
        <div class="form-actions">
            <a class="secondary-button" href="${pageContext.request.contextPath}/contrats">Annuler</a>
            <button class="primary-button button-reset" type="submit">${modeFormulaire == 'modifier' ? 'Enregistrer' : 'Créer le contrat'}</button>
        </div>
    </form>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
