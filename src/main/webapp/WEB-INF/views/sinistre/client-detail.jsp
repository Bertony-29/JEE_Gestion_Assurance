<%--
  Détail d'un sinistre pour son client (module P4), préparé par ClientSinistresServlet.
  Attributs : sinistre, pieces, commentaires, peutAjouterPieces, maxPieces, erreurs (Map champ vers message),
  et ceux du layout commun.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ga" tagdir="/WEB-INF/tags" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<fmt:setLocale value="fr_FR"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<section class="contract-page">
    <a class="retour" href="${ctx}/espace-client/sinistres">Retour à mes sinistres</a>
    <div class="contract-heading">
        <div>
            <p class="eyebrow">SINISTRE</p>
            <h1>Sinistre <c:out value="${sinistre.numero}"/></h1>
        </div>
    </div>

    <c:if test="${not empty erreurs.general}"><p class="alert alert-error"><c:out value="${erreurs.general}"/></p></c:if>
    <c:if test="${not empty erreurs.statut}"><p class="alert alert-error"><c:out value="${erreurs.statut}"/></p></c:if>

    <section class="contract-panel">
        <dl class="detail-list">
            <div><dt>Numéro</dt><dd><c:out value="${sinistre.numero}"/></dd></div>
            <div><dt>Statut</dt><dd><span class="pastille pastille-<c:out value='${sinistre.statut}'/>"><c:out value="${sinistre.statut.libelle}"/></span></dd></div>
            <div><dt>Contrat</dt><dd><c:out value="${sinistre.contrat.numero}"/></dd></div>
            <div><dt>Date du sinistre</dt><dd><ga:date valeur="${sinistre.dateSinistre}"/></dd></div>
            <div><dt>Date de déclaration</dt><dd><ga:date valeur="${sinistre.dateDeclaration}"/></dd></div>
            <div><dt>Type</dt><dd><c:out value="${sinistre.typeSinistreLibelle}"/></dd></div>
            <div><dt>Description</dt><dd><c:out value="${sinistre.description}"/></dd></div>
            <div><dt>Montant estimé</dt><dd><fmt:formatNumber value="${sinistre.montantEstime}" pattern="#,##0.00 €"/></dd></div>
            <c:if test="${not empty sinistre.montantIndemnisation}">
                <div><dt>Montant d'indemnisation</dt><dd><fmt:formatNumber value="${sinistre.montantIndemnisation}" pattern="#,##0.00 €"/></dd></div>
            </c:if>
        </dl>
    </section>

    <section class="contract-panel">
        <h2>Pièces justificatives</h2>
        <c:choose>
            <c:when test="${empty pieces}">
                <p class="muted-text">Aucune pièce.</p>
            </c:when>
            <c:otherwise>
                <ul>
                    <c:forEach var="p" items="${pieces}">
                        <li>
                            <a class="table-link" href="${ctx}/espace-client/sinistres/pieces/<c:out value='${p.id}'/>"><c:out value="${p.nomFichier}"/></a>
                            (ajoutée le <ga:date valeur="${p.dateAjout}"/>)
                        </li>
                    </c:forEach>
                </ul>
            </c:otherwise>
        </c:choose>

        <c:if test="${peutAjouterPieces}">
            <%-- Envoi multipart : le jeton CSRF est aussi dans l'adresse, pour qu'un fichier trop gros reçoive le message de taille et non une erreur 403. --%>
            <form class="contract-form" method="post" enctype="multipart/form-data"
                  action="${ctx}/espace-client/sinistres/<c:out value='${sinistre.id}'/>/pieces?_csrf=<c:out value='${sessionScope.jetonCsrf}'/>">
                <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                <label>
                    <span>Ajouter des pièces</span>
                    <input type="file" name="pieces" multiple accept=".pdf,.jpg,.jpeg,.png">
                    <small>PDF, JPEG ou PNG, 5 Mo au plus, <c:out value="${maxPieces}"/> pièces au plus.</small>
                    <c:if test="${not empty erreurs.pieces}"><small class="field-error"><c:out value="${erreurs.pieces}"/></small></c:if>
                </label>
                <div class="form-actions">
                    <button class="secondary-button button-reset" type="submit">Envoyer</button>
                </div>
            </form>
        </c:if>
    </section>

    <section class="contract-panel">
        <h2>Commentaires</h2>
        <c:choose>
            <c:when test="${empty commentaires}">
                <p class="muted-text">Aucun commentaire.</p>
            </c:when>
            <c:otherwise>
                <ul>
                    <c:forEach var="cm" items="${commentaires}">
                        <li>
                            <strong><c:out value="${cm.auteur.prenom} ${cm.auteur.nom}"/></strong>
                            <span class="muted-text">le <ga:date valeur="${cm.dateCreation}"/></span><br>
                            <c:out value="${cm.contenu}"/>
                        </li>
                    </c:forEach>
                </ul>
            </c:otherwise>
        </c:choose>
    </section>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
