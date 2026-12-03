package com.example.sales.adapter.report;

import com.example.sales.domain.ReportData;
import com.example.sales.domain.Sale;
import com.example.sales.domain.SalesSummary;
import com.example.sales.port.ReportGenerator;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;

/**
 * Генерація звіту у форматі Excel (.xlsx) через Apache POI — бонус ПЗ-2.
 * <p>Як і PDF-генератор, залежить лише від доменних моделей і порту {@link ReportGenerator}:
 * без Spring, тож тестується ізольовано. Excel сам по собі підтримує Unicode — жодних
 * шрифтових пасток із кирилицею тут немає.
 *
 * <p>Аркуші: «Продажі» (таблиця + формула підсумку), «Регіони», «Менеджери».
 */
public class PoiExcelReportGenerator implements ReportGenerator {

    @Override
    public String contentType() {
        return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    }

    @Override
    public String fileExtension() {
        return "xlsx";
    }

    @Override
    public byte[] generate(ReportData data) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Styles st = new Styles(wb);
            salesSheet(wb, st, data);
            SalesSummary summary = data.summary();
            breakdownSheet(wb, st, "Регіони", "Регіон", summary.byRegion());
            breakdownSheet(wb, st, "Менеджери", "Менеджер", summary.byManager());
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new ReportGenerationException("Failed to build Excel report", e);
        }
    }

    private void salesSheet(Workbook wb, Styles st, ReportData data) {
        Sheet sh = wb.createSheet("Продажі");
        Row title = sh.createRow(0);
        cell(title, 0, "Звіт про продажі за " + data.period(), st.title);

        Row head = sh.createRow(2);
        String[] heads = {"Дата", "Менеджер", "Товар", "Регіон", "Сума, грн"};
        for (int i = 0; i < heads.length; i++) {
            cell(head, i, heads[i], st.header);
        }
        int r = 3;
        for (Sale s : data.sales()) {
            Row row = sh.createRow(r++);
            cell(row, 0, s.date().toString(), st.text);
            cell(row, 1, s.manager(), st.text);
            cell(row, 2, s.product(), st.text);
            cell(row, 3, s.region(), st.text);
            money(row, 4, s.amount(), st.money);
        }
        Row total = sh.createRow(r);
        cell(total, 3, "Разом", st.header);
        Cell sum = total.createCell(4);
        if (data.sales().isEmpty()) {
            sum.setCellValue(0);
        } else {
            sum.setCellFormula("SUM(E4:E" + r + ")"); // живий підсумок, перераховується в Excel
        }
        sum.setCellStyle(st.moneyBold);
        for (int i = 0; i < heads.length; i++) {
            sh.setColumnWidth(i, i == 0 ? 12 * 256 : 22 * 256);
        }
        sh.createFreezePane(0, 3);
    }

    private void breakdownSheet(Workbook wb, Styles st, String name, String keyTitle, Map<String, BigDecimal> map) {
        Sheet sh = wb.createSheet(name);
        Row head = sh.createRow(0);
        cell(head, 0, keyTitle, st.header);
        cell(head, 1, "Сума, грн", st.header);
        int r = 1;
        for (Map.Entry<String, BigDecimal> e : map.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed()).toList()) {
            Row row = sh.createRow(r++);
            cell(row, 0, e.getKey(), st.text);
            money(row, 1, e.getValue(), st.money);
        }
        sh.setColumnWidth(0, 24 * 256);
        sh.setColumnWidth(1, 16 * 256);
    }

    private static void cell(Row row, int col, String value, CellStyle style) {
        Cell c = row.createCell(col);
        c.setCellValue(value);
        c.setCellStyle(style);
    }

    private static void money(Row row, int col, BigDecimal value, CellStyle style) {
        Cell c = row.createCell(col);
        c.setCellValue(value.doubleValue()); // Excel зберігає числа як double — лише для відображення
        c.setCellStyle(style);
    }

    /** Набір стилів книги (стилі в POI треба створювати один раз на книгу). */
    private static final class Styles {
        final CellStyle title;
        final CellStyle header;
        final CellStyle text;
        final CellStyle money;
        final CellStyle moneyBold;

        Styles(Workbook wb) {
            Font bold = wb.createFont();
            bold.setBold(true);
            Font big = wb.createFont();
            big.setBold(true);
            big.setFontHeightInPoints((short) 14);
            short moneyFormat = wb.createDataFormat().getFormat("#,##0.00");

            title = wb.createCellStyle();
            title.setFont(big);

            header = bordered(wb);
            header.setFont(bold);
            header.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            header.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            text = bordered(wb);

            money = bordered(wb);
            money.setDataFormat(moneyFormat);

            moneyBold = bordered(wb);
            moneyBold.setDataFormat(moneyFormat);
            moneyBold.setFont(bold);
        }

        private static CellStyle bordered(Workbook wb) {
            CellStyle s = wb.createCellStyle();
            s.setBorderBottom(BorderStyle.THIN);
            s.setBorderTop(BorderStyle.THIN);
            s.setBorderLeft(BorderStyle.THIN);
            s.setBorderRight(BorderStyle.THIN);
            return s;
        }
    }
}
