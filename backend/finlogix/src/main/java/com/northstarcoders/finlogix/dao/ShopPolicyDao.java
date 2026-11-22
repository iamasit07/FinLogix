package com.northstarcoders.finlogix.dao;

import com.northstarcoders.finlogix.model.ShopPolicy;

public interface ShopPolicyDao {
    ShopPolicy getPolicy();
    ShopPolicy updatePolicy(ShopPolicy policy, long updatedByUserId);
}
