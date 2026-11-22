<%--
  Formulaire de déclaration d'un sinistre par le client (module P4), préparé par ClientSinistresServlet.
  Attributs : contrats (contrats actifs du client), types (liste de libellés), form (valeurs saisies),
  erreurs (Map champ vers message), maxPieces, aujourdhui (AAAA-MM-JJ), et ceux du layout commun.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ga" tagdir="/WEB-INF/tags" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<section class="contract-page contract-form-page">
    <a class="back-link" href="${ctx}/espace-client/sinistres">Retour à mes sinistres</a>
    <div class="contract-heading">
        <div>
            <p class="eyebrow">NOUVEAU SINISTRE</p>
            <h1>Déclarer un sinistre</h1>
            <p>Les informations sont vérifiées avant leur enregistrement.</p>
        </div>
    </div>

    <c:if test="${not empty erreurs.general}"><p class="alert alert-error"><c:out value="${erreurs.general}"/></p></c:if>
    <c:if test="${not empty erreurs.statut}"><p class="alert alert-error"><c:out value="${erreurs.statut}"/></p></c:if>

    <c:choose>
        <c:when test="${empty contrats}">
            <section class="contract-panel">
                <p class="muted-text">Vous n'avez aucun contrat actif : un sinistre ne peut être déclaré que sur un contrat actif.</p>
            </section>
        </c:when>
        <c:otherwise>
            <%-- Envoi multipart : le jeton CSRF est aussi dans l'adresse, pour qu'un fichier trop gros reçoive le message de taille et non une erreur 403. --%>
            <form class="contract-panel contract-form" method="post" enctype="multipart/form-data"
                  action="${ctx}/espace-client/sinistres/declarer?_csrf=<c:out value='${sessionScope.jetonCsrf}'/>">
                <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                <div class="form-grid">
                    <label>
                        <span>Contrat *</span>
                        <select name="contratId" required>
                            <option value="">Sélectionner</option>
                            <c:forEach var="ct" items="${contrats}">
                                <option value="<c:out value='${ct.id}'/>" ${form.contratId == ct.id.toString() ? 'selected' : ''}><c:out value="${ct.numero}"/> (du <ga:date valeur="${ct.dateDebut}"/> au <ga:date valeur="${ct.dateFin}"/>)</option>
                            </c:forEach>
                        </select>
                        <c:if test="${not empty erreurs.contratId}"><small class="field-error"><c:out value="${erreurs.contratId}"/></small></c:if>
                    </label>
                    <label>
                        <span>Date du sinistre *</span>
                        <input type="date" name="dateSinistre" required max="<c:out value='${aujourdhui}'/>" value="<c:out value='${form.dateSinistre}'/>">
                        <c:if test="${not empty erreurs.dateSinistre}"><small class="field-error"><c:out value="${erreurs.dateSinistre}"/></small></c:if>
                    </label>
                    <label>
                        <span>Type de sinistre *</span>
                        <select name="typeSinistre" required>
                            <option value="">Sélectionner</option>
                            <c:forEach var="t" items="${types}">
                                <option value="<c:out value='${t.key}'/>" ${form.typeSinistre == t.key ? 'selected' : ''}><c:out value="${t.value}"/></option>
                            </c:forEach>
                        </select>
                        <c:if test="${not empty erreurs.typeSinistre}"><small class="field-error"><c:out value="${erreurs.typeSinistre}"/></small></c:if>
                    </label>
                    <label>
                        <span>Montant estimé (€) *</span>
                        <input type="text" name="montantEstime" inputmode="decimal" required placeholder="350,00" value="<c:out value='${form.montantEstime}'/>">
                        <c:if test="${not empty erreurs.montantEstime}"><small class="field-error"><c:out value="${erreurs.montantEstime}"/></small></c:if>
                    </label>
                    <label class="form-field-wide">
                        <span>Description *</span>
                        <textarea name="description" rows="6" minlength="10" maxlength="2000" required><c:out value="${form.description}"/></textarea>
                        <small>10 à 2000 caractères.</small>
                        <c:if test="${not empty erreurs.description}"><small class="field-error"><c:out value="${erreurs.description}"/></small></c:if>
                    </label>
                    <label class="form-field-wide">
                        <span>Pièces justificatives</span>
                        <input type="file" name="pieces" multiple accept=".pdf,.jpg,.jpeg,.png">
                        <small>PDF, JPEG ou PNG, 5 Mo au plus, <c:out value="${maxPieces}"/> pièces au plus.</small>
                        <c:if test="${not empty erreurs.pieces}"><small class="field-error"><c:out value="${erreurs.pieces}"/></small></c:if>
                    </label>
                </div>
                <div class="form-actions">
                    <a class="secondary-button" href="${ctx}/espace-client/sinistres">Annuler</a>
                    <button class="primary-button button-reset" type="submit">Déclarer le sinistre</button>
                </div>
            </form>
        </c:otherwise>
    </c:choose>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
