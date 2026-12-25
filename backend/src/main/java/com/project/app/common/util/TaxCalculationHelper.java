package com.project.app.common.util;

import java.util.List;

/**
 * R-01 & R-02: Giá đã gồm thuế (税込), thuế tách ngược làm tròn xuống bằng chia nguyên.
 * tax_amount_8  = target_amount_8  * 8  / 108
 * tax_amount_10 = target_amount_10 * 10 / 110
 */
public final class TaxCalculationHelper {

    public static final int TAX_RATE_8 = 8;
    public static final int TAX_RATE_10 = 10;

    private TaxCalculationHelper() {
    }

    public static int resolveTaxRate(String diningType, boolean isAlcohol) {
        if (isAlcohol || "EAT_IN".equals(diningType)) {
            return TAX_RATE_10;
        }
        return TAX_RATE_8;
    }

    public static int calculateTax(int targetAmount, int taxRate) {
        if (targetAmount <= 0) {
            return 0;
        }
        return (targetAmount * taxRate) / (100 + taxRate);
    }

    public static TaxSummary calculateSummary(List<TaxableLine> lines) {
        int target8 = 0;
        int target10 = 0;
        for (TaxableLine line : lines) {
            if (line.taxRate() == TAX_RATE_10) {
                target10 += line.subtotal();
            } else {
                target8 += line.subtotal();
            }
        }
        int tax8 = calculateTax(target8, TAX_RATE_8);
        int tax10 = calculateTax(target10, TAX_RATE_10);
        return new TaxSummary(target8, tax8, target10, tax10, target8 + target10);
    }

    public record TaxableLine(int subtotal, int taxRate) {
    }

    public record TaxSummary(
            int targetAmount8,
            int taxAmount8,
            int targetAmount10,
            int taxAmount10,
            int totalAmount
    ) {
    }
}
