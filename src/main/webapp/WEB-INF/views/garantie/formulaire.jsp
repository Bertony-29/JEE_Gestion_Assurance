<%--
  Formulaire de création et de modification d'une garantie, préparé par GarantiesServlet.
  Attributs : garantieId (null en création), formulaire (nom, description : chaînes brutes),
  erreurs (Map champ vers message), et ceux du layout commun (pageTitle, activePage).
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:choose>
    <c:when test="${empty garantieId}">
        <c:set var="formAction" value="${ctx}/garanties/nouveau"/>
    </c:when>
    <c:otherwise>
        <c:set var="formAction" value="${ctx}/garanties/modifier?id=${garantieId}"/>
    </c:otherwise>
</c:choose>

<section class="contract-page contract-form-page">
    <a class="retour" href="${ctx}/garanties">Retour à la liste des garanties</a>
    <div class="contract-heading">
        <div>
            <p class="eyebrow">GARANTIE</p>
            <h1>${empty garantieId ? 'Nouvelle garantie' : 'Modifier la garantie'}</h1>
        </div>
    </div>

    <c:if test="${not empty erreurs['id']}">
        <p class="alert alert-error"><c:out value="${erreurs['id']}"/></p>
    </c:if>

    <form class="contract-panel contract-form" method="post" action="${formAction}">
        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
        <c:if test="${not empty garantieId}">
            <input type="hidden" name="id" value="<c:out value='${garantieId}'/>">
        </c:if>
        <div class="form-grid">
            <label class="form-field-wide">
                <span>Nom *</span>
                <input type="text" name="nom" maxlength="100" required value="<c:out value='${formulaire.nom}'/>">
                <c:if test="${not empty erreurs.nom}"><small class="field-error"><c:out value="${erreurs.nom}"/></small></c:if>
            </label>
            <label class="form-field-wide">
                <span>Description</span>
                <textarea name="description" rows="4" maxlength="2000" style="width:100%"><c:out value="${formulaire.description}"/></textarea>
                <c:if test="${not empty erreurs.description}"><small class="field-error"><c:out value="${erreurs.description}"/></small></c:if>
            </label>
        </div>

        <div class="form-actions">
            <a class="secondary-button" href="${ctx}/garanties">Annuler</a>
            <button class="primary-button button-reset" type="submit">Enregistrer</button>
        </div>
    </form>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
