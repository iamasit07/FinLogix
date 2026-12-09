package com.finlogix.analytics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.finlogix.analytics.dto.CategoryValuationDto;
import com.finlogix.analytics.dto.CustomerCreditAuditDto;
import com.finlogix.analytics.dto.SkuTraceabilityDto;
import com.finlogix.analytics.dto.SkuUnitEconomicsDto;
import com.finlogix.analytics.dto.VendorSpendDto;
import com.finlogix.analytics.repository.AnalyticsRepository;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.security.JwtTokenProvider;
import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AnalyticsRepositoryIntegrationTest {

    @Autowired
    private AnalyticsRepository analyticsRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Test
    @DisplayName("Returns safe COALESCE zeroes and empty lists when finlogix_test tables are empty")
    void returnsCoalescedZeroesOnEmptyDatabase() {
        assertEquals(new BigDecimal("0.00"), analyticsRepository.calculateDiscountLeakage());
        assertEquals(0L, analyticsRepository.countActiveProducts());
        assertEquals(0L, analyticsRepository.countLowStockProducts());
        assertEquals(0L, analyticsRepository.countOpenAlerts());
        assertEquals(0L, analyticsRepository.countPendingApprovals());
        assertTrue(analyticsRepository.findCategoryValuations().isEmpty());
        assertTrue(analyticsRepository.findSkuUnitEconomics().isEmpty());
        assertTrue(analyticsRepository.findVendorSpendBreakdown().isEmpty());
        assertTrue(analyticsRepository.findCustomerCreditAudits().isEmpty());
        assertTrue(analyticsRepository.findSkuTraceability(UUID.randomUUID()).isEmpty());
    }

    @Test
    @DisplayName("Computes live valuation, discount leakage, vendor spend/damage loss, B2B credit audit, and SKU traceability from finlogix_test")
    void computesCrossDomainAnalyticsAndTraceabilityFromPostgres() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID clerkId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO users (user_id, full_name, email, phone, password_hash, status) VALUES (?, ?, ?, ?, ?, 'ACTIVE')",
                ownerId, "Owner AN", "owner-an-" + ownerId + "@victorysports.in", "9811045401", "hash");
        jdbcTemplate.update(
                "INSERT INTO users (user_id, full_name, email, phone, password_hash, status) VALUES (?, ?, ?, ?, ?, 'ACTIVE')",
                clerkId, "Clerk AN", "clerk-an-" + clerkId + "@victorysports.in", "9811045402", "hash");

        Integer existingPolicyCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM shop_policies", Integer.class);
        if (existingPolicyCount == null || existingPolicyCount == 0) {
            jdbcTemplate.update(
                    "INSERT INTO shop_policies (is_singleton, shop_name, shop_gstin, currency, po_approval_limit, max_discount_pct, price_spike_alert_pct, min_acceptable_margin_pct, max_vendor_defect_pct, min_vendor_ontime_pct, updated_by) VALUES (TRUE, 'Victory Sports Emporium', '09AABCV4821M1Z5', 'INR', 50000.00, 5.00, 10.00, 15.00, 5.00, 80.00, ?)",
                    ownerId);
        }

        UUID batId = UUID.randomUUID();
        UUID ballId = UUID.randomUUID();
        UUID oldNetId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO products (product_id, sku_code, product_name, brand, sport_category, size_spec, unit_of_measure, available_qty, safety_buffer, reorder_point, landed_cost, selling_price, is_active) VALUES (?, 'AN-BAT-01', 'English Willow Bat', 'SG', 'Cricket', 'SH', 'PCS', 10, 5, 20, 1000.00, 1500.00, TRUE)",
                batId);
        jdbcTemplate.update(
                "INSERT INTO products (product_id, sku_code, product_name, brand, sport_category, size_spec, unit_of_measure, available_qty, safety_buffer, reorder_point, landed_cost, selling_price, is_active) VALUES (?, 'AN-BALL-01', 'Promo Sample Ball', 'Cosco', 'Football', 'Size 5', 'PCS', 5, 2, 5, 200.00, 0.00, TRUE)",
                ballId);
        jdbcTemplate.update(
                "INSERT INTO products (product_id, sku_code, product_name, brand, sport_category, size_spec, unit_of_measure, available_qty, safety_buffer, reorder_point, landed_cost, selling_price, is_active) VALUES (?, 'AN-OLD-01', 'Discontinued Net', 'Nivia', 'Badminton', 'Std', 'PCS', 2, 1, 10, 500.00, 800.00, FALSE)",
                oldNetId);

        UUID vendorAId = UUID.randomUUID();
        UUID vendorBId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO vendors (vendor_id, legal_name, gstin, contact_person, phone, email, payment_terms, is_active) VALUES (?, 'Alpha Sports Supply', '09AABCA1111M1Z1', 'Ramesh', '9811011111', 'alpha@vendor.in', 'Net 15 Days', TRUE)",
                vendorAId);
        jdbcTemplate.update(
                "INSERT INTO vendors (vendor_id, legal_name, gstin, contact_person, phone, email, payment_terms, is_active) VALUES (?, 'Beta Gear Co', '09AABCB2222M1Z2', 'Suresh', '9811022222', 'beta@vendor.in', 'Net 30 Days', TRUE)",
                vendorBId);

        UUID po1Id = UUID.randomUUID();
        UUID po1ItemId = UUID.randomUUID();
        UUID po2Id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO purchase_orders (po_id, po_number, vendor_id, created_by, approved_by, status, total_amount, expected_delivery_date, is_risky_vendor_order) VALUES (?, 'PO-AN-001', ?, ?, ?, 'RECEIVED', 30000.00, ?, FALSE)",
                po1Id, vendorAId, clerkId, ownerId, Date.valueOf(LocalDate.now().minusDays(2)));
        jdbcTemplate.update(
                "INSERT INTO purchase_order_items (po_item_id, po_id, product_id, ordered_qty, unit_price, baseline_price) VALUES (?, ?, ?, 30, 1000.00, 1000.00)",
                po1ItemId, po1Id, batId);

        jdbcTemplate.update(
                "INSERT INTO purchase_orders (po_id, po_number, vendor_id, created_by, status, total_amount, expected_delivery_date, is_risky_vendor_order, cancel_reason) VALUES (?, 'PO-AN-002', ?, ?, 'CANCELLED', 99000.00, ?, FALSE, 'Cancelled')",
                po2Id, vendorBId, clerkId, Date.valueOf(LocalDate.now().plusDays(3)));
        jdbcTemplate.update(
                "INSERT INTO purchase_order_items (po_item_id, po_id, product_id, ordered_qty, unit_price, baseline_price) VALUES (?, ?, ?, 99, 1000.00, 1000.00)",
                UUID.randomUUID(), po2Id, batId);

        UUID receiptId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO goods_receipts (receipt_id, po_id, received_by, receipt_ref_number, document_url, actual_received_date, delay_days, remarks) VALUES (?, ?, ?, 'GRN-AN-001', 'https://vse.in/grn-an-001.pdf', ?, 2, '2 damaged')",
                receiptId, po1Id, ownerId, Date.valueOf(LocalDate.now()));
        jdbcTemplate.update(
                "INSERT INTO goods_receipt_items (receipt_item_id, receipt_id, po_item_id, received_qty, damaged_qty, issue_tag) VALUES (?, ?, ?, 30, 2, 'BROKEN_IN_TRANSIT')",
                UUID.randomUUID(), receiptId, po1ItemId);

        UUID b2bId = UUID.randomUUID();
        UUID walkInId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO customers (customer_id, customer_type, company_name, contact_person, phone, city, gstin, credit_limit, status) VALUES (?, 'B2B', 'Metro Cricket Academy', 'Coach Vikram', '9811033333', 'Delhi', '07AABCM1234L1Z9', 50000.00, 'ACTIVE')",
                b2bId);
        jdbcTemplate.update(
                "INSERT INTO customers (customer_id, customer_type, company_name, contact_person, phone, city, gstin, credit_limit, status) VALUES (?, 'WALK_IN', 'Walk-In Counter', 'Cash', '9811044444', 'Local', NULL, 0.00, 'ACTIVE')",
                walkInId);

        UUID so1Id = UUID.randomUUID();
        UUID so2Id = UUID.randomUUID();
        UUID so3Id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO sales_orders (order_id, order_number, customer_id, created_by, approved_by, material_subtotal, discount_pct, discount_amount, delivery_mode, delivery_charge, status) VALUES (?, 'SO-AN-001', ?, ?, ?, 15000.00, 10.00, 1500.00, 'LOCAL_DELIVERY', 200.00, 'APPROVED')",
                so1Id, b2bId, clerkId, ownerId);
        jdbcTemplate.update(
                "INSERT INTO sales_order_items (order_item_id, order_id, product_id, quantity, unit_selling_price, unit_cost_snapshot) VALUES (?, ?, ?, 10, 1500.00, 1000.00)",
                UUID.randomUUID(), so1Id, batId);

        jdbcTemplate.update(
                "INSERT INTO sales_orders (order_id, order_number, customer_id, created_by, approved_by, material_subtotal, discount_pct, discount_amount, delivery_mode, delivery_charge, status) VALUES (?, 'SO-AN-002', ?, ?, ?, 3000.00, 0.00, 0.00, 'SHOP_PICKUP', 0.00, 'COMPLETED')",
                so2Id, b2bId, clerkId, ownerId);
        jdbcTemplate.update(
                "INSERT INTO sales_order_items (order_item_id, order_id, product_id, quantity, unit_selling_price, unit_cost_snapshot) VALUES (?, ?, ?, 2, 1500.00, 1000.00)",
                UUID.randomUUID(), so2Id, batId);

        jdbcTemplate.update(
                "INSERT INTO sales_orders (order_id, order_number, customer_id, created_by, material_subtotal, discount_pct, discount_amount, delivery_mode, delivery_charge, status) VALUES (?, 'SO-AN-003', ?, ?, 4500.00, 10.00, 450.00, 'SHOP_PICKUP', 0.00, 'CANCELLED')",
                so3Id, walkInId, clerkId);
        jdbcTemplate.update(
                "INSERT INTO sales_order_items (order_item_id, order_id, product_id, quantity, unit_selling_price, unit_cost_snapshot) VALUES (?, ?, ?, 3, 1500.00, 1000.00)",
                UUID.randomUUID(), so3Id, batId);

        jdbcTemplate.update(
                "INSERT INTO approval_requests (approval_id, entity_type, entity_id, display_ref, trigger_reason, threshold_text, amount_value, requested_by, status) VALUES (?, 'SALES_ORDER', ?, 'SO-AN-REQ', 'DISCOUNT_CAP_EXCEEDED', 'Discount > 5%', 13700.00, ?, 'PENDING')",
                UUID.randomUUID(), UUID.randomUUID(), clerkId);
        jdbcTemplate.update(
                "INSERT INTO financial_alerts (alert_id, alert_type, product_id, reference_id, title, message, old_value, new_value, status) VALUES (?, 'LOW_STOCK_ALERT', ?, ?, 'Low Stock Alert', 'Below ROP', 10.00, 20.00, 'OPEN')",
                UUID.randomUUID(), batId, po1Id);

        List<CategoryValuationDto> categories = analyticsRepository.findCategoryValuations();
        assertEquals(3, categories.size());
        CategoryValuationDto cricket = categories.get(0);
        assertEquals("Cricket", cricket.sportCategory());
        assertEquals(new BigDecimal("10000.00"), cricket.landedValue());
        assertEquals(new BigDecimal("15000.00"), cricket.catalogValue());
        assertEquals(new BigDecimal("5000.00"), cricket.embeddedProfit());
        assertEquals(new BigDecimal("33.33"), cricket.categoryMarginPct());

        List<SkuUnitEconomicsDto> skus = analyticsRepository.findSkuUnitEconomics();
        assertEquals(3, skus.size());
        SkuUnitEconomicsDto ballEconomics = skus.stream().filter(s -> s.skuCode().equals("AN-BALL-01")).findFirst()
                .orElseThrow();
        assertEquals(new BigDecimal("0.00"), ballEconomics.unitMarginPct());
        assertFalse(ballEconomics.lowStock());

        assertEquals(2L, analyticsRepository.countActiveProducts());
        assertEquals(1L, analyticsRepository.countLowStockProducts());
        assertEquals(1L, analyticsRepository.countOpenAlerts());
        assertEquals(1L, analyticsRepository.countPendingApprovals());
        assertEquals(new BigDecimal("1500.00"), analyticsRepository.calculateDiscountLeakage());

        List<VendorSpendDto> vendorSpends = analyticsRepository.findVendorSpendBreakdown();
        assertEquals(2, vendorSpends.size());
        assertEquals("Alpha Sports Supply", vendorSpends.get(0).legalName());
        assertEquals(new BigDecimal("30000.00"), vendorSpends.get(0).committedSpend());
        assertEquals(new BigDecimal("100.00"), vendorSpends.get(0).spendSharePct());
        assertEquals(new BigDecimal("2000.00"), vendorSpends.get(0).totalDamageLossInr());

        List<CustomerCreditAuditDto> creditAudits = analyticsRepository.findCustomerCreditAudits();
        assertEquals(1, creditAudits.size());
        CustomerCreditAuditDto audit = creditAudits.get(0);
        assertEquals(new BigDecimal("13700.00"), audit.openExposure());
        assertEquals(new BigDecimal("36300.00"), audit.remainingHeadroom());
        assertEquals(new BigDecimal("27.40"), audit.utilizationPct());
        assertEquals(new BigDecimal("1500.00"), audit.cumulativeDiscountGranted());

        Optional<SkuTraceabilityDto> traceOpt = analyticsRepository.findSkuTraceability(batId);
        assertTrue(traceOpt.isPresent());
        SkuTraceabilityDto trace = traceOpt.get();
        assertEquals(2, trace.purchaseHistory().size());
        assertEquals(1, trace.goodsReceiptHistory().size());
        assertEquals(28, trace.goodsReceiptHistory().get(0).usableQty());
        assertEquals(3, trace.salesHistory().size());

        String ownerToken = jwtTokenProvider.generateToken(ownerId, "owner-an@victorysports.in",
                List.of(RoleCode.ROLE_SHOP_OWNER));
        mockMvc.perform(get("/api/v1/analytics/summary").header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.discountLeakage").value(1500.00))
                .andExpect(jsonPath("$.totalCommittedVendorSpend").value(30000.00))
                .andExpect(jsonPath("$.totalDamageLossInr").value(2000.00));
    }
}
