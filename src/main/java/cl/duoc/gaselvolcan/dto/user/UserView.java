package cl.duoc.gaselvolcan.dto.user;

import cl.duoc.gaselvolcan.model.UserAccount;

import java.time.LocalDate;

public record UserView(Long id, String run, String firstName, String lastName,
                       String email, LocalDate birthDate, String region,
                       String commune, String address, String role, boolean enabled) {
    public static UserView from(UserAccount user) {
        return new UserView(user.id, user.run, user.firstName, user.lastName, user.email,
            user.birthDate, user.region, user.commune, user.address,
            user.role.name().replace("ROLE_", ""), user.enabled);
    }
}
