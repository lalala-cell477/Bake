package com.project.app.common.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TaxCalculationHelperTest {

    @Test
    void takeOut_1470_shouldCalculate8PercentTax108() {
        var summary = TaxCalculationHelper.calculateSummary(List.of(
                new TaxCalculationHelper.TaxableLine(1470, 8)
        ));

        assertThat(summary.targetAmount8()).isEqualTo(1470);
        assertThat(summary.taxAmount8()).isEqualTo(108);
        assertThat(summary.targetAmount10()).isZero();
        assertThat(summary.taxAmount10()).isZero();
        assertThat(summary.totalAmount()).isEqualTo(1470);
    }

    @Test
    void eatIn_1470_shouldCalculate10PercentTax133() {
        var summary = TaxCalculationHelper.calculateSummary(List.of(
                new TaxCalculationHelper.TaxableLine(1470, 10)
        ));

        assertThat(summary.targetAmount8()).isZero();
        assertThat(summary.taxAmount8()).isZero();
        assertThat(summary.targetAmount10()).isEqualTo(1470);
        assertThat(summary.taxAmount10()).isEqualTo(133);
        assertThat(summary.totalAmount()).isEqualTo(1470);
    }

    @Test
    void takeOutWithAlcohol_1090And550_shouldSplit8And10PercentTax() {
        int breadRate = TaxCalculationHelper.resolveTaxRate("TAKE_OUT", false);
        int beerRate = TaxCalculationHelper.resolveTaxRate("TAKE_OUT", true);

        assertThat(breadRate).isEqualTo(8);
        assertThat(beerRate).isEqualTo(10);

        var summary = TaxCalculationHelper.calculateSummary(List.of(
                new TaxCalculationHelper.TaxableLine(1090, breadRate),
                new TaxCalculationHelper.TaxableLine(550, beerRate)
        ));

        assertThat(summary.targetAmount8()).isEqualTo(1090);
        assertThat(summary.taxAmount8()).isEqualTo(80);
        assertThat(summary.targetAmount10()).isEqualTo(550);
        assertThat(summary.taxAmount10()).isEqualTo(50);
        assertThat(summary.totalAmount()).isEqualTo(1640);
    }

    @Test
    void threeLinesOf120TakeOut_shouldCalculateTaxOnGroupTotal26Not24() {
        var summary = TaxCalculationHelper.calculateSummary(List.of(
                new TaxCalculationHelper.TaxableLine(120, 8),
                new TaxCalculationHelper.TaxableLine(120, 8),
                new TaxCalculationHelper.TaxableLine(120, 8)
        ));

        assertThat(summary.targetAmount8()).isEqualTo(360);
        assertThat(summary.taxAmount8()).isEqualTo(26);
        assertThat(summary.totalAmount()).isEqualTo(360);
    }
}
