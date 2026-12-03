package cl.duoc.gaselvolcan.services;

import cl.duoc.gaselvolcan.dto.ApiModels;
import cl.duoc.gaselvolcan.model.UserAccount;
import cl.duoc.gaselvolcan.repository.RefreshSessionRepository;
import cl.duoc.gaselvolcan.repository.UserRepository;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserAdminService {
    private final UserRepository users;
    private final RefreshSessionRepository sessions;
    private final PasswordEncoder passwords;
    public UserAdminService(UserRepository users, RefreshSessionRepository sessions, PasswordEncoder passwords) {
        this.users = users; this.sessions = sessions; this.passwords = passwords;
    }
    @Transactional(readOnly = true)
    public List<ApiModels.UserView> all() {
        return users.findAll().stream().map(ApiModels.UserView::from).toList();
    }
    @Transactional(readOnly = true)
    public List<ApiModels.UserView> drivers() {
        return users.findByRoleAndEnabledTrue(UserAccount.Role.ROLE_REPARTIDOR).stream()
            .map(ApiModels.UserView::from).toList();
    }
    @Transactional
    public ApiModels.UserView create(ApiModels.AdminCreateUser input) {
        String email = input.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) throw new ResponseStatusException(HttpStatus.CONFLICT, "Correo ya registrado");
        UserAccount user = new UserAccount(input.name().trim(), email,
            passwords.encode(input.password()), role(input.role()));
        return ApiModels.UserView.from(users.save(user));
    }
    @Transactional
    public ApiModels.UserView update(Long id, ApiModels.AdminUpdateUser input, String actorEmail) {
        UserAccount user = users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario inexistente"));
        if (user.email.equalsIgnoreCase(actorEmail) &&
            (Boolean.FALSE.equals(input.enabled()) || (input.role() != null && role(input.role()) != UserAccount.Role.ROLE_ADMIN)))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No puedes quitarte tu propio acceso de administrador");
        if (input.name() != null) {
            if (input.name().isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nombre obligatorio");
            user.name = input.name().trim();
        }
        if (input.email() != null) {
            String email = input.email().trim().toLowerCase(Locale.ROOT);
            if (email.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Correo obligatorio");
            if (!email.equalsIgnoreCase(user.email) && users.existsByEmailIgnoreCase(email))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Correo ya registrado");
            user.email = email;
        }
        if (input.password() != null && !input.password().isBlank()) user.passwordHash = passwords.encode(input.password());
        if (input.role() != null) user.role = role(input.role());
        if (input.enabled() != null) user.enabled = input.enabled();
        sessions.deleteByUserId(user.id);
        return ApiModels.UserView.from(user);
    }
    @Transactional
    public ApiModels.UserView deactivate(Long id, String actorEmail) {
        return update(id, new ApiModels.AdminUpdateUser(null, null, null, null, false), actorEmail);
    }
    private static UserAccount.Role role(String role) {
        try { return UserAccount.Role.valueOf("ROLE_" + role.trim().toUpperCase(Locale.ROOT).replace("ROLE_", "")); }
        catch (IllegalArgumentException | NullPointerException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rol no válido");
        }
    }
}
