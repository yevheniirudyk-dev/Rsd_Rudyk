package com.example.sales.application;

import com.example.sales.adapter.report.UnsupportedReportFormatException;
import com.example.sales.domain.ReportAttachment;
import com.example.sales.domain.ReportData;
import com.example.sales.domain.ReportPeriod;
import com.example.sales.domain.Sale;
import com.example.sales.domain.SalesSummary;
import com.example.sales.port.ReportGenerator;
import com.example.sales.port.ReportSender;
import com.example.sales.port.ReportService;
import com.example.sales.port.SaleRepository;
import com.example.sales.port.SummaryCalculator;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Оркестратор звіту (реалізація порту {@link ReportService}).
 * <p>Зв'язує порти: сховище → підрахунок → генерація документа → надсилання.
 * Генераторів може бути кілька (PDF, Excel) — вибираємо за розширенням файлу.
 */
@Service
public class DefaultReportService implements ReportService {

    private final SaleRepository repository;
    private final SummaryCalculator calculator;
    private final Map<String, ReportGenerator> generators;
    private final ReportSender sender;

    public DefaultReportService(SaleRepository repository,
                                SummaryCalculator calculator,
                                List<ReportGenerator> generators,
                                ReportSender sender) {
        this.repository = repository;
        this.calculator = calculator;
        this.generators = generators.stream()
                .collect(Collectors.toMap(g -> g.fileExtension().toLowerCase(Locale.ROOT), Function.identity()));
        this.sender = sender;
    }

    @Override
    public ReportData collect(ReportPeriod period) {
        List<Sale> sales = repository.findByPeriod(period.from(), period.to());
        SalesSummary summary = calculator.calculate(sales);
        return new ReportData(period, sales, summary);
    }

    @Override
    public byte[] generate(ReportPeriod period, String format) {
        return generator(format).generate(collect(period));
    }

    @Override
    public void generateAndSend(ReportPeriod period, boolean includeExcel) {
        ReportData data = collect(period);
        List<ReportAttachment> attachments = new ArrayList<>();
        attachments.add(render(data, "pdf"));
        if (includeExcel) {
            attachments.add(render(data, "xlsx"));
        }
        sender.send(data, attachments);
    }

    private ReportAttachment render(ReportData data, String format) {
        ReportGenerator g = generator(format);
        String filename = "sales-" + data.period().fileLabel() + "." + g.fileExtension();
        return new ReportAttachment(filename, g.contentType(), g.generate(data));
    }

    private ReportGenerator generator(String format) {
        String key = format == null ? "pdf" : format.toLowerCase(Locale.ROOT);
        ReportGenerator g = generators.get(key);
        if (g == null) {
            throw new UnsupportedReportFormatException(format);
        }
        return g;
    }
}
