package com.hr_nexus.payroll;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.YearMonth;

/**
 * Monthly salary calculation used by the automated payroll run.
 *
 * Simplified and illustrative (India, new tax regime): it is meant to show
 * how automated payroll works, not to replace a statutory payroll engine.
 *
 *  - Loss of pay  = gross / working days x absent days
 *  - PF           = 12% of basic, capped at Rs 1,800 a month
 *  - Prof. tax    = Rs 200 a month when gross is Rs 25,000 or more
 *  - Income tax   = annual slabs after a Rs 75,000 standard deduction and
 *                   PF, Rs 12 lakh rebate, 4% cess, spread over 12 months
 */
public final class PayrollCalculator {

    private static final BigDecimal PF_RATE = new BigDecimal("0.12");
    private static final BigDecimal PF_CAP = new BigDecimal("1800");
    private static final BigDecimal PT_AMOUNT = new BigDecimal("200");
    private static final BigDecimal PT_THRESHOLD = new BigDecimal("25000");
    private static final BigDecimal STANDARD_DEDUCTION = new BigDecimal("75000");
    private static final BigDecimal REBATE_LIMIT = new BigDecimal("1200000");
    private static final BigDecimal CESS = new BigDecimal("0.04");

    // {upper limit of slab, rate}; the last slab has no upper limit
    private static final long[][] SLABS = {
            {400000, 0}, {800000, 5}, {1200000, 10},
            {1600000, 15}, {2000000, 20}, {2400000, 25}};
    private static final int TOP_RATE = 30;

    private PayrollCalculator() {
    }

    public record Result(
            BigDecimal basic,
            BigDecimal allowances,
            BigDecimal gross,
            BigDecimal lossOfPay,
            BigDecimal pf,
            BigDecimal professionalTax,
            BigDecimal incomeTax,
            BigDecimal totalDeductions,
            BigDecimal net) {
    }

    public static Result calculate(
            BigDecimal basic, BigDecimal allowances,
            int absentDays, int workingDays) {

        BigDecimal gross = basic.add(allowances);

        BigDecimal lop = BigDecimal.ZERO;
        if (workingDays > 0 && absentDays > 0) {
            int days = Math.min(absentDays, workingDays);
            lop = gross.multiply(BigDecimal.valueOf(days))
                    .divide(BigDecimal.valueOf(workingDays), 2, RoundingMode.HALF_UP);
        }

        BigDecimal pf = basic.multiply(PF_RATE).min(PF_CAP)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal pt = gross.compareTo(PT_THRESHOLD) >= 0
                ? PT_AMOUNT.setScale(2) : BigDecimal.ZERO.setScale(2);

        BigDecimal annualTaxable = gross.multiply(BigDecimal.valueOf(12))
                .subtract(STANDARD_DEDUCTION)
                .subtract(pf.multiply(BigDecimal.valueOf(12)));
        BigDecimal tds = annualTax(annualTaxable)
                .divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);

        BigDecimal total = lop.add(pf).add(pt).add(tds);
        BigDecimal net = gross.subtract(total);
        if (net.signum() < 0) {
            net = BigDecimal.ZERO;
        }

        return new Result(
                basic.setScale(2, RoundingMode.HALF_UP),
                allowances.setScale(2, RoundingMode.HALF_UP),
                gross.setScale(2, RoundingMode.HALF_UP),
                lop.setScale(2, RoundingMode.HALF_UP),
                pf, pt, tds,
                total.setScale(2, RoundingMode.HALF_UP),
                net.setScale(2, RoundingMode.HALF_UP));
    }

    /** Yearly income tax including cess, for a taxable income in rupees. */
    static BigDecimal annualTax(BigDecimal taxable) {
        if (taxable.signum() <= 0 || taxable.compareTo(REBATE_LIMIT) <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal tax = BigDecimal.ZERO;
        long lower = 0;
        for (long[] slab : SLABS) {
            long upper = slab[0];
            if (taxable.compareTo(BigDecimal.valueOf(lower)) > 0) {
                BigDecimal part = taxable.min(BigDecimal.valueOf(upper))
                        .subtract(BigDecimal.valueOf(lower));
                tax = tax.add(part.multiply(BigDecimal.valueOf(slab[1]))
                        .divide(BigDecimal.valueOf(100)));
            }
            lower = upper;
        }
        if (taxable.compareTo(BigDecimal.valueOf(lower)) > 0) {
            tax = tax.add(taxable.subtract(BigDecimal.valueOf(lower))
                    .multiply(BigDecimal.valueOf(TOP_RATE))
                    .divide(BigDecimal.valueOf(100)));
        }
        // Marginal relief just above the rebate limit
        BigDecimal excess = taxable.subtract(REBATE_LIMIT);
        if (tax.compareTo(excess) > 0) {
            tax = excess;
        }
        return tax.multiply(BigDecimal.ONE.add(CESS))
                .setScale(2, RoundingMode.HALF_UP);
    }

    /** Monday to Friday days in the month. */
    public static int workingDaysIn(YearMonth month) {
        int count = 0;
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            DayOfWeek dow = month.atDay(day).getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                count++;
            }
        }
        return count;
    }
}
