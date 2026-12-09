package com.finlogix.procurement.repository.impl;

import com.finlogix.common.enums.ReliabilityStatus;
import com.finlogix.common.util.MoneyUtils;
import com.finlogix.procurement.dto.VendorReliabilityDto;
import com.finlogix.procurement.repository.VendorReliabilityRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Native SQL implementation querying {@code v_vendor_reliability}.
 */
@Repository
@Transactional(readOnly = true)
public class VendorReliabilityRepositoryImpl implements VendorReliabilityRepository {

    private static final String BASE_SELECT = """
            SELECT
                vendor_id,
                legal_name,
                delivered_orders,
                avg_late_days,
                on_time_rate_pct,
                defect_rate_pct,
                total_damage_loss_inr,
                reliability_status
            FROM v_vendor_reliability
            """;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Optional<VendorReliabilityDto> findByVendorId(UUID vendorId) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager
                .createNativeQuery(BASE_SELECT + " WHERE vendor_id = :vendorId")
                .setParameter("vendorId", vendorId)
                .getResultList();
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(mapRow(rows.get(0)));
    }

    @Override
    public List<VendorReliabilityDto> findAll() {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager
                .createNativeQuery(BASE_SELECT
                        + " ORDER BY reliability_status ASC, on_time_rate_pct DESC, legal_name ASC")
                .getResultList();
        return rows.stream().map(VendorReliabilityRepositoryImpl::mapRow).toList();
    }

    private static VendorReliabilityDto mapRow(Object[] row) {
        UUID vendorId = row[0] instanceof UUID uuid ? uuid : UUID.fromString(row[0].toString());
        String legalName = row[1].toString();
        long deliveredOrders = ((Number) row[2]).longValue();
        BigDecimal avgLateDays = toBigDecimal(row[3]).setScale(1, RoundingMode.HALF_UP);
        BigDecimal onTimeRatePct = MoneyUtils.scale(toBigDecimal(row[4]));
        BigDecimal defectRatePct = MoneyUtils.scale(toBigDecimal(row[5]));
        BigDecimal totalDamageLossInr = MoneyUtils.scale(toBigDecimal(row[6]));
        ReliabilityStatus status = ReliabilityStatus.valueOf(row[7].toString());
        return new VendorReliabilityDto(vendorId, legalName, deliveredOrders, avgLateDays, onTimeRatePct,
                defectRatePct, totalDamageLossInr, status);
    }

    private static BigDecimal toBigDecimal(Object val) {
        if (val == null) {
            return BigDecimal.ZERO;
        }
        if (val instanceof BigDecimal bd) {
            return bd;
        }
        return new BigDecimal(val.toString());
    }
}
