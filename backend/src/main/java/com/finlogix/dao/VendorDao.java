package com.finlogix.dao;

import com.finlogix.beans.Vendor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Data access contract for {@code vendors}.
 */
public interface VendorDao {

    Vendor create(Vendor vendor);

    Vendor update(Vendor vendor);

    Optional<Vendor> findById(UUID vendorId);

    Optional<Vendor> findByGstin(String gstin);

    Optional<Vendor> findByPhone(String phone);

    List<Vendor> findAll(boolean activeOnly);

    boolean existsById(UUID vendorId);
}
