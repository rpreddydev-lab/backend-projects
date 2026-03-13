package com.batchmaster.job;

import com.batchmaster.domain.Transaction;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

/**
 * RowMapper for Transaction — used in JdbcPagingItemReader within DailyReportJob.
 */
public class TransactionRowMapper implements RowMapper<Transaction> {

    @Override
    public Transaction mapRow(ResultSet rs, int rowNum) throws SQLException {
        Transaction t = new Transaction();
        t.setId(rs.getLong("id"));
        t.setReferenceNumber(rs.getString("reference_number"));
        t.setCustomerId(rs.getLong("customer_id"));
        t.setCustomerName(rs.getString("customer_name"));
        t.setProductSku(rs.getString("product_sku"));
        t.setProductName(rs.getString("product_name"));
        t.setAmount(rs.getBigDecimal("amount"));
        t.setTaxAmount(rs.getBigDecimal("tax_amount"));
        t.setDiscountAmount(rs.getBigDecimal("discount_amount"));
        t.setCurrency(rs.getString("currency"));
        t.setStatus(rs.getString("status"));
        t.setPaymentMethod(rs.getString("payment_method"));
        java.sql.Date d = rs.getDate("transaction_date");
        if (d != null) t.setTransactionDate(d.toLocalDate());
        t.setChannel(rs.getString("channel"));
        return t;
    }
}
