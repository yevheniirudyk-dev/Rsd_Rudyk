package com.example._pz12.sheets;

import java.util.List;

/**
 * Порт читання «сирих» значень таблиці. Абстракція потрібна, щоб решту коду
 * (парсер, звіт, тести) не прив'язувати до Google API.
 */
public interface SheetsReader {

    /** Значення клітинок налаштованого діапазону: рядки → клітинки (рядки можуть бути різної довжини). */
    List<List<Object>> readValues();
}
