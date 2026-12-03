package com.example.sales.application;

import com.example.sales.adapter.persistence.InMemorySaleRepository;
import com.example.sales.adapter.report.DefaultSummaryCalculator;
import com.example.sales.adapter.report.PoiExcelReportGenerator;
import com.example.sales.adapter.report.UnsupportedReportFormatException;
import com.example.sales.domain.ReportAttachment;
import com.example.sales.domain.ReportData;
import com.example.sales.domain.ReportPeriod;
import com.example.sales.domain.Sale;
import com.example.sales.port.ReportGenerator;
import com.example.sales.port.ReportSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Оркестратор з реальним сховищем/калькулятором і мок-відправником. */
class DefaultReportServiceTest {

    private final InMemorySaleRepository repo = new InMemorySaleRepository();
    private final ReportSender sender = mock(ReportSender.class);
    private final ReportGenerator pdf = mock(ReportGenerator.class);
    private DefaultReportService service;

    @BeforeEach
    void setUp() {
        when(pdf.fileExtension()).thenReturn("pdf");
        when(pdf.contentType()).thenReturn("application/pdf");
        when(pdf.generate(any())).thenReturn(new byte[]{'%', 'P', 'D', 'F'});
        service = new DefaultReportService(repo, new DefaultSummaryCalculator(),
                List.of(pdf, new PoiExcelReportGenerator()), sender);

        repo.add(new Sale(null, "Іван", "A", new BigDecimal("100"), "Захід", LocalDate.of(2026, 8, 31)));
        repo.add(new Sale(null, "Іван", "B", new BigDecimal("200"), "Захід", LocalDate.of(2026, 9, 1)));
        repo.add(new Sale(null, "Олег", "C", new BigDecimal("300"), "Схід", LocalDate.of(2026, 9, 20)));
    }

    @Test
    void collectsOnlySalesInsidePeriod() {
        ReportData month = service.collect(YearMonth.of(2026, 9));
        assertThat(month.summary().total()).isEqualByComparingTo("500");

        ReportData range = service.collect(new ReportPeriod(LocalDate.of(2026, 8, 31), LocalDate.of(2026, 9, 1)));
        assertThat(range.summary().count()).isEqualTo(2);
        assertThat(range.summary().total()).isEqualByComparingTo("300");
    }

    @Test
    @SuppressWarnings("unchecked")
    void sendsPdfAndOptionalExcelAttachments() {
        service.generateAndSend(ReportPeriod.of(YearMonth.of(2026, 9)), true);

        ArgumentCaptor<List<ReportAttachment>> captor = ArgumentCaptor.forClass(List.class);
        verify(sender).send(any(ReportData.class), captor.capture());
        assertThat(captor.getValue()).extracting(ReportAttachment::filename)
                .containsExactly("sales-2026-09.pdf", "sales-2026-09.xlsx");
        assertThat(captor.getValue().get(1).content()).isNotEmpty();
    }

    @Test
    void unknownFormatIsRejected() {
        assertThatThrownBy(() -> service.generate(ReportPeriod.of(YearMonth.of(2026, 9)), "docx"))
                .isInstanceOf(UnsupportedReportFormatException.class);
    }
}
