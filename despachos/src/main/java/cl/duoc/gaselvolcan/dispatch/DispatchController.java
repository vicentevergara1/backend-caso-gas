package cl.duoc.gaselvolcan.dispatch;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/deliveries")
@SecurityRequirement(name = "bearerAuth")
public class DispatchController {
    private final DispatchService dispatch;
    public DispatchController(DispatchService dispatch) { this.dispatch = dispatch; }
    @PostMapping("/assign") @ResponseStatus(HttpStatus.CREATED)
    public DispatchModels.DeliveryView assign(@Valid @RequestBody DispatchModels.Assignment body,
            @RequestHeader("Authorization") String bearer) {
        dispatch.requireActiveAccount(token(bearer));
        return dispatch.assign(body, token(bearer));
    }
    @GetMapping public List<DispatchModels.DeliveryView> all(@RequestHeader("Authorization") String bearer) {
        dispatch.requireActiveAccount(token(bearer));
        return dispatch.all();
    }
    @GetMapping("/mine") public List<DispatchModels.DeliveryView> mine(@AuthenticationPrincipal Jwt jwt,
                                                            @RequestHeader("Authorization") String bearer) {
        dispatch.requireActiveAccount(token(bearer));
        return dispatch.mine(jwt.getSubject());
    }
    @PatchMapping("/{id}/status")
    public DispatchModels.DeliveryView status(@PathVariable Long id, @Valid @RequestBody DispatchModels.Status body,
            @AuthenticationPrincipal Jwt jwt, @RequestHeader("Authorization") String bearer) {
        dispatch.requireActiveAccount(token(bearer));
        return dispatch.changeStatus(id, body, jwt.getSubject(), token(bearer),
            jwt.getClaimAsStringList("roles").stream().anyMatch(r -> r.equals("ROLE_ADMIN") || r.equals("ROLE_OPERADORA")));
    }
    @PatchMapping("/{id}/location")
    public DispatchModels.DeliveryView location(@PathVariable Long id, @Valid @RequestBody DispatchModels.Location body,
            @AuthenticationPrincipal Jwt jwt, @RequestHeader("Authorization") String bearer) {
        dispatch.requireActiveAccount(token(bearer));
        return dispatch.updateLocation(id, body, jwt.getSubject());
    }
    @GetMapping("/order/{orderId}")
    public DispatchModels.DeliveryView track(@PathVariable Long orderId, @AuthenticationPrincipal Jwt jwt,
            @RequestHeader("Authorization") String bearer) {
        dispatch.requireActiveAccount(token(bearer));
        return dispatch.tracking(orderId, jwt.getSubject(), jwt.getClaimAsStringList("roles"), token(bearer));
    }
    private static String token(String bearer) {
        if (bearer == null || !bearer.startsWith("Bearer ")) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return bearer.substring(7);
    }
}
