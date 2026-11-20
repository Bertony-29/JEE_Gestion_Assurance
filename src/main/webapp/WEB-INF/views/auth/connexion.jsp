<%--
  Connexion. Adresse : GET et POST /connexion.
  Attributs : email (adresse saisie, réaffichée), erreur (message unique), pageTitle, activePage.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="contract-page contract-form-page">
    <div class="contract-heading">
        <div>
            <p class="eyebrow">ESPACE PERSONNEL</p>
            <h1>Connexion</h1>
            <p>Saisissez votre adresse e-mail et votre mot de passe.</p>
        </div>
    </div>

    <c:if test="${not empty erreur}"><p class="alert alert-error"><c:out value="${erreur}"/></p></c:if>

    <form class="contract-panel contract-form" method="post" action="${pageContext.request.contextPath}/connexion">
        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
        <div class="form-grid">
            <label>
                <span>Adresse e-mail *</span>
                <input type="email" name="email" maxlength="150" required value="<c:out value='${email}'/>">
            </label>
            <label>
                <span>Mot de passe *</span>
                <input type="password" name="motDePasse" autocomplete="current-password" required>
            </label>
        </div>
        <div class="form-actions">
            <a class="table-link" href="${pageContext.request.contextPath}/inscription">Créer un compte</a>
            <button class="primary-button button-reset" type="submit">Se connecter</button>
        </div>
    </form>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
