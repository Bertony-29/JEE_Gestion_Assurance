<%--
  Profil de l'utilisateur connecté. Adresse : GET et POST /profil.
  Attributs : utilisateur (lecture seule : role.libelle, dateInscription, actif), saisie (valeurs saisies),
  erreurs (Map champ vers message), pageTitle, activePage.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ga" tagdir="/WEB-INF/tags" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="contract-page contract-form-page">
    <div class="contract-heading">
        <div>
            <p class="eyebrow">MON COMPTE</p>
            <h1>Mon profil</h1>
            <p>Consultez et modifiez vos informations personnelles.</p>
        </div>
        <div class="contract-heading-actions">
            <a class="secondary-button" href="${pageContext.request.contextPath}/profil/mot-de-passe">Changer mon mot de passe</a>
        </div>
    </div>

    <section class="contract-panel">
        <dl class="detail-list">
            <div><dt>Rôle</dt><dd><c:out value="${utilisateur.role.libelle}"/></dd></div>
            <div><dt>Inscrit le</dt><dd><ga:date valeur="${utilisateur.dateInscription.toLocalDate()}"/></dd></div>
            <div><dt>État du compte</dt><dd><c:out value="${utilisateur.actif ? 'Actif' : 'Désactivé'}"/></dd></div>
        </dl>
    </section>

    <c:if test="${not empty erreurs}"><p class="alert alert-error">Le formulaire contient des erreurs.</p></c:if>

    <form class="contract-panel contract-form" method="post" action="${pageContext.request.contextPath}/profil">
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
        </div>
        <div class="form-actions">
            <button class="primary-button button-reset" type="submit">Enregistrer</button>
        </div>
    </form>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
