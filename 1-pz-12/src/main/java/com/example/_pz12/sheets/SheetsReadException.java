package com.example._pz12.sheets;

/** Не вдалося прочитати таблицю (немає ключа, немає доступу, мережа…). */
public class SheetsReadException extends RuntimeException {

    public SheetsReadException(String message, Throwable cause) {
        super(message, cause);
    }
}
