package cl.duoc.gaselvolcan.dto.order;

import java.math.BigDecimal;

public record OrderLineView(String productId, String productName,
                            BigDecimal unitPrice, int quantity) {}
