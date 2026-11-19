
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<html>
<head>
    <title>Title</title>
</head>
<body>
    <% String nom = (String) request.getAttribute("nom");
        out.println("<p> Bienvenue, Agent "+ nom +"</p>");
    %>
</body>
</html>
