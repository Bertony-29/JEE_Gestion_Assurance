<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="hero">
    <div>
        <p class="eyebrow">Espace client</p>
        <h1>Bonjour ${prenomClient},</h1>
        <p>Retrouvez ici l'essentiel de vos contrats, sinistres et paiements.</p>
    </div>
    <a class="primary-button" href="${pageContext.request.contextPath}/espace-client/assistant">Poser une question</a>
</section>

<section class="summary-grid" aria-label="Résumé du compte">
    <article class="summary-card" id="contrats">
        <span class="card-label">Contrats actifs</span>
        <strong>${nombreContratsActifs}</strong>
        <a href="#">Voir mes contrats <span aria-hidden="true">→</span></a>
    </article>
    <article class="summary-card" id="sinistres">
        <span class="card-label">Sinistres en cours</span>
        <strong>${nombreSinistresEnCours}</strong>
        <a href="#">Suivre mes sinistres <span aria-hidden="true">→</span></a>
    </article>
    <article class="summary-card" id="paiements">
        <span class="card-label">Prochaine échéance</span>
        <strong class="amount">${montantEcheance}</strong>
        <span>${prochaineEcheance}</span>
    </article>
</section>

<section class="content-grid">
    <article class="panel">
        <div class="panel-heading">
            <div>
                <p class="eyebrow">Actions rapides</p>
                <h2>Que souhaitez-vous faire ?</h2>
            </div>
        </div>
        <div class="quick-actions">
            <a href="#"><span class="action-icon">+</span><span><strong>Déclarer un sinistre</strong><small>Commencer une nouvelle déclaration</small></span></a>
            <a href="#"><span class="action-icon">C</span><span><strong>Consulter mes contrats</strong><small>Garanties, dates et documents</small></span></a>
            <a href="#"><span class="action-icon">P</span><span><strong>Voir mes paiements</strong><small>Échéances et historique</small></span></a>
        </div>
    </article>

    <article class="assistant-card" id="assistant">
        <p class="eyebrow">Assistant intelligent</p>
        <h2>Une question sur votre assurance ?</h2>
        <p>Testez l'assistant avec des questions sur vos contrats, sinistres et paiements.</p>
        <div class="assistant-preview" aria-label="Aperçu de l'assistant">
            <span>Exemple</span>
            <p>« Quelles garanties possède mon assurance automobile ? »</p>
        </div>
        <a class="assistant-button" href="${pageContext.request.contextPath}/espace-client/assistant">Ouvrir l'assistant</a>
    </article>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
