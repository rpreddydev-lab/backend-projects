package com.batchmaster.reader;

import com.batchmaster.domain.StagingTransaction;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * RowMapper for the staging_transactions table.
 * Used by {@link DatabaseItemReaderConfig#stagingTransactionJdbcReader}.
 */
public class StagingTransactionRowMapper implements RowMapper<StagingTransaction> {

    @Override
    public StagingTransaction mapRow(ResultSet rs, int rowNum) throws SQLException {
        StagingTransaction st = new StagingTransaction();
        st.setId(rs.getLong("id"));
        st.setReferenceNumber(rs.getString("reference_number"));
        st.setCustomerEmail(rs.getString("customer_email"));
        st.setProductSku(rs.getString("product_sku"));

        BigDecimal amount = rs.getBigDecimal("amount");
        st.setAmount(amount);

        st.setCurrency(rs.getString("currency"));
        st.setStatus(rs.getString("status"));
        st.setPaymentMethod(rs.getString("payment_method"));

        java.sql.Date txDate = rs.getDate("transaction_date");
        if (txDate != null) {
            st.setTransactionDate(txDate.toLocalDate());
        }

        st.setChannel(rs.getString("channel"));
        st.setProcessed(rs.getBoolean("processed"));
        st.setErrorMessage(rs.getString("error_message"));

        java.sql.Timestamp importedAt = rs.getTimestamp("imported_at");
        if (importedAt != null) {
            st.setImportedAt(importedAt.toLocalDateTime());
        }

        return st;
    }
}
