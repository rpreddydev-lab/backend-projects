package com.reportmaster.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.reportmaster.config.ReportProperties;
import com.reportmaster.domain.*;
import com.reportmaster.dto.ReportRequest;
import com.reportmaster.generator.ReportDataContext;
import com.reportmaster.repository.EmployeeRepository;
import com.reportmaster.repository.OrderRepository;
import com.reportmaster.repository.SalesRecordRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Field;
import java.util.*;

/**
 * Converts a ReportRequest into a ReportDataContext by querying the appropriate
 * repository / entity manager and mapping entities to rows of Objects.
 */
@Service
public class DataFetchService {

    private static final Logger log = LoggerFactory.getLogger(DataFetchService.class);

    private final EmployeeRepository    employeeRepo;
    private final SalesRecordRepository salesRepo;
    private final OrderRepository       orderRepo;
    private final EntityManager         em;
    private final ReportProperties      props;
    private final ObjectMapper          objectMapper;

    public DataFetchService(EmployeeRepository employeeRepo,
                            SalesRecordRepository salesRepo,
                            OrderRepository orderRepo,
                            EntityManager em,
                            ReportProperties props,
                            ObjectMapper objectMapper) {
        this.employeeRepo = employeeRepo;
        this.salesRepo    = salesRepo;
        this.orderRepo    = orderRepo;
        this.em           = em;
        this.props        = props;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public ReportDataContext fetch(ReportJob job, ReportRequest request) {
        int maxRows = request.maxRows() != null ? request.maxRows() : props.getMaxRows();
        ReportType type = job.getReportType();

        return switch (type) {
            case EMPLOYEE  -> fetchEmployees(job, maxRows);
            case SALES     -> fetchSales(job, maxRows);
            case ORDERS    -> fetchOrders(job, maxRows);
            case INVENTORY -> fetchInventory(job, maxRows);
            case CUSTOM    -> fetchCustom(job, maxRows);
        };
    }

    // ── Employee ──────────────────────────────────────────────────────────
    private ReportDataContext fetchEmployees(ReportJob job, int maxRows) {
        List<Employee> data = employeeRepo.findAll(PageRequest.of(0, maxRows)).getContent();
        List<String> headers = List.of(
                "ID", "First Name", "Last Name", "Email",
                "Department", "Job Title", "Salary",
                "Hire Date", "Status", "Location");
        List<List<Object>> rows = data.stream().map(e -> {
            List<Object> row = new ArrayList<>();
            row.add(e.getId()); row.add(e.getFirstName()); row.add(e.getLastName()); row.add(e.getEmail());
            row.add(nvl(e.getDepartment())); row.add(nvl(e.getJobTitle())); row.add(e.getSalary());
            row.add(e.getHireDate()); row.add(nvl(e.getStatus())); row.add(nvl(e.getLocation()));
            return row;
        }).toList();

        return ReportDataContext.builder()
                .title(job.getTitle()).reportType("EMPLOYEE")
                .headers(headers).rows(rows).totalRows(rows.size()).build();
    }

    // ── Sales ─────────────────────────────────────────────────────────────
    private ReportDataContext fetchSales(ReportJob job, int maxRows) {
        List<SalesRecord> data = salesRepo.findAll(PageRequest.of(0, maxRows)).getContent();
        List<String> headers = List.of(
                "ID", "Product", "Category", "Region", "Sales Rep",
                "Amount", "Cost", "Discount %", "Quantity", "Sale Date", "Channel", "Status");
        List<List<Object>> rows = data.stream().map(s -> {
            List<Object> row = new ArrayList<>();
            row.add(s.getId()); row.add(nvl(s.getProductName())); row.add(nvl(s.getCategory()));
            row.add(nvl(s.getRegion())); row.add(nvl(s.getSalesRep())); row.add(s.getAmount());
            row.add(s.getCost()); row.add(s.getDiscountPercent()); row.add(s.getQuantity());
            row.add(s.getSaleDate()); row.add(nvl(s.getChannel())); row.add(nvl(s.getStatus()));
            return row;
        }).toList();

        return ReportDataContext.builder()
                .title(job.getTitle()).reportType("SALES")
                .headers(headers).rows(rows).totalRows(rows.size()).build();
    }

    // ── Orders ────────────────────────────────────────────────────────────
    private ReportDataContext fetchOrders(ReportJob job, int maxRows) {
        List<Order> data = orderRepo.findAll(PageRequest.of(0, maxRows)).getContent();
        List<String> headers = List.of(
                "ID", "Order #", "Customer", "Email", "Product", "Category",
                "Qty", "Unit Price", "Total", "Status", "Payment", "Country",
                "Order Date", "Shipped Date");
        List<List<Object>> rows = data.stream().map(o -> {
            List<Object> row = new ArrayList<>();
            row.add(o.getId()); row.add(nvl(o.getOrderNumber())); row.add(nvl(o.getCustomerName()));
            row.add(nvl(o.getCustomerEmail())); row.add(nvl(o.getProduct())); row.add(nvl(o.getCategory()));
            row.add(o.getQuantity()); row.add(o.getUnitPrice()); row.add(o.getTotalAmount());
            row.add(nvl(o.getStatus())); row.add(nvl(o.getPaymentMethod())); row.add(nvl(o.getShippingCountry()));
            row.add(o.getOrderDate()); row.add(o.getShippedDate()); // may be null — use ArrayList not List.of()
            return row;
        }).toList();

        return ReportDataContext.builder()
                .title(job.getTitle()).reportType("ORDERS")
                .headers(headers).rows(rows).totalRows(rows.size()).build();
    }

    // ── Inventory — reuses Employee table for now ─────────────────────────
    private ReportDataContext fetchInventory(ReportJob job, int maxRows) {
        // For demo purposes, reuse employee department/salary as inventory proxy
        return fetchEmployees(job, maxRows);
    }

    // ── Custom JPQL/SQL ───────────────────────────────────────────────────
    @SuppressWarnings("unchecked")
    private ReportDataContext fetchCustom(ReportJob job, int maxRows) {
        String query = job.getCustomQuery();
        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("Custom query is required for CUSTOM report type");
        }

        List<Object[]> raw;
        try {
            raw = em.createQuery(query).setMaxResults(maxRows).getResultList();
        } catch (Exception e) {
            // Fallback to native SQL
            raw = em.createNativeQuery(query).setMaxResults(maxRows).getResultList();
        }

        // Extract headers from column aliases (not available in JPQL result — use col_0, col_1...)
        int colCount = raw.isEmpty() ? 0 : (raw.get(0) instanceof Object[] arr ? arr.length : 1);
        List<String> headers = new ArrayList<>();
        for (int i = 0; i < colCount; i++) headers.add("col_" + i);

        List<List<Object>> rows = raw.stream().map(r -> {
            if (r instanceof Object[] arr) return Arrays.asList(arr);
            return List.of(r);
        }).toList();

        return ReportDataContext.builder()
                .title(job.getTitle()).reportType("CUSTOM")
                .headers(headers).rows(rows).totalRows(rows.size()).build();
    }

    private static Object nvl(Object v) {
        return v == null ? "" : v;
    }
}
