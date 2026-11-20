<%--
  Liste des garanties (agent et administrateur), préparée par GarantiesServlet.
  Attributs : garanties (List de Garantie : id, nom, description), et ceux du layout commun
  (pageTitle, activePage).
--%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<section class="contract-page">
    <div class="contract-heading">
        <div>
            <p class="eyebrow">CATALOGUE</p>
            <h1>Garanties</h1>
        </div>
        <div class="contract-heading-actions">
            <a class="primary-button" href="${ctx}/garanties/nouveau">Nouvelle garantie</a>
        </div>
    </div>

    <section class="contract-panel">
        <c:choose>
            <c:when test="${empty garanties}">
                <p class="muted-text">Aucune garantie.</p>
            </c:when>
            <c:otherwise>
                <div class="contract-table-wrapper">
                    <table class="contract-table">
                        <thead>
                            <tr>
                                <th>Nom</th>
                                <th>Description</th>
                                <th>Actions</th>
                            </tr>
                        </thead>
                        <tbody>
                            <c:forEach items="${garanties}" var="g">
                                <tr>
                                    <td><c:out value="${g.nom}"/></td>
                                    <td><c:out value="${g.description}"/></td>
                                    <td>
                                        <div class="contract-actions">
                                            <a class="table-link" href="${ctx}/garanties/modifier?id=${g.id}">Modifier</a>
                                            <form method="post" action="${ctx}/garanties/supprimer"
                                                  onsubmit="return confirm('Supprimer cette garantie ?')">
                                                <%@ include file="/WEB-INF/jspf/csrf.jspf" %>
                                                <input type="hidden" name="id" value="<c:out value='${g.id}'/>">
                                                <button class="danger-button" type="submit">Supprimer</button>
                                            </form>
                                        </div>
                                    </td>
                                </tr>
                            </c:forEach>
                        </tbody>
                    </table>
                </div>
            </c:otherwise>
        </c:choose>
    </section>
</section>

<%@ include file="/WEB-INF/jspf/footer.jspf" %>
