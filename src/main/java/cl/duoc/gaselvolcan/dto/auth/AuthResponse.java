package cl.duoc.gaselvolcan.dto.auth;

import cl.duoc.gaselvolcan.dto.user.UserView;

public record AuthResponse(String accessToken, UserView user) {}
