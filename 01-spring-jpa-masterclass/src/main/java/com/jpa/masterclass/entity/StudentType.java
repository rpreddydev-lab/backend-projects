package com.jpa.masterclass.entity;

/**
 * ============================================================
 * LESSON: @Enumerated — Java Enum mapped to DB
 * ============================================================
 *
 * Always use @Enumerated(EnumType.STRING) to store the name.
 * EnumType.ORDINAL stores 0, 1, 2 — if you ever reorder or
 * insert a new value, all existing data becomes wrong!
 */
public enum StudentType {
    UNDERGRADUATE,
    POSTGRADUATE,
    PHD,
    EXCHANGE
}
