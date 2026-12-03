package com.example.sales.port;

import com.example.sales.domain.ReportAttachment;
import com.example.sales.domain.ReportData;

import java.util.List;

/**
 * Порт надсилання готового звіту отримувачам (email тощо).
 * <p>Реалізація ({@code EmailReportSender}) інкапсулює SMTP і вкладення.
 */
public interface ReportSender {

    /**
     * Надіслати документи звіту.
     *
     * @param data        дані звіту (для теми/тексту листа)
     * @param attachments згенеровані документи (PDF і, за бажанням, Excel)
     */
    void send(ReportData data, List<ReportAttachment> attachments);
}
