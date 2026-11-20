<%--
  Balise d'affichage d'une date au format français.

      <ga:date valeur="${contrat.dateDebut}"/>        donne  20/11/2026
      <ga:date valeur="${sinistre.dateDeclaration}"/> donne  20/11/2026 à 14:05

  Accepte un LocalDate (un jour) ou un LocalDateTime (un jour et une heure), ainsi que les anciens types
  java.sql.Date et java.sql.Timestamp que rend une requête SQL native ; n'affiche rien si la valeur est absente. Pour l'utiliser, déclarer en tête de la vue :
      taglib prefix="ga" tagdir="/WEB-INF/tags"
  Pourquoi cette balise : fmt:formatDate (JSTL) ne sait lire que l'ancien type java.util.Date, pas les
  dates java.time du modèle. Une date ne contient que des chiffres : rien à échapper.
--%>
<%@ tag body-content="empty" pageEncoding="UTF-8" trimDirectiveWhitespaces="true"
        import="java.time.LocalDate, java.time.LocalDateTime, java.time.format.DateTimeFormatter" %>
<%@ attribute name="valeur" required="false" rtexprvalue="true" type="java.lang.Object" %>
<%
    Object valeur = jspContext.getAttribute("valeur");
    if (valeur instanceof java.sql.Timestamp) {
        valeur = ((java.sql.Timestamp) valeur).toLocalDateTime();
    } else if (valeur instanceof java.sql.Date) {
        valeur = ((java.sql.Date) valeur).toLocalDate();
    }
    if (valeur instanceof LocalDateTime) {
        out.print(((LocalDateTime) valeur).format(DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm")));
    } else if (valeur instanceof LocalDate) {
        out.print(((LocalDate) valeur).format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
    }
%>
