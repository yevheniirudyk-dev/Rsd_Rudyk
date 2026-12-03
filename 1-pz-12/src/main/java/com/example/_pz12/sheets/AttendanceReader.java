package com.example._pz12.sheets;

import com.example._pz12.model.AbsenceRecord;
import org.springframework.stereotype.Service;

import java.util.List;

/** Читач обліку: таблиця (через порт {@link SheetsReader}) → розпарсені записи. */
@Service
public class AttendanceReader {

    private final SheetsReader sheetsReader;
    private final AttendanceSheetParser parser;

    public AttendanceReader(SheetsReader sheetsReader, AttendanceSheetParser parser) {
        this.sheetsReader = sheetsReader;
        this.parser = parser;
    }

    public List<AbsenceRecord> readAll() {
        return parser.parse(sheetsReader.readValues());
    }
}
