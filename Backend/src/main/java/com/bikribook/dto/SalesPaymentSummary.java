package com.bikribook.dto;

import java.math.BigDecimal;

public record SalesPaymentSummary(
        BigDecimal cashSales,
        BigDecimal onlineSales,
        BigDecimal combinedSales,
        BigDecimal unclassifiedSales) {}
