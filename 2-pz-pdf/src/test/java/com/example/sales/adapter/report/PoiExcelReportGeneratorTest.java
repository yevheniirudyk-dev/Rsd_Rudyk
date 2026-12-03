package com.example.sales.adapter.report;

import com.example.sales.domain.ReportData;
import com.example.sales.domain.Sale;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Excel-генератор без Spring: читаємо .xlsx назад і перевіряємо вміст (бонус). */
class PoiExcelReportGeneratorTest {

    private final PoiExcelReportGenerator generator = new PoiExcelReportGenerator();

    @Test
    void writesSalesSheetWithTotalFormulaAndBreakdowns() throws Exception {
        List<Sale> sales = List.of(
                new Sale(1L, "Іван", "Ноутбук", new BigDecimal("25000"), "Захід", LocalDate.of(2026, 9, 1)),
                new Sale(2L, "Олена", "Монітор", new BigDecimal("8000"), "Схід", LocalDate.of(2026, 9, 2)));
        ReportData data = new ReportData(YearMonth.of(2026, 9), sales,
                new DefaultSummaryCalculator().calculate(sales));

        byte[] xlsx = generator.generate(data);

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            assertThat(wb.getNumberOfSheets()).isEqualTo(3);
            Sheet sh = wb.getSheet("Продажі");
            assertThat(sh.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Звіт про продажі за 2026-09");
            assertThat(sh.getRow(3).getCell(1).getStringCellValue()).isEqualTo("Іван");
            assertThat(sh.getRow(5).getCell(4).getCellFormula()).isEqualTo("SUM(E4:E5)");

            Sheet regions = wb.getSheet("Регіони");
            assertThat(regions.getRow(1).getCell(0).getStringCellValue()).isEqualTo("Захід"); // найбільший першим
            assertThat(regions.getRow(1).getCell(1).getNumericCellValue()).isEqualTo(25000.0);
        }
    }

    @Test
    void emptyPeriodStillProducesWorkbook() throws Exception {
        ReportData data = new ReportData(YearMonth.of(2026, 1), List.of(),
                new DefaultSummaryCalculator().calculate(List.of()));

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(generator.generate(data)))) {
            assertThat(wb.getSheet("Продажі").getRow(3).getCell(4).getNumericCellValue()).isZero();
        }
    }
}
