package j2e_assurance.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.support.SessionFlashMapManager;

/**
 * Messages flash rangés en session, un seul à la fois : un nouveau message remplace le précédent, comme l'attribut
 * de session {@code flash} de la version J2EE.
 *
 * <p>Le gestionnaire de Spring garde une liste de messages, chacun destiné à une adresse, et la page qui en trouve
 * plusieurs affiche le plus ancien. Deux actions sur la même fiche sans affichage intermédiaire (changer un rôle deux
 * fois, par exemple) montreraient donc le premier message au lieu du dernier.</p>
 */
public class GestionnaireFlashUnique extends SessionFlashMapManager {

    @Override
    protected void updateFlashMaps(List<FlashMap> flashMaps, HttpServletRequest request,
                                   HttpServletResponse response) {
        List<FlashMap> retenus = flashMaps.size() <= 1 ? flashMaps
                : new CopyOnWriteArrayList<>(List.of(flashMaps.get(flashMaps.size() - 1)));
        super.updateFlashMaps(retenus, request, response);
    }
}
