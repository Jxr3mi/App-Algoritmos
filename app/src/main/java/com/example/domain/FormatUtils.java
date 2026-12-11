package com.example.domain;

import com.google.firebase.Timestamp;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class FormatUtils {

    private static final Locale ES_LOCALE = Locale.forLanguageTag("es-ES");

    private FormatUtils() {
    }

    public static String formatUsd(double amount) {
        NumberFormat formatter = NumberFormat.getCurrencyInstance(Locale.US);
        formatter.setMinimumFractionDigits(2);
        formatter.setMaximumFractionDigits(2);
        return formatter.format(amount);
    }

    public static String formatOrderDate(Timestamp timestamp) {
        if (timestamp == null) {
            return "Recién registrado";
        }
        Date date = timestamp.toDate();
        SimpleDateFormat formatter = new SimpleDateFormat("dd MMM · HH:mm", ES_LOCALE);
        return formatter.format(date);
    }
}
