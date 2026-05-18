package com.fatec.nexo.utils;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Component;

@Component("formatUtils")
public class FormatUtils {

    private final DecimalFormat decimalFormat;
    private final DateTimeFormatter dateFormatter;

    public FormatUtils() {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(new Locale("pt", "BR"));
        this.decimalFormat = new DecimalFormat("#,##0.00", symbols);
        this.dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    }

    public String formatCurrency(Number value) {
        if (value == null) {
            return "0,00";
        }
        return decimalFormat.format(value);
    }

    public String formatDate(LocalDate date) {
        if (date == null) {
            return "";
        }
        return date.format(dateFormatter);
    }
}
