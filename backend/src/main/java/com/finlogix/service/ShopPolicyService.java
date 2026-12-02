package com.finlogix.service;

import com.finlogix.dto.ShopPolicyResponse;
import com.finlogix.dto.UpdateShopPolicyRequest;
import java.util.UUID;

/**
 * Service contract for reading and updating the singleton {@code shop_policies}
 * configuration.
 */
public interface ShopPolicyService {

    ShopPolicyResponse getPolicy();

    ShopPolicyResponse updatePolicy(UpdateShopPolicyRequest request, UUID actingUserId);
}
