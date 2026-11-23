package j2e_assurance.support;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.context.ActiveProfiles;

/**
 * À poser sur une classe de test qui utilise la base PostgreSQL locale : la classe est ignorée sans
 * {@code ASSURANCE_TESTS_BASE_URL}, refusée si l'adresse n'est pas locale ({@link BaseLocaleRequise}), et le profil
 * {@code test} est actif ({@code application-test.properties} : base de test, {@code ddl-auto=validate}, tâche de
 * retards coupée).
 */
@Documented
@Inherited
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@ExtendWith(BaseLocaleRequise.class)
@ActiveProfiles("test")
public @interface BaseLocale {
}
