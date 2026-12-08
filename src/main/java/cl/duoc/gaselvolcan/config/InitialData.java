package cl.duoc.gaselvolcan.config;

import cl.duoc.gaselvolcan.model.Category;
import cl.duoc.gaselvolcan.model.Product;
import cl.duoc.gaselvolcan.model.UserAccount;
import cl.duoc.gaselvolcan.repository.CategoryRepository;
import cl.duoc.gaselvolcan.repository.ProductRepository;
import cl.duoc.gaselvolcan.repository.UserRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class InitialData {
    private static final Logger log = LoggerFactory.getLogger(InitialData.class);

    @Bean
    ApplicationRunner seedData(CategoryRepository categories, ProductRepository products,
                               UserRepository users, PasswordEncoder encoder,
                               @Value("${app.admin-email}") String adminEmail,
                               @Value("${app.admin-password}") String adminPassword,
                               @Value("${app.seller-email}") String sellerEmail,
                               @Value("${app.seller-password}") String sellerPassword) {
        return args -> {
            seedCategories(categories);
            if (products.count() == 0) {
                Map<String, Category> byName = categories.findAll().stream()
                    .collect(Collectors.toMap(c -> c.name, Function.identity()));
                products.saveAll(List.of(
                    product("cilindro-5kg", "CIL-5", "Cilindro Gas 5 Kg", byName.get("Cilindros"), 6500, "5kg.png", "Compacto y liviano, ideal para campings y estufas pequeñas.", false),
                    product("cilindro-11kg", "CIL-11", "Cilindro Gas 11 Kg", byName.get("Cilindros"), 12000, "11kg.png", "Formato estándar para cocinas y agua caliente.", false),
                    product("cilindro-15kg", "CIL-15", "Cilindro Gas 15 Kg", byName.get("Cilindros"), 16000, "15kg.png", "Mayor rendimiento para consumo familiar.", true),
                    product("cilindro-45kg", "CIL-45", "Cilindro Gas 45 Kg", byName.get("Cilindros"), 45000, "45kg.png", "Formato industrial para comercios y empresas.", false),
                    product("manguera-1-5m", "MAN-15", "Manguera Gas 1.5 m", byName.get("Mangueras"), 3990, "1.5m.webp", "Manguera flexible para instalaciones domésticas.", true),
                    product("manguera-3m", "MAN-3", "Manguera Gas 3 m", byName.get("Mangueras"), 6990, "3m.webp", "Manguera para instalaciones que requieren mayor alcance.", false),
                    product("abrazadera", "ABR-01", "Abrazadera Metálica", byName.get("Mangueras"), 990, "abrazadera.webp", "Abrazadera metálica para conexiones.", false),
                    product("kit-conexion", "KIT-01", "Kit de Conexión Completo", byName.get("Mangueras"), 12990, "kit.jpeg", "Incluye regulador, manguera y abrazaderas.", false),
                    product("regulador-estandar", "REG-EST", "Regulador Estándar", byName.get("Reguladores"), 8990, "regulador-estandar.png", "Regulador de presión para uso doméstico.", true),
                    product("regulador-alta-presion", "REG-ALT", "Regulador Alta Presión", byName.get("Reguladores"), 18990, "regulador-alta-presion.png", "Regulador de alto flujo para instalaciones compatibles.", false),
                    product("regulador-dual", "REG-DUAL", "Regulador Dual (2 salidas)", byName.get("Reguladores"), 14990, "regulador-dual.png", "Regulador con dos salidas.", false),
                    product("porta-cilindro", "ACC-CAR", "Carro Porta Cilindro", byName.get("Accesorios"), 12990, "porta-cilindro.jpg", "Carro resistente para trasladar cilindros.", false),
                    product("tapa-protectora", "ACC-TAP", "Tapa Protectora", byName.get("Accesorios"), 1490, "tapa-protectora.webp", "Tapa de protección para la válvula.", false),
                    product("detector-fugas", "ACC-DET", "Detector de Fugas", byName.get("Accesorios"), 19990, "detector.jpg", "Detector de gas con alerta audible.", true)
                ));
            }
            operator(users, encoder, adminEmail, adminPassword, "11111111", "Administrador",
                "Gas El Volcán", UserAccount.Role.ROLE_ADMIN);
            operator(users, encoder, sellerEmail, sellerPassword, "22222222", "Vendedor",
                "Gas El Volcán", UserAccount.Role.ROLE_VENDEDOR);
        };
    }

    private static void seedCategories(CategoryRepository categories) {
        seedCategory(categories, "Cilindros", "cilindros");
        seedCategory(categories, "Mangueras", "mangueras");
        seedCategory(categories, "Reguladores", "reguladores");
        seedCategory(categories, "Accesorios", "accesorios");
    }

    private static void seedCategory(CategoryRepository categories, String name, String slug) {
        if (categories.findByName(name).isEmpty()) categories.save(new Category(name, slug));
    }

    private static Product product(String id, String code, String name, Category category, int price,
                                   String image, String description, boolean featured) {
        return new Product(id, code, name, category, money(price), 100, 10, image, description, featured);
    }

    private static BigDecimal money(int value) {
        return BigDecimal.valueOf(value).setScale(2);
    }

    private static void operator(UserRepository users, PasswordEncoder encoder, String email, String password,
                                 String run, String firstName, String lastName, UserAccount.Role role) {
        if (email == null || email.isBlank()) return;
        if (password == null || password.length() < 4 || password.length() > 10) {
            log.warn("No se creó el usuario {}: la contraseña debe tener entre 4 y 10 caracteres", email);
            return;
        }
        if (users.existsByEmailIgnoreCase(email)) return;
        if (users.existsByRun(run)) {
            log.warn("No se creó el usuario {}: el RUN {} ya está en uso", email, run);
            return;
        }
        users.save(new UserAccount(run, firstName, lastName, email.trim().toLowerCase(),
            encoder.encode(password), null, "Metropolitana", "Santiago", "Casa central", role));
    }
}
