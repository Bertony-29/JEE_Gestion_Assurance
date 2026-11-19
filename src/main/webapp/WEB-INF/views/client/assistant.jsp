<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>

<section class="assistant-page">
    <div class="assistant-page-heading">
        <div>
            <p class="eyebrow">Assistant assurance</p>
            <h1>Comment puis-je vous aider ?</h1>
            <p>Posez une question sur vos contrats, garanties, sinistres ou paiements.</p>
        </div>
        <div class="assistant-heading-actions">
            <span class="demo-badge ${assistantIaActive ? 'ai-badge' : ''}">
                ${assistantIaActive ? 'IA connectée' : 'Mode démonstration'}
            </span>
            <c:if test="${not empty historique}">
                <form method="post" action="${pageContext.request.contextPath}/espace-client/assistant">
                    <input type="hidden" name="action" value="effacer">
                    <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
                    <button class="secondary-button" type="submit">Nouvelle conversation</button>
                </form>
            </c:if>
        </div>
    </div>

    <div class="chat-panel">
        <div class="chat-messages" aria-live="polite">
            <c:if test="${empty historique}">
                <div class="chat-empty-state">
                    <span class="assistant-symbol">GA</span>
                    <h2>Bienvenue dans votre assistant</h2>
                    <p>Choisissez une suggestion ou écrivez votre propre question.</p>
                </div>
            </c:if>

            <c:forEach var="message" items="${historique}">
                <article class="chat-message ${message.client ? 'chat-message-client' : 'chat-message-assistant'}">
                    <span class="message-author">${message.client ? 'Vous' : 'Assistant'}</span>
                    <p><c:out value="${message.contenu}" /></p>
                </article>
            </c:forEach>
        </div>

        <c:if test="${not empty erreurAssistant}">
            <p class="form-error" role="alert"><c:out value="${erreurAssistant}" /></p>
        </c:if>
        <c:if test="${not empty avertissementAssistant}">
            <p class="form-warning" role="status"><c:out value="${avertissementAssistant}" /></p>
        </c:if>

        <div class="question-suggestions">
            <form method="post" action="${pageContext.request.contextPath}/espace-client/assistant">
                <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
                <button name="question" value="Quels sont mes contrats actifs ?">Quels sont mes contrats actifs ?</button>
                <button name="question" value="Quelles garanties possède mon assurance automobile ?">Quelles garanties possède mon assurance automobile ?</button>
                <button name="question" value="Comment déclarer un sinistre ?">Comment déclarer un sinistre ?</button>
                <button name="question" value="Quels documents dois-je fournir pour mon sinistre ?">Quels documents dois-je fournir pour mon sinistre ?</button>
                <button name="question" value="Quelle est la différence entre deux garanties ?">Quelle est la différence entre deux garanties ?</button>
                <button name="question" value="Où en est mon dernier sinistre ?">Où en est mon dernier sinistre ?</button>
            </form>
        </div>

        <form id="assistant-question-form" class="chat-form" method="post"
              action="${pageContext.request.contextPath}/espace-client/assistant">
            <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
            <label for="question" class="visually-hidden">Votre question</label>
            <textarea id="question" name="question" rows="2" maxlength="${longueurMax}"
                      placeholder="Écrivez votre question..."><c:out value="${questionSaisie}"/></textarea>
            <button type="submit" data-loading-label="Réponse en cours…">Envoyer</button>
        </form>
        <p class="assistant-disclaimer">
            <c:choose>
                <c:when test="${assistantIaActive}">
                    Les réponses sont générées par une IA et peuvent contenir des erreurs. Vérifiez les informations importantes.
                </c:when>
                <c:otherwise>
                    Mode simulé : les réponses sont construites à partir de vos données.
                </c:otherwise>
            </c:choose>
        </p>
    </div>
</section>

<script src="${pageContext.request.contextPath}/assets/js/assistant.js" defer></script>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
