package com.connectly.listener;

import com.connectly.util.DBConnection;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

/**
 * Ensures HikariCP connection pool is cleanly shut down when Tomcat stops or undeploys Connectly.
 */
@WebListener
public class AppLifecycleListener implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        sce.getServletContext().log("[Connectly] Application initialized (Jakarta EE 10 / Tomcat 10.1).");
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        sce.getServletContext().log("[Connectly] Shutting down HikariCP connection pool...");
        DBConnection.shutdown();
    }
}
