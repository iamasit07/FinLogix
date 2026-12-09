package com.finlogix.authpolicy.service;

import com.finlogix.authpolicy.dto.ShopPolicyResponse;
import com.finlogix.authpolicy.dto.UpdateShopPolicyRequest;
import com.finlogix.common.dto.internal.InternalPolicySnapshotDto;
import com.finlogix.common.security.ActorContext;

/**
 * Singleton {@code shop_policies} management operations.
 */
public interface ShopPolicyService {

    ShopPolicyResponse getPolicy();

    ShopPolicyResponse updatePolicy(UpdateShopPolicyRequest request, ActorContext actor);

    InternalPolicySnapshotDto getInternalPolicySnapshot();
}
