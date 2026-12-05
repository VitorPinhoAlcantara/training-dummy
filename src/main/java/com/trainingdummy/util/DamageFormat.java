package com.trainingdummy.util;

import java.util.Locale;

public final class DamageFormat {

    public static String format(double damage) {
        return String.format(Locale.GERMANY, "%,.1f", damage);
    }

    private DamageFormat() {
    }
}
