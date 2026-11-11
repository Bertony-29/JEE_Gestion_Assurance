package j2e_assurance.config;
import j2e_assurance.util.JPAUtil;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.annotation.WebListener;

@WebListener
public class JpaLifeCycleListener implements ServletContextListener{

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        JPAUtil.getEntityManagerFactory();
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        JPAUtil.fermerEntityManagerFactory();
    }
}
