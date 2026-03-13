package com.emailmaster.domain;

/**
 * Classifies what kind of email was sent — used for filtering and metrics.
 */
public enum EmailType {
    PLAIN_TEXT,
    HTML,
    TEMPLATE_WELCOME,
    TEMPLATE_PASSWORD_RESET,
    TEMPLATE_ORDER_CONFIRMATION,
    TEMPLATE_NOTIFICATION,
    BULK,
    ATTACHMENT
}
