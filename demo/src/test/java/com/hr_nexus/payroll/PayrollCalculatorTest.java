package com.hr_nexus.payroll;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.YearMonth;

import org.junit.jupiter.api.Test;

class PayrollCalculatorTest {

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    @Test
    void lowerSalaryPaysNoIncomeTaxBecauseOfRebate() {
        PayrollCalculator.Result r =
                PayrollCalculator.calculate(bd("50000"), bd("30000"), 0, 22);

        assertEquals(bd("80000.00"), r.gross());
        assertEquals(bd("1800.00"), r.pf());            // 12% of basic, capped at 1,800
        assertEquals(bd("200.00"), r.professionalTax());
        assertEquals(bd("0.00"), r.incomeTax());
        assertEquals(bd("78000.00"), r.net());
    }

    @Test
    void absentDaysReduceSalaryProportionally() {
        PayrollCalculator.Result r =
                PayrollCalculator.calculate(bd("60000"), bd("0"), 2, 20);

        assertEquals(bd("6000.00"), r.lossOfPay());    // 60,000 / 20 x 2
    }

    @Test
    void higherSalaryIsTaxedBySlab() {
        PayrollCalculator.Result r =
                PayrollCalculator.calculate(bd("150000"), bd("50000"), 0, 22);

        assertEquals(bd("23907.00"), r.incomeTax());
        assertTrue(r.net().compareTo(r.gross()) < 0);
    }

    @Test
    void netPayIsNeverNegative() {
        PayrollCalculator.Result r =
                PayrollCalculator.calculate(bd("1000"), bd("0"), 30, 20);

        assertEquals(0, r.net().signum() >= 0 ? 0 : 1);
    }

    @Test
    void countsWeekdaysOnly() {
        assertEquals(22, PayrollCalculator.workingDaysIn(YearMonth.of(2026, 10)));
        assertEquals(20, PayrollCalculator.workingDaysIn(YearMonth.of(2026, 2)));
    }
}
