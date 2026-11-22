<%--
  Fiche d'un client (agent). Adresse : GET /agent/clients/fiche?id=...
  Attributs : client (nom, prenom, email, numero, adresse, dateInscription, actif, id), pageTitle, activePage.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ taglib prefix="ga" tagdir="/WEB-INF/tags" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="contract-page">
    <a class="retour" href="${pageContext.request.contextPath}/agent/clients">Retour à la liste des clients</a>
    <div class="contract-heading">
        <div>
            <p class="eyebrow">ESPACE AGENT</p>
            <h1>Fiche client</h1>
        </div>
        <div class="contract-heading-actions">
            <a class="primary-button" href="${pageContext.request.contextPath}/contrats?clientId=<c:out value='${client.id}'/>">Voir ses contrats</a>
        </div>
    </div>

    <section class="contract-panel">
        <dl class="detail-list">
            <div><dt>Nom</dt><dd><c:out value="${client.nom}"/></dd></div>
            <div><dt>Prénom</dt><dd><c:out value="${client.prenom}"/></dd></div>
            <div><dt>E-mail</dt><dd><c:out value="${client.email}"/></dd></div>
            <div><dt>Téléphone</dt><dd><c:out value="${client.numero}"/></dd></div>
            <div><dt>Adresse</dt><dd><c:out value="${client.adresse}"/></dd></div>
            <div><dt>Inscrit le</dt><dd><ga:date valeur="${client.dateInscription.toLocalDate()}"/></dd></div>
            <div><dt>État du compte</dt><dd><c:out value="${client.actif ? 'Actif' : 'Désactivé'}"/></dd></div>
        </dl>
    </section>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
