<%--
  Accueil de l'espace client, préparé par AccueilClientServlet.
  Attributs : contexte (ContexteClient), contratsActifs (List<ContratInfo>), derniersSinistres (List<SinistreInfo>).
  Composition : salutation, trois chiffres clés (la prochaine échéance en carte sombre), puis les listes
  (contrats, sinistres, paiements) à gauche et les actions rapides à droite sur grand écran.
  Chaque date est dans un <time datetime="2026-11-20"> : affichée en français, gardée au format machine.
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
        <p class="surtitre">Espace client</p>
        <h1>Bonjour <c:out value="${contexte.prenom}"/></h1>
        <p class="chapo">Retrouvez ici l'essentiel de vos contrats, sinistres et paiements.</p>
    </div>
    <div class="entete-actions">
        <a class="bouton bouton-principal" href="${ctx}/espace-client/assistant">
            <svg class="icone" aria-hidden="true"><use href="#i-assistant"/></svg>Poser une question</a>
    </div>
</div>

<div class="pile-large">
    <%-- Chiffres clés : la prochaine échéance (première de la liste, triée par date) passe en carte sombre. --%>
    <div class="grille-chiffres chiffres-accueil">
        <article class="carte carte-inverse chiffre">
            <p class="chiffre-libelle">Prochaine échéance</p>
            <c:choose>
                <c:when test="${empty contexte.prochainesEcheances}">
                    <p class="chiffre-valeur chiffre-valeur-texte">Aucune échéance à venir.</p>
                </c:when>
                <c:otherwise>
                    <c:set var="prochaine" value="${contexte.prochainesEcheances[0]}"/>
                    <p class="chiffre-valeur"><fmt:formatNumber value="${prochaine.montant}" pattern="#,##0.00"/>
                        <span class="chiffre-unite">€</span></p>
                    <p class="chiffre-note">
                        <time class="num" datetime="${prochaine.dateEcheance}"><ga:date valeur="${prochaine.dateEcheance}"/></time>
                        · <c:out value="${prochaine.numeroContrat}"/>
                    </p>
                </c:otherwise>
            </c:choose>
        </article>
        <article class="carte chiffre">
            <p class="chiffre-libelle">Nombre de contrats</p>
            <p class="chiffre-valeur"><c:out value="${contexte.nombreContrats}"/></p>
            <p class="chiffre-note">dont <strong class="num"><c:out value="${contratsActifs.size()}"/></strong> actif(s).</p>
        </article>
        <article class="carte chiffre">
            <p class="chiffre-libelle">Sinistres en cours</p>
            <p class="chiffre-valeur"><c:out value="${contexte.nombreSinistresEnCours}"/></p>
        </article>
    </div>

    <div class="tableau-bord">
        <div class="pile-large">
            <section id="contrats">
                <div class="section-titre">
                    <div>
                        <p class="surtitre">Contrats</p>
                        <h2>Mes contrats</h2>
                    </div>
                    <a href="${ctx}/espace-client/contrats">Voir mes contrats</a>
                </div>
                <c:choose>
                    <c:when test="${empty contratsActifs}">
                        <div class="carte vide vide-compact">
                            <span class="vide-icone"><svg class="icone" aria-hidden="true"><use href="#i-contrats"/></svg></span>
                            <p>Aucun contrat actif.</p>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="tableau-cadre">
                            <table class="tableau tableau-cartes">
                                <thead>
                                <tr>
                                    <th>Numéro</th>
                                    <th>Type</th>
                                    <th>Échéance</th>
                                    <th class="num">Prime</th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="contrat" items="${contratsActifs}">
                                    <tr>
                                        <td class="fort" data-libelle="Numéro"><c:out value="${contrat.numero}"/></td>
                                        <td data-libelle="Type"><c:out value="${contrat.typeAssurance}"/></td>
                                        <td data-libelle="Échéance"><time class="num" datetime="${contrat.dateFin}"><ga:date valeur="${contrat.dateFin}"/></time></td>
                                        <td class="num" data-libelle="Prime"><fmt:formatNumber value="${contrat.prime}" pattern="#,##0.00 €"/></td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>
            </section>

            <section id="sinistres">
                <div class="section-titre">
                    <div>
                        <p class="surtitre">Sinistres</p>
                        <h2>Mes derniers sinistres</h2>
                    </div>
                    <a href="${ctx}/espace-client/sinistres">Voir mes sinistres</a>
                </div>
                <c:choose>
                    <c:when test="${empty derniersSinistres}">
                        <div class="carte vide vide-compact">
                            <span class="vide-icone"><svg class="icone" aria-hidden="true"><use href="#i-sinistres"/></svg></span>
                            <p>Aucun sinistre déclaré.</p>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="tableau-cadre">
                            <table class="tableau tableau-cartes tableau-titree">
                                <thead>
                                <tr>
                                    <th>Numéro</th>
                                    <th>Contrat</th>
                                    <th>Type</th>
                                    <th>Date</th>
                                    <th>Statut</th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="sinistre" items="${derniersSinistres}">
                                    <tr>
                                        <td class="fort" data-libelle="Numéro"><c:out value="${sinistre.numero}"/></td>
                                        <td data-libelle="Contrat"><c:out value="${sinistre.numeroContrat}"/></td>
                                        <td data-libelle="Type"><c:out value="${sinistre.typeSinistre}"/></td>
                                        <td data-libelle="Date"><time class="num" datetime="${sinistre.dateSinistre}"><ga:date valeur="${sinistre.dateSinistre}"/></time></td>
                                        <td data-libelle="Statut"><span class="pastille pastille-<c:out value='${sinistre.statut}'/>"><c:out value="${sinistre.statutLibelle}"/></span></td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>
            </section>

            <section id="paiements">
                <div class="section-titre">
                    <div>
                        <p class="surtitre">Paiements</p>
                        <h2>Prochaines échéances</h2>
                    </div>
                    <a href="${ctx}/espace-client/paiements">Voir mes paiements</a>
                </div>
                <c:choose>
                    <c:when test="${empty contexte.prochainesEcheances}">
                        <div class="carte vide vide-compact">
                            <span class="vide-icone"><svg class="icone" aria-hidden="true"><use href="#i-paiements"/></svg></span>
                            <p>Aucune échéance à venir.</p>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="tableau-cadre">
                            <table class="tableau tableau-cartes tableau-lignes">
                                <thead>
                                <tr>
                                    <th>Date</th>
                                    <th class="num">Montant</th>
                                    <th>Contrat</th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="echeance" items="${contexte.prochainesEcheances}">
                                    <tr>
                                        <td data-libelle="Date"><time class="num" datetime="${echeance.dateEcheance}"><ga:date valeur="${echeance.dateEcheance}"/></time></td>
                                        <td class="num" data-libelle="Montant"><fmt:formatNumber value="${echeance.montant}" pattern="#,##0.00 €"/></td>
                                        <td data-libelle="Contrat"><c:out value="${echeance.numeroContrat}"/></td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>

                <c:choose>
                    <c:when test="${empty contexte.retards}">
                        <p class="section-note texte-doux texte-petit">Aucun paiement en retard.</p>
                    </c:when>
                    <c:otherwise>
                        <h3 class="section-sous-titre">Paiements en retard</h3>
                        <div class="tableau-cadre">
                            <table class="tableau tableau-cartes tableau-lignes">
                                <thead>
                                <tr>
                                    <th>Date</th>
                                    <th class="num">Montant</th>
                                    <th>Contrat</th>
                                </tr>
                                </thead>
                                <tbody>
                                <c:forEach var="retard" items="${contexte.retards}">
                                    <tr>
                                        <td data-libelle="Date"><time class="num" datetime="${retard.dateEcheance}"><ga:date valeur="${retard.dateEcheance}"/></time></td>
                                        <td class="num" data-libelle="Montant"><fmt:formatNumber value="${retard.montant}" pattern="#,##0.00 €"/></td>
                                        <td data-libelle="Contrat"><c:out value="${retard.numeroContrat}"/></td>
                                    </tr>
                                </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>
            </section>
        </div>

        <%-- Colonne latérale : actions rapides en tuiles cliquables (sous les listes sur téléphone). --%>
        <aside class="carte-creusee">
            <div class="carte-titre section-titre">
                <div>
                    <p class="surtitre">Liens rapides</p>
                    <h2>Que souhaitez-vous faire ?</h2>
                </div>
            </div>
            <a class="tuile tuile-action" href="${ctx}/espace-client/sinistres/declarer">
                <span class="tuile-action-icone"><svg class="icone" aria-hidden="true"><use href="#i-sinistres"/></svg></span>
                <span><strong>Déclarer un sinistre</strong></span>
            </a>
            <a class="tuile tuile-action" href="${ctx}/espace-client/assistant">
                <span class="tuile-action-icone"><svg class="icone" aria-hidden="true"><use href="#i-assistant"/></svg></span>
                <span><strong>Assistant</strong></span>
            </a>
            <a class="tuile tuile-action" href="${ctx}/profil">
                <span class="tuile-action-icone"><svg class="icone" aria-hidden="true"><use href="#i-profil"/></svg></span>
                <span><strong>Mon profil</strong></span>
            </a>
        </aside>
    </div>
</div>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
