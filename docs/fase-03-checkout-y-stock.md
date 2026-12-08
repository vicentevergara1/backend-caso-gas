# Fase 3 — Checkout, stock y estados de pedido

Estado: completada. Fecha: 2026-12-05.

## Alcance

- B-06: precio, precio unitario y total con `BigDecimal` (`DECIMAL(12,2)`).
- B-10: `PATCH /api/v1/orders/{id}/status` para `ADMIN` y `VENDEDOR`.
- B-18: validación de `OrderRequest` en el borde.
- B-23: eliminación del N+1 de `items` en los listados de pedidos.

## Dinero

- `Product.price`, `OrderLine.unitPrice` y `OrderEntity.total` son
  `BigDecimal` con precisión 12 y escala 2.
- El request no envía precios: el backend toma el precio actual del producto y
  calcula `total = Σ(precio × cantidad)`.
- El total se normaliza a dos decimales antes de persistir.
- La API devuelve números JSON, no cadenas ni `BigInteger`.

## Estados

Valores admitidos: `PENDIENTE`, `EN_PREPARACION`, `ENVIADO`, `ENTREGADO`,
`CANCELADO`.

| Estado actual | Transiciones permitidas |
| --- | --- |
| `PENDIENTE` | `EN_PREPARACION`, `CANCELADO` |
| `EN_PREPARACION` | `ENVIADO`, `CANCELADO` |
| `ENVIADO` | `ENTREGADO` |
| `ENTREGADO` | ninguna |
| `CANCELADO` | ninguna |

- Repetir el mismo estado responde `200` (idempotente).
- Una transición inválida responde `409` con un mensaje que indica el par de
  estados.
- Un cliente autenticado no puede cambiar estados (`403`).
- Cancelar un pedido repone el stock descontado, una sola vez, con bloqueo
  de las líneas del pedido y de los productos.

## Validaciones de `OrderRequest`

- `items`: requerido, al menos uno, máximo 50; cada ítem con `id` y `qty` entre
  1 y 50; `items:[null]` responde `400`.
- `name`: máximo 100.
- `phone`: 8 a 20 caracteres, admite `+`, espacios, paréntesis y guiones.
- `email`: máximo 100 y dominios permitidos.
- `address`: máximo 300.
- `commune`: máximo 100.
- `paymentMethod`: `card`, `transfer` o `cash`.
- Los máximos coinciden con las columnas de `boleta` para que un dato inválido
  no llegue a la base de datos.

## N+1

- `OrderRepository.findAllByOrderByCreatedAtDesc()`,
  `findByUserIdOrderByCreatedAtDesc()` y `findById()` usan `@EntityGraph` para
  cargar `items` en la misma consulta.
- `OrderEntity.items` además usa `@BatchSize(50)` como defensa.
- **Paginación:** no se implementó porque el contrato v2 define los listados
  como arreglos sin paginación. Queda como cambio de contrato futuro.

## Archivos principales

- `src/main/java/cl/duoc/gaselvolcan/model/OrderEntity.java`
- `src/main/java/cl/duoc/gaselvolcan/model/OrderLine.java`
- `src/main/java/cl/duoc/gaselvolcan/model/OrderStatus.java`
- `src/main/java/cl/duoc/gaselvolcan/services/OrderService.java`
- `src/main/java/cl/duoc/gaselvolcan/controller/OrderController.java`
- `src/main/java/cl/duoc/gaselvolcan/repository/OrderRepository.java`

## Pruebas

- `OrderIntegrationTest`: total decimal, descuento de stock, consulta
  `/orders/mine`, transición válida, transición inválida, `403` de cliente,
  stock insuficiente, estado desconocido y producto inexistente.
- `ErrorHandlingIntegrationTest`: `items:[null]` y `address` de 301 caracteres.

## Evidencia

```text
mvn -B -Dtest=OrderIntegrationTest test
Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
```
