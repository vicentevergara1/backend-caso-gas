package cl.duoc.gaselvolcan.model;

public enum OrderStatus {
    PENDIENTE,
    EN_PREPARACION,
    ENVIADO,
    ASIGNADO,
    EN_CAMINO,
    ENTREGADO,
    CANCELADO;

    public boolean canTransitionTo(OrderStatus next) {
        if (next == this) return true;
        return switch (this) {
            case PENDIENTE -> next == EN_PREPARACION || next == CANCELADO;
            case EN_PREPARACION -> next == ENVIADO || next == CANCELADO;
            case ENVIADO -> next == ENTREGADO;
            case ASIGNADO, EN_CAMINO, ENTREGADO, CANCELADO -> false;
        };
    }
}
