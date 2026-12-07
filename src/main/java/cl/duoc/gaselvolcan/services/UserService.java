package cl.duoc.gaselvolcan.services;

import cl.duoc.gaselvolcan.dto.ApiModels;
import cl.duoc.gaselvolcan.model.UserAccount;
import cl.duoc.gaselvolcan.repository.OrderRepository;
import cl.duoc.gaselvolcan.repository.RefreshSessionRepository;
import cl.duoc.gaselvolcan.repository.UserRepository;

import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserService {
    private final UserRepository users;
    private final RefreshSessionRepository refreshSessions;
    private final OrderRepository orders;
    private final PasswordEncoder encoder;

    public UserService(UserRepository users, RefreshSessionRepository refreshSessions,
                       OrderRepository orders, PasswordEncoder encoder) {
        this.users = users; this.refreshSessions = refreshSessions;
        this.orders = orders; this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public List<ApiModels.UserView> all() {
        return users.findAll().stream().map(ApiModels.UserView::from).toList();
    }

    @Transactional
    public ApiModels.UserView create(ApiModels.AdminUserRequest request) {
        String email = request.email().trim().toLowerCase();
        String run = request.run().trim();
        if (users.existsByEmailIgnoreCase(email))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El correo ya está registrado");
        if (users.existsByRun(run))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El RUN ya está registrado");
        if (request.password() == null || request.password().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña es obligatoria");
        try {
            UserAccount user = users.saveAndFlush(new UserAccount(run, request.firstName().trim(),
                request.lastName().trim(), email, encoder.encode(request.password()),
                request.birthDate(), clean(request.region()), clean(request.commune()),
                clean(request.address()), role(request.role())));
            return ApiModels.UserView.from(user);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "El correo o RUN ya está registrado");
        }
    }

    @Transactional
    public ApiModels.UserView update(Long id, ApiModels.AdminUserRequest request) {
        UserAccount user = users.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario inexistente"));
        String email = request.email().trim().toLowerCase();
        String run = request.run().trim();
        if (!user.email.equalsIgnoreCase(email) && users.existsByEmailIgnoreCase(email))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El correo ya está registrado");
        if (!user.run.equals(run) && users.existsByRun(run))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El RUN ya está registrado");

        UserAccount.Role nextRole = role(request.role());
        if (user.role == UserAccount.Role.ROLE_ADMIN && nextRole != UserAccount.Role.ROLE_ADMIN
            && users.countByRole(UserAccount.Role.ROLE_ADMIN) <= 1)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "No se puede quitar el rol al último administrador");

        user.run = run;
        user.firstName = request.firstName().trim();
        user.lastName = request.lastName().trim();
        user.refreshName();
        user.email = email;
        user.birthDate = request.birthDate();
        user.region = clean(request.region());
        user.commune = clean(request.commune());
        user.address = clean(request.address());
        user.role = nextRole;
        if (request.password() != null && !request.password().isBlank())
            user.passwordHash = encoder.encode(request.password());
        try {
            return ApiModels.UserView.from(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "El correo o RUN ya está registrado");
        }
    }

    @Transactional
    public void delete(Long id, String currentEmail) {
        UserAccount user = users.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario inexistente"));
        if (user.email.equalsIgnoreCase(currentEmail))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "No puedes eliminar tu propia cuenta");
        if (user.role == UserAccount.Role.ROLE_ADMIN
            && users.countByRole(UserAccount.Role.ROLE_ADMIN) <= 1)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "No se puede eliminar al último administrador");
        if (orders.existsByUserId(id))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "El usuario tiene pedidos asociados");
        refreshSessions.deleteByUserId(id);
        users.delete(user);
    }

    public static UserAccount.Role role(String value) {
        return UserAccount.Role.valueOf("ROLE_" + value.trim().toUpperCase());
    }

    private static String clean(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
