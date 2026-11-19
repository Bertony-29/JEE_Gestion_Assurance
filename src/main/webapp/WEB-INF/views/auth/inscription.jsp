
<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<html>
<head>
    <title>j2e_assurance - Inscription</title>
</head>
<body>
    <form action = <%=request.getContextPath()+"/inscription"%> method="post">
        Nom: <input type="text" name="nom"/>
        Prenom: <input type="text" name="prenom"/>
        E-mail: <input type="text" name="email"/>
        Mot de passe: <input type="password" name="motDePasse"/>
        Téléphone: <input type="text" name="telephone"/>
        Adresse: <input type="text" name="adresse"/>

        <input type="submit" value="S'inscrire"/>
    </form>

    <%
        String erreurInfos = (String) request.getAttribute("erreurInfos");
        String erreurEmail = (String) request.getAttribute("erreurEmail");
        String erreurTechnique = (String) request.getAttribute("erreurTechnique");

        if (erreurInfos != null) {
            out.println("<p> "+ erreurInfos + "</p>");
        } else if (erreurEmail != null) {
            out.println("<p> "+ erreurEmail + "</p>");
        } else if (erreurTechnique != null) {
            out.println("<p> "+ erreurTechnique + "</p>");
        }
    %>

</body>
</html>
