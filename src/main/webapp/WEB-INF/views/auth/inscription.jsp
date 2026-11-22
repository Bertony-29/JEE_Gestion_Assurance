<%--
  Inscription d'un client. Adresse : GET et POST /inscription.
  Attributs : saisie (valeurs saisies, peut être null), erreurs (Map champ vers message), pageTitle, activePage.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="contract-page contract-form-page">
    <div class="contract-heading">
        <div>
            <p class="eyebrow">NOUVEAU COMPTE</p>
            <h1>Inscription</h1>
            <p>Renseignez vos informations pour créer votre espace client.</p>
        </div>
    </div>

    <c:if test="${not empty erreurs}"><p class="alert alert-error">Le formulaire contient des erreurs.</p></c:if>

    <form class="contract-panel contract-form" method="post" action="${pageContext.request.contextPath}/inscription">
        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
        <div class="form-grid">
            <label>
                <span>Nom *</span>
                <input name="nom" maxlength="100" required value="<c:out value='${saisie.nom}'/>">
                <c:if test="${not empty erreurs.nom}"><small class="field-error"><c:out value="${erreurs.nom}"/></small></c:if>
            </label>
            <label>
                <span>Prénom *</span>
                <input name="prenom" maxlength="100" required value="<c:out value='${saisie.prenom}'/>">
                <c:if test="${not empty erreurs.prenom}"><small class="field-error"><c:out value="${erreurs.prenom}"/></small></c:if>
            </label>
            <label>
                <span>Adresse e-mail *</span>
                <input type="email" name="email" maxlength="150" required value="<c:out value='${saisie.email}'/>">
                <c:if test="${not empty erreurs.email}"><small class="field-error"><c:out value="${erreurs.email}"/></small></c:if>
            </label>
            <label>
                <span>Téléphone</span>
                <input type="tel" name="telephone" maxlength="30" value="<c:out value='${saisie.telephone}'/>">
                <c:if test="${not empty erreurs.telephone}"><small class="field-error"><c:out value="${erreurs.telephone}"/></small></c:if>
            </label>
            <label class="form-field-wide">
                <span>Adresse</span>
                <input name="adresse" maxlength="255" value="<c:out value='${saisie.adresse}'/>">
                <c:if test="${not empty erreurs.adresse}"><small class="field-error"><c:out value="${erreurs.adresse}"/></small></c:if>
            </label>
            <label>
                <span>Mot de passe *</span>
                <input type="password" name="motDePasse" autocomplete="new-password" required minlength="8">
                <%@ include file="/WEB-INF/jspf/aide-mot-de-passe.jspf" %>
                <c:if test="${not empty erreurs.motDePasse}"><small class="field-error"><c:out value="${erreurs.motDePasse}"/></small></c:if>
            </label>
            <label>
                <span>Confirmation du mot de passe *</span>
                <input type="password" name="confirmation" autocomplete="new-password" required>
                <c:if test="${not empty erreurs.confirmation}"><small class="field-error"><c:out value="${erreurs.confirmation}"/></small></c:if>
            </label>
        </div>
        <div class="form-actions">
            <a class="table-link" href="${pageContext.request.contextPath}/connexion">J'ai déjà un compte</a>
            <button class="primary-button button-reset" type="submit">Créer mon compte</button>
        </div>
    </form>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
