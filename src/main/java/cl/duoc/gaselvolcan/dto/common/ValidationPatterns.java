package cl.duoc.gaselvolcan.dto.common;

/**
 * Patrones compartidos por los DTO de entrada. Se mantienen como constantes
 * de compilación para poder usarlos dentro de las anotaciones de validación.
 */
public final class ValidationPatterns {
    public static final String ALLOWED_EMAIL_DOMAINS =
        "(?i)^[A-Z0-9._%+-]+@(duoc\\.cl|profesor\\.duoc\\.cl|gmail\\.com)$";
    public static final String RUN_PATTERN = "^\\d{7,9}$";
    public static final String RUN_OPTIONAL_PATTERN = "^$|^\\d{7,9}$";
    public static final String IMAGE_PATTERN = "^[A-Za-z0-9._-]{1,100}\\.(png|jpe?g|webp|avif)$";
    public static final String ROLE_PATTERN = "^(ADMIN|VENDEDOR|CLIENTE|OPERADORA|REPARTIDOR)$";

    private ValidationPatterns() {}
}
