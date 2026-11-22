<%--
  Changement de mot de passe. Adresse : GET et POST /profil/mot-de-passe.
  Attributs : erreurs (Map : ancien, nouveau, confirmation), pageTitle, activePage.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="contract-page contract-form-page">
    <a class="retour" href="${pageContext.request.contextPath}/profil">Retour au profil</a>
    <div class="contract-heading">
        <div>
            <p class="eyebrow">SÉCURITÉ</p>
            <h1>Changer mon mot de passe</h1>
        </div>
    </div>

    <c:if test="${not empty erreurs}"><p class="alert alert-error">Le formulaire contient des erreurs.</p></c:if>

    <form class="contract-panel contract-form" method="post" action="${pageContext.request.contextPath}/profil/mot-de-passe">
        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
        <div class="form-grid">
            <label class="form-field-wide">
                <span>Mot de passe actuel *</span>
                <input type="password" name="ancien" autocomplete="current-password" required>
                <c:if test="${not empty erreurs.ancien}"><small class="field-error"><c:out value="${erreurs.ancien}"/></small></c:if>
            </label>
            <label>
                <span>Nouveau mot de passe *</span>
                <input type="password" name="nouveau" autocomplete="new-password" required minlength="8">
                <%@ include file="/WEB-INF/jspf/aide-mot-de-passe.jspf" %>
                <c:if test="${not empty erreurs.nouveau}"><small class="field-error"><c:out value="${erreurs.nouveau}"/></small></c:if>
            </label>
            <label>
                <span>Confirmation *</span>
                <input type="password" name="confirmation" autocomplete="new-password" required>
                <c:if test="${not empty erreurs.confirmation}"><small class="field-error"><c:out value="${erreurs.confirmation}"/></small></c:if>
            </label>
        </div>
        <div class="form-actions">
            <a class="table-link" href="${pageContext.request.contextPath}/profil">Annuler</a>
            <button class="primary-button button-reset" type="submit">Modifier le mot de passe</button>
        </div>
    </form>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
