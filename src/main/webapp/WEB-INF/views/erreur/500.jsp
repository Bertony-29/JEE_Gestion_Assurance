<%-- Page d'erreur 500, déclarée dans web.xml. --%>
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="ga" tagdir="/WEB-INF/tags" %>
<c:set var="pageTitle" value="Erreur interne" scope="request"/>
<%@ include file="/WEB-INF/jspf/header.jspf" %>
<ga:erreur code="500" titre="Erreur interne" message="Une erreur inattendue est survenue. Réessayez plus tard."/>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
