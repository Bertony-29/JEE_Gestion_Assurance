<%--
  Formulaire de création et de modification d'un type d'assurance, préparé par TypesAssuranceServlet.
  Attributs : typeId (null en création), formulaire (nom, description, prixBase, code : chaînes
  brutes ; garantiesCochees : Set de Long), erreurs (Map champ vers message), garanties (toutes les
  garanties : id, nom), et ceux du layout commun (pageTitle, activePage).
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:choose>
    <c:when test="${empty typeId}">
        <c:set var="formAction" value="${ctx}/admin/types-assurance/nouveau"/>
        <c:set var="cancelLink" value="${ctx}/admin/types-assurance"/>
    </c:when>
    <c:otherwise>
        <c:set var="formAction" value="${ctx}/admin/types-assurance/modifier?id=${typeId}"/>
        <c:set var="cancelLink" value="${ctx}/admin/types-assurance/detail?id=${typeId}"/>
    </c:otherwise>
</c:choose>

<section class="contract-page contract-form-page">
    <a class="retour" href="${ctx}/admin/types-assurance">Retour à la liste des types d'assurance</a>
    <div class="contract-heading">
        <div>
            <p class="eyebrow">TYPE D'ASSURANCE</p>
            <h1>${empty typeId ? 'Nouveau type d\'assurance' : 'Modifier le type d\'assurance'}</h1>
        </div>
    </div>

    <c:if test="${not empty erreurs['id']}">
        <p class="alert alert-error"><c:out value="${erreurs['id']}"/></p>
    </c:if>

    <form class="contract-panel contract-form" method="post" action="${formAction}">
        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
        <c:if test="${not empty typeId}">
            <input type="hidden" name="id" value="<c:out value='${typeId}'/>">
        </c:if>
        <div class="form-grid">
            <label>
                <span>Nom *</span>
                <input type="text" name="nom" maxlength="100" required value="<c:out value='${formulaire.nom}'/>">
                <c:if test="${not empty erreurs.nom}"><small class="field-error"><c:out value="${erreurs.nom}"/></small></c:if>
            </label>
            <label>
                <span>Prix de base</span>
                <input type="text" name="prixBase" inputmode="decimal" value="<c:out value='${formulaire.prixBase}'/>">
                <small>En euros, ex : 450,00</small>
                <c:if test="${not empty erreurs.prixBase}"><small class="field-error"><c:out value="${erreurs.prixBase}"/></small></c:if>
            </label>
            <label>
                <span>Code</span>
                <input type="text" name="code" maxlength="30" value="<c:out value='${formulaire.code}'/>">
                <small>Facultatif, ex : AUTO ; choisit le calcul de prime</small>
                <c:if test="${not empty erreurs.code}"><small class="field-error"><c:out value="${erreurs.code}"/></small></c:if>
            </label>
            <label class="form-field-wide">
                <span>Description</span>
                <textarea name="description" rows="4" maxlength="2000" style="width:100%"><c:out value="${formulaire.description}"/></textarea>
                <c:if test="${not empty erreurs.description}"><small class="field-error"><c:out value="${erreurs.description}"/></small></c:if>
            </label>
        </div>

        <fieldset>
            <legend>Garanties disponibles</legend>
            <c:choose>
                <c:when test="${empty garanties}">
                    <p class="muted-text">Aucune garantie.</p>
                </c:when>
                <c:otherwise>
                    <c:forEach items="${garanties}" var="g">
                        <label>
                            <input type="checkbox" name="garanties" value="${g.id}" style="width:auto;min-height:0"
                                   ${formulaire.garantiesCochees.contains(g.id) ? 'checked' : ''}>
                            <span><c:out value="${g.nom}"/></span>
                        </label>
                    </c:forEach>
                </c:otherwise>
            </c:choose>
            <c:if test="${not empty erreurs.garanties}"><small class="field-error"><c:out value="${erreurs.garanties}"/></small></c:if>
        </fieldset>

        <div class="form-actions">
            <a class="secondary-button" href="${cancelLink}">Annuler</a>
            <button class="primary-button button-reset" type="submit">Enregistrer</button>
        </div>
    </form>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
