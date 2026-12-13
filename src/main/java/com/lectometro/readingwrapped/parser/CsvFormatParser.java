package com.lectometro.readingwrapped.parser;

import com.lectometro.readingwrapped.dto.ParsedBookRow;
import com.lectometro.readingwrapped.exception.CsvRowParseException;
import java.util.Set;
import org.apache.commons.csv.CSVRecord;

public interface CsvFormatParser {

    String formatCode();

    boolean supportsHeaders(Set<String> headers);

    ParsedBookRow parseRecord(int rowNumber, CSVRecord record) throws CsvRowParseException;
}
