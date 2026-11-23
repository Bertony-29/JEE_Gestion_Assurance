<%--
  Détail d'un sinistre côté agent et admin (module P4), préparé par AgentSinistresServlet.
  Attributs : sinistre, pieces, commentaires, transitions (statuts visables), peutIndemniser, peutEcrire
  (faux pour l'admin, qui ne voit alors aucun formulaire), erreurs (Map champ vers message), et ceux du
  layout commun.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ga" tagdir="/WEB-INF/tags" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<fmt:setLocale value="fr_FR"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<section class="contract-page">
    <a class="retour" href="${ctx}/sinistres">Retour à la liste des sinistres</a>
    <div class="contract-heading">
        <div>
            <p class="eyebrow">SINISTRE</p>
            <h1>Sinistre <c:out value="${sinistre.numero}"/></h1>
        </div>
    </div>

    <c:if test="${not empty erreurs.general}"><p class="alert alert-error"><c:out value="${erreurs.general}"/></p></c:if>
    <c:if test="${not empty erreurs.statut and (not peutEcrire or empty transitions)}"><p class="alert alert-error"><c:out value="${erreurs.statut}"/></p></c:if>

    <section class="contract-panel">
        <dl class="detail-list">
            <div><dt>Numéro</dt><dd><c:out value="${sinistre.numero}"/></dd></div>
            <div><dt>Statut</dt><dd><span class="pastille pastille-<c:out value='${sinistre.statut}'/>"><c:out value="${sinistre.statut.libelle}"/></span></dd></div>
            <div><dt>Client</dt><dd><c:out value="${sinistre.contrat.client.prenom} ${sinistre.contrat.client.nom}"/> (<c:out value="${sinistre.contrat.client.email}"/>)</dd></div>
            <div><dt>Contrat</dt><dd><a class="table-link" href="${ctx}/sinistres?contratId=<c:out value='${sinistre.contrat.id}'/>"><c:out value="${sinistre.contrat.numero}"/></a></dd></div>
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
                            <a class="table-link" href="${ctx}/sinistres/pieces/<c:out value='${p.id}'/>"><c:out value="${p.nomFichier}"/></a>
                            (ajoutée le <ga:date valeur="${p.dateAjout}"/>)
                        </li>
                    </c:forEach>
                </ul>
            </c:otherwise>
        </c:choose>
    </section>

    <c:if test="${peutEcrire}">
        <c:if test="${not empty transitions}">
            <section class="contract-panel">
                <h2>Changer le statut</h2>
                <form class="contract-form" method="post" action="${ctx}/sinistres/<c:out value='${sinistre.id}'/>/statut">
                    <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                    <label>
                        <span>Nouveau statut *</span>
                        <select name="statut" required>
                            <c:forEach var="t" items="${transitions}">
                                <option value="<c:out value='${t.name()}'/>" ${t.name() == param.statut ? 'selected' : ''}><c:out value="${t.libelle}"/></option>
                            </c:forEach>
                        </select>
                        <c:if test="${not empty erreurs.statut}"><small class="field-error"><c:out value="${erreurs.statut}"/></small></c:if>
                    </label>
                    <label>
                        <span>Motif (obligatoire en cas de refus)</span>
                        <textarea name="motif" rows="3" maxlength="2000"><c:out value="${param.motif}"/></textarea>
                        <c:if test="${not empty erreurs.motif}"><small class="field-error"><c:out value="${erreurs.motif}"/></small></c:if>
                    </label>
                    <div class="form-actions">
                        <button class="primary-button button-reset" type="submit">Changer le statut</button>
                    </div>
                </form>
            </section>
        </c:if>

        <c:if test="${peutIndemniser}">
            <section class="contract-panel">
                <h2>Indemnisation</h2>
                <form class="contract-form" method="post" action="${ctx}/sinistres/<c:out value='${sinistre.id}'/>/indemnisation">
                    <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                    <label>
                        <span>Montant d'indemnisation (€) *</span>
                        <input type="text" name="montant" inputmode="decimal" required placeholder="350,00" value="<c:out value='${param.montant}'/>">
                        <c:if test="${not empty erreurs.montant}"><small class="field-error"><c:out value="${erreurs.montant}"/></small></c:if>
                    </label>
                    <div class="form-actions">
                        <button class="primary-button button-reset" type="submit">Indemniser</button>
                    </div>
                </form>
            </section>
        </c:if>
    </c:if>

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

        <c:if test="${peutEcrire}">
            <form class="contract-form" method="post" action="${ctx}/sinistres/<c:out value='${sinistre.id}'/>/commentaires">
                <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                <label>
                    <span>Ajouter un commentaire *</span>
                    <textarea name="contenu" rows="4" maxlength="2000" required><c:out value="${param.contenu}"/></textarea>
                    <c:if test="${not empty erreurs.contenu}"><small class="field-error"><c:out value="${erreurs.contenu}"/></small></c:if>
                </label>
                <div class="form-actions">
                    <button class="secondary-button button-reset" type="submit">Ajouter le commentaire</button>
                </div>
            </form>
        </c:if>
    </section>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
