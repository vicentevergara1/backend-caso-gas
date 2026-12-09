package cl.duoc.gaselvolcan.services;

import cl.duoc.gaselvolcan.dto.user.AdminUserRequest;
import cl.duoc.gaselvolcan.dto.user.UserView;
import cl.duoc.gaselvolcan.model.UserAccount;
import cl.duoc.gaselvolcan.repository.OrderRepository;
import cl.duoc.gaselvolcan.repository.RefreshSessionRepository;
import cl.duoc.gaselvolcan.repository.UserRepository;

import java.util.List;
import java.util.Locale;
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
    public List<UserView> all() {
        return users.findAll().stream().map(UserView::from).toList();
    }

    @Transactional
    public UserView create(AdminUserRequest request) {
        String email = request.email().trim().toLowerCase();
        String run = clean(request.run());
        if (users.existsByEmailIgnoreCase(email))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El correo ya está registrado");
        if (run != null && users.existsByRun(run))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El RUN ya está registrado");
        if (request.password() == null || request.password().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña es obligatoria");
        String lastName = request.lastName() == null ? "" : request.lastName().trim();
        try {
            UserAccount user = users.saveAndFlush(new UserAccount(run, request.firstName().trim(),
                lastName, email, encoder.encode(request.password()),
                request.birthDate(), clean(request.region()), clean(request.commune()),
                clean(request.address()), role(request.role())));
            return UserView.from(user);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "El correo o RUN ya está registrado");
        }
    }

    @Transactional
    public UserView update(Long id, AdminUserRequest request) {
        lockActiveAdministrators();
        UserAccount user = users.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario inexistente"));
        String email = request.email().trim().toLowerCase();
        String run = clean(request.run());
        if (!user.email.equalsIgnoreCase(email) && users.existsByEmailIgnoreCase(email))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El correo ya está registrado");
        if (!java.util.Objects.equals(user.run, run) && run != null && users.existsByRun(run))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El RUN ya está registrado");

        UserAccount.Role nextRole = role(request.role());
        boolean passwordChanged = request.password() != null && !request.password().isBlank();
        boolean revokeSessions = !user.email.equalsIgnoreCase(email)
            || user.role != nextRole
            || passwordChanged;
        if (nextRole != UserAccount.Role.ROLE_ADMIN)
            requireAnotherAdministrator(user);

        user.run = run;
        user.firstName = request.firstName().trim();
        user.lastName = request.lastName() == null ? "" : request.lastName().trim();
        user.refreshName();
        user.email = email;
        user.birthDate = request.birthDate();
        user.region = clean(request.region());
        user.commune = clean(request.commune());
        user.address = clean(request.address());
        user.role = nextRole;
        if (passwordChanged)
            user.passwordHash = encoder.encode(request.password());
        try {
            UserAccount saved = users.saveAndFlush(user);
            if (revokeSessions) refreshSessions.deleteByUserId(id);
            return UserView.from(saved);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "El correo o RUN ya está registrado");
        }
    }

    @Transactional(readOnly = true)
    public List<UserView> activeDrivers() {
        return users.findByRoleAndEnabledTrueOrderByNameAsc(UserAccount.Role.ROLE_REPARTIDOR)
            .stream().map(UserView::from).toList();
    }

    @Transactional
    public UserView changeEnabled(Long id, boolean enabled, String currentEmail) {
        lockActiveAdministrators();
        UserAccount user = users.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario inexistente"));
        if (user.enabled == enabled) return UserView.from(user);
        if (!enabled) {
            if (user.email.equalsIgnoreCase(currentEmail))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "No puedes desactivar tu propia cuenta");
            requireAnotherAdministrator(user);
            refreshSessions.deleteByUserId(id);
        }
        user.enabled = enabled;
        return UserView.from(user);
    }

    private void lockActiveAdministrators() {
        users.lockActiveUsersByRole(UserAccount.Role.ROLE_ADMIN);
    }

    private void requireAnotherAdministrator(UserAccount user) {
        if (user.enabled && user.role == UserAccount.Role.ROLE_ADMIN
            && users.countByRoleAndEnabledTrue(UserAccount.Role.ROLE_ADMIN) <= 1)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "No se puede desactivar, eliminar o cambiar el rol del último administrador activo");
    }

    @Transactional
    public void delete(Long id, String currentEmail) {
        lockActiveAdministrators();
        UserAccount user = users.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario inexistente"));
        if (user.email.equalsIgnoreCase(currentEmail))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "No puedes eliminar tu propia cuenta");
        requireAnotherAdministrator(user);
        if (orders.existsByUserId(id))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "El usuario tiene pedidos asociados");
        refreshSessions.deleteByUserId(id);
        users.delete(user);
    }

    public static UserAccount.Role role(String value) {
        return UserAccount.Role.valueOf("ROLE_" + value.trim().toUpperCase(Locale.ROOT));
    }

    private static String clean(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
