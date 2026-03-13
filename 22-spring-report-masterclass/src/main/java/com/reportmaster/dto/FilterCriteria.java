package com.reportmaster.dto;

/**
 * A single filter criterion applied to a dataset query.
 */
public record FilterCriteria(
        /** Entity field name */
        String field,

        /** EQ | NEQ | GT | GTE | LT | LTE | LIKE | IN | BETWEEN | IS_NULL | NOT_NULL */
        String operator,

        /** Primary comparison value */
        Object value,

        /** Secondary value for BETWEEN */
        Object valueTo
) {
    public FilterCriteria(String field, String operator, Object value) {
        this(field, operator, value, null);
    }
}
