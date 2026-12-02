package com.finlogix.dao;

import com.finlogix.beans.ShopPolicy;

import java.util.Optional;

/**
 * Data access contract for the singleton {@code shop_policies} table.
 */
public interface ShopPolicyDao {

    Optional<ShopPolicy> findSingleton();

    ShopPolicy save(ShopPolicy policy);

    ShopPolicy updateSingleton(ShopPolicy policy);
}
