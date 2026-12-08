package cl.duoc.gaselvolcan.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Verificaciones de arranque para despliegues endurecidos. En local
 * (app.security.strict=false) se permite MySQL sin contraseña y cookies HTTP;
 * en producción se exige configuración segura.
 */
@Component
public class StartupChecks implements ApplicationRunner {
    private final boolean strict;
    private final String dbUser;
    private final String dbPassword;
    private final boolean cookieSecure;

    public StartupChecks(@Value("${app.security.strict:false}") boolean strict,
                         @Value("${spring.datasource.username}") String dbUser,
                         @Value("${spring.datasource.password:}") String dbPassword,
                         @Value("${app.cookie-secure:false}") boolean cookieSecure) {
        this.strict = strict; this.dbUser = dbUser;
        this.dbPassword = dbPassword; this.cookieSecure = cookieSecure;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!strict) return;
        if (dbPassword == null || dbPassword.isBlank())
            throw new IllegalStateException("Producción exige DB_PASSWORD no vacío");
        if ("root".equalsIgnoreCase(dbUser))
            throw new IllegalStateException("Producción no debe usar el usuario root de MySQL");
        if (!cookieSecure)
            throw new IllegalStateException("Producción exige COOKIE_SECURE=true");
    }
}
