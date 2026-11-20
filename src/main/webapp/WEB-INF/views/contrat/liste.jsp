<%--
  Liste des contrats avec recherche et filtres (module P3), préparée par ContratServlet.
  Attributs : contrats, q, statutChoisi, typeIdChoisi, clientIdChoisi, statuts, types, erreurs, peutEcrire.
  Sur téléphone, chaque ligne du tableau devient une carte (data-libelle donne le nom de chaque valeur).
  Les classes field-error et form-error restent sur les messages d'erreur : le parcours p3 les cherche.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="ga" tagdir="/WEB-INF/tags" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<fmt:setLocale value="fr_FR"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<div class="entete-page">
    <div>
        <p class="surtitre">GESTION DES CONTRATS</p>
        <h1>Contrats d'assurance</h1>
        <p class="chapo">Recherchez un contrat par numéro, client ou type, puis ouvrez sa fiche.</p>
    </div>
    <div class="entete-actions">
        <c:if test="${peutEcrire}">
            <a class="bouton bouton-principal" href="${ctx}/contrats/nouveau">Nouveau contrat</a>
        </c:if>
    </div>
</div>

<div class="pile-large">
    <c:if test="${not empty erreurs.global}">
        <p class="alerte alerte-erreur" role="alert"><c:out value="${erreurs.global}"/></p>
    </c:if>

    <div class="pile">
        <form class="carte carte-serree filtres" method="get" action="${ctx}/contrats">
            <div class="champ">
                <label class="champ-libelle" for="filtre-q">Recherche</label>
                <input id="filtre-q" type="text" name="q" value="<c:out value='${q}'/>" placeholder="Numéro, client, type">
                <c:if test="${not empty erreurs.q}"><p class="champ-erreur field-error"><c:out value="${erreurs.q}"/></p></c:if>
            </div>
            <div class="champ">
                <label class="champ-libelle" for="filtre-statut">Statut</label>
                <select id="filtre-statut" name="statut">
                    <option value="">Tous</option>
                    <c:forEach var="s" items="${statuts}">
                        <option value="<c:out value='${s}'/>" ${statutChoisi == s.name() ? 'selected' : ''}><c:out value="${s.libelle}"/></option>
                    </c:forEach>
                </select>
                <c:if test="${not empty erreurs.statut}"><p class="champ-erreur field-error"><c:out value="${erreurs.statut}"/></p></c:if>
            </div>
            <div class="champ">
                <label class="champ-libelle" for="filtre-type">Type d'assurance</label>
                <select id="filtre-type" name="typeId">
                    <option value="">Tous</option>
                    <c:forEach var="t" items="${types}">
                        <option value="${t.id}" ${typeIdChoisi == t.id ? 'selected' : ''}><c:out value="${t.nom}"/></option>
                    </c:forEach>
                </select>
                <c:if test="${not empty erreurs.typeId}"><p class="champ-erreur field-error"><c:out value="${erreurs.typeId}"/></p></c:if>
            </div>
            <c:if test="${not empty clientIdChoisi}">
                <input type="hidden" name="clientId" value="${clientIdChoisi}">
            </c:if>
            <button class="bouton" type="submit">Filtrer</button>
        </form>
        <c:if test="${not empty clientIdChoisi}">
            <p class="alerte">
                Contrats d'un seul client.
                <a href="${ctx}/contrats">Retirer le filtre client</a>
            </p>
        </c:if>
        <c:if test="${not empty erreurs.clientId}">
            <p class="alerte alerte-erreur form-error" role="alert"><c:out value="${erreurs.clientId}"/></p>
        </c:if>
    </div>

    <div class="tableau-cadre">
        <table class="tableau tableau-cartes tableau-titree">
            <thead>
            <tr>
                <th>Numéro</th>
                <th>Client</th>
                <th>Type</th>
                <th>Début</th>
                <th>Fin</th>
                <th class="num">Prime</th>
                <th>Statut</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="c" items="${contrats}">
                <tr>
                    <td class="fort" data-libelle="Numéro"><a href="${ctx}/contrats/${c.id}"><c:out value="${c.numero}"/></a></td>
                    <td data-libelle="Client"><c:out value="${c.client.prenom} ${c.client.nom}"/></td>
                    <td data-libelle="Type"><c:out value="${c.typeAssurance.nom}"/></td>
                    <td data-libelle="Début"><time class="num" datetime="${c.dateDebut}"><ga:date valeur="${c.dateDebut}"/></time></td>
                    <td data-libelle="Fin"><time class="num" datetime="${c.dateFin}"><ga:date valeur="${c.dateFin}"/></time></td>
                    <td class="num" data-libelle="Prime"><fmt:formatNumber value="${c.prime}" pattern="#,##0.00 €"/></td>
                    <td data-libelle="Statut"><span class="pastille pastille-<c:out value='${c.statut}'/>"><c:out value="${c.statut.libelle}"/></span></td>
                </tr>
            </c:forEach>
            <c:if test="${empty contrats}">
                <tr>
                    <td colspan="7" class="tableau-vide">
                        <span class="vide-icone"><svg class="icone" aria-hidden="true"><use href="#i-contrats"/></svg></span>
                        Aucun contrat.
                    </td>
                </tr>
            </c:if>
            </tbody>
        </table>
    </div>
</div>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
