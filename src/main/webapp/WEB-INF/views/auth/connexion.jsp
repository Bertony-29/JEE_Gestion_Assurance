<%--
  Connexion. Adresse : GET et POST /connexion.
  Attributs : email (adresse saisie, réaffichée), erreur (message unique), pageTitle, activePage.
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="acces">
    <div class="acces-puits">
        <div class="carte acces-carte">
            <header>
                <span class="acces-sceau" aria-hidden="true">GA</span>
                <p class="surtitre">ESPACE PERSONNEL</p>
                <h1>Connexion</h1>
                <p class="texte-doux">Saisissez votre adresse e-mail et votre mot de passe.</p>
            </header>

            <c:if test="${not empty erreur}"><p class="alerte alerte-erreur" role="alert"><c:out value="${erreur}"/></p></c:if>

            <form method="post" action="${pageContext.request.contextPath}/connexion">
                <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                <div class="champ">
                    <label class="champ-libelle" for="email">Adresse e-mail *</label>
                    <input id="email" type="email" name="email" maxlength="150" required autocomplete="username"
                           value="<c:out value='${email}'/>">
                </div>
                <div class="champ">
                    <label class="champ-libelle" for="motDePasse">Mot de passe *</label>
                    <input id="motDePasse" type="password" name="motDePasse" autocomplete="current-password" required>
                </div>
                <button class="bouton bouton-principal bouton-grand bouton-bloc" type="submit">Se connecter</button>
            </form>
        </div>
        <p class="acces-pied">Pas encore de compte ? <a href="${pageContext.request.contextPath}/inscription">Créer un compte</a></p>
    </div>
</section>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
