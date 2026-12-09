package com.finlogix.analytics.controller;

import com.finlogix.analytics.dto.AnalyticsSummaryDto;
import com.finlogix.analytics.dto.CategoryValuationDto;
import com.finlogix.analytics.dto.CustomerCreditAuditDto;
import com.finlogix.analytics.dto.SkuTraceabilityDto;
import com.finlogix.analytics.dto.SkuUnitEconomicsDto;
import com.finlogix.analytics.dto.VendorSpendDto;
import com.finlogix.analytics.service.AnalyticsService;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.RequireRoles;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public REST controller exposing executive analytics summaries, SKU
 * traceability, and RFC-4180 CSV downloads.
 */
@RestController
@RequestMapping("/api/v1/analytics")
@RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT})
public class AnalyticsController {

    private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/summary")
    public ResponseEntity<AnalyticsSummaryDto> getSummary(ActorContext actor) {
        return ResponseEntity.ok(analyticsService.getAnalyticsSummary(actor));
    }

    @GetMapping("/categories")
    public ResponseEntity<List<CategoryValuationDto>> getCategories(ActorContext actor) {
        return ResponseEntity.ok(analyticsService.getCategoryValuations(actor));
    }

    @GetMapping("/skus")
    public ResponseEntity<List<SkuUnitEconomicsDto>> getSkus(ActorContext actor) {
        return ResponseEntity.ok(analyticsService.getSkuUnitEconomics(actor));
    }

    @GetMapping("/vendors")
    public ResponseEntity<List<VendorSpendDto>> getVendorSpend(ActorContext actor) {
        return ResponseEntity.ok(analyticsService.getVendorSpendBreakdown(actor));
    }

    @GetMapping("/customers/credit-audit")
    public ResponseEntity<List<CustomerCreditAuditDto>> getCustomerCreditAudit(ActorContext actor) {
        return ResponseEntity.ok(analyticsService.getCustomerCreditAudits(actor));
    }

    @GetMapping("/products/{productId}/traceability")
    public ResponseEntity<SkuTraceabilityDto> getSkuTraceability(@PathVariable UUID productId, ActorContext actor) {
        return ResponseEntity.ok(analyticsService.getSkuTraceability(productId, actor));
    }

    @GetMapping("/export/csv")
    public ResponseEntity<String> exportCsv(ActorContext actor) {
        String csv = analyticsService.exportSkuUnitEconomicsCsv(actor);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(TEXT_CSV_UTF8);
        headers.setContentDisposition(
                ContentDisposition.attachment().filename("finlogix-sku-unit-economics.csv").build());
        return ResponseEntity.ok().headers(headers).body(csv);
    }
}
