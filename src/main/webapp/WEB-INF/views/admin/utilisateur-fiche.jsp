<%--
  Fiche d'un utilisateur (administrateur). Adresse : GET /admin/utilisateurs/fiche?id=...
  Formulaires : POST /admin/utilisateurs/modifier, /admin/utilisateurs/role, /admin/utilisateurs/etat.
  Attributs : utilisateur, saisie, erreurs (Map champ vers message), roles, soiMeme (booléen), pageTitle, activePage.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ga" tagdir="/WEB-INF/tags" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="contract-page">
    <a class="retour" href="${pageContext.request.contextPath}/admin/utilisateurs">Retour à la liste des utilisateurs</a>
    <div class="contract-heading">
        <div>
            <p class="eyebrow">ADMINISTRATION</p>
            <h1>Fiche utilisateur</h1>
        </div>
    </div>

    <section class="contract-panel">
        <dl class="detail-list">
            <div><dt>Rôle</dt><dd><c:out value="${utilisateur.role.libelle}"/></dd></div>
            <div><dt>État du compte</dt><dd><c:out value="${utilisateur.actif ? 'Actif' : 'Désactivé'}"/></dd></div>
            <div><dt>Inscrit le</dt><dd><ga:date valeur="${utilisateur.dateInscription.toLocalDate()}"/></dd></div>
        </dl>
    </section>

    <c:if test="${not empty erreurs}"><p class="alert alert-error">Le formulaire contient des erreurs.</p></c:if>

    <form class="contract-panel contract-form" method="post" action="${pageContext.request.contextPath}/admin/utilisateurs/modifier">
        <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
        <input type="hidden" name="id" value="<c:out value='${utilisateur.id}'/>">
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
            <button class="primary-button button-reset" type="submit">Enregistrer les informations</button>
        </div>
    </form>

    <c:if test="${not soiMeme}">
        <form class="contract-panel contract-form" method="post" action="${pageContext.request.contextPath}/admin/utilisateurs/role">
            <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
        <input type="hidden" name="id" value="<c:out value='${utilisateur.id}'/>">
            <div class="form-grid">
                <label>
                    <span>Rôle *</span>
                <select name="roleId" required>
                    <option value="">Choisir</option>
                    <c:forEach var="r" items="${roles}">
                        <option value="<c:out value='${r.id}'/>" ${r.id == utilisateur.role.id ? 'selected' : ''}><c:out value="${r.libelle}"/></option>
                    </c:forEach>
                </select>
                    <c:if test="${not empty erreurs.roleId}"><small class="field-error"><c:out value="${erreurs.roleId}"/></small></c:if>
                </label>
            </div>
        <div class="form-actions">
            <button class="primary-button button-reset" type="submit">Changer le rôle</button>
        </div>
        </form>

        <form class="contract-panel contract-form" method="post" action="${pageContext.request.contextPath}/admin/utilisateurs/etat">
            <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
        <input type="hidden" name="id" value="<c:out value='${utilisateur.id}'/>">
            <input type="hidden" name="actif" value="${utilisateur.actif ? 'false' : 'true'}">
            <div class="form-actions">
                <c:choose>
                    <c:when test="${utilisateur.actif}"><button class="danger-button" type="submit">Désactiver</button></c:when>
                    <c:otherwise><button class="primary-button button-reset" type="submit">Activer</button></c:otherwise>
                </c:choose>
            </div>
        </form>
    </c:if>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
