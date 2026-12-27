package com.pulsia.reminder;

public enum NotificationType {
    MEDICATION("MED"), STUDY("STU"), APPOINTMENT("APP"),
    /** Recordatorio diario de medirse (reference_id = id del usuario). */
    VITALS_BP("VBP"), VITALS_GLUCOSE("VGL");

    /** Prefijo corto usado en el callback_data de los botones de Telegram (máx. 64 bytes). */
    public final String prefix;

    NotificationType(String prefix) {
        this.prefix = prefix;
    }
}
