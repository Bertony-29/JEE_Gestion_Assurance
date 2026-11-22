<%--
  Création d'un utilisateur (administrateur). Adresse : GET et POST /admin/utilisateurs/nouveau.
  Attributs : saisie, erreurs (Map champ vers message), roles, roleId (Long, rôle choisi), pageTitle, activePage.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="contract-page contract-form-page">
    <a class="retour" href="${pageContext.request.contextPath}/admin/utilisateurs">Retour à la liste des utilisateurs</a>
    <div class="contract-heading">
        <div>
            <p class="eyebrow">ADMINISTRATION</p>
            <h1>Nouvel utilisateur</h1>
        </div>
    </div>

    <c:if test="${not empty erreurs}"><p class="alert alert-error">Le formulaire contient des erreurs.</p></c:if>

    <form class="contract-panel contract-form" method="post" action="${pageContext.request.contextPath}/admin/utilisateurs/nouveau">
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
            <label>
                <span>Rôle *</span>
                <select name="roleId" required>
                    <option value="">Choisir</option>
                    <c:forEach var="r" items="${roles}">
                        <option value="<c:out value='${r.id}'/>" ${r.id == roleId ? 'selected' : ''}><c:out value="${r.libelle}"/></option>
                    </c:forEach>
                </select>
                <c:if test="${not empty erreurs.roleId}"><small class="field-error"><c:out value="${erreurs.roleId}"/></small></c:if>
            </label>
        </div>
        <div class="form-actions">
            <a class="table-link" href="${pageContext.request.contextPath}/admin/utilisateurs">Annuler</a>
            <button class="primary-button button-reset" type="submit">Créer l'utilisateur</button>
        </div>
    </form>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
