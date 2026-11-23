package j2e_assurance.controller;

import j2e_assurance.persistence.BaseIndisponibleException;
import jakarta.persistence.PersistenceException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

/**
 * Base de données injoignable pendant le traitement d'une page : réponse 503 et page « Service indisponible »,
 * comme le filtre d'accès de la version J2EE.
 *
 * <p>Seules les erreurs d'accès aux données sont examinées ; une erreur qui n'a rien à voir avec la disponibilité de
 * la base est relancée telle quelle (page 500). Les 403 et 404 des contrôleurs ne passent jamais par ici.</p>
 */
@ControllerAdvice
public class ErreursAdvice {

    private static final Logger JOURNAL = LoggerFactory.getLogger(ErreursAdvice.class);

    /**
     * Traduit une base injoignable en 503.
     *
     * @param erreur   erreur levée par le contrôleur ou le service
     * @param request  requête en cours
     * @param response réponse en cours
     * @throws Exception l'erreur d'origine si la base n'est pas en cause
     */
    @ExceptionHandler({DataAccessException.class, PersistenceException.class, SQLException.class,
            CannotCreateTransactionException.class, BaseIndisponibleException.class})
    public void baseIndisponible(Exception erreur, HttpServletRequest request, HttpServletResponse response)
            throws Exception {
        BaseIndisponibleException indisponible = BaseIndisponibleException.trouverDans(erreur);
        if (indisponible == null) {
            throw erreur;
        }
        JOURNAL.error("Base de données indisponible pour {} : {}", request.getRequestURI(), indisponible.getMessage());
        repondre503(response);
    }

    private static void repondre503(HttpServletResponse response) throws IOException {
        if (!response.isCommitted()) {
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
    }
}
