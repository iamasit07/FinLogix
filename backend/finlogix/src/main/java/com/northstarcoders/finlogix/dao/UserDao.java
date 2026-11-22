package com.northstarcoders.finlogix.dao;

import com.northstarcoders.finlogix.model.User;
import com.northstarcoders.finlogix.model.enums.Role;
import com.northstarcoders.finlogix.model.enums.UserStatus;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface UserDao {
    User create(User user, Set<Role> roles);
    Optional<User> findById(long id);
    Optional<User> findByEmail(String email);
    List<User> findByStatus(UserStatus status);
    void updateStatus(long userId, UserStatus status);
    void replaceRoles(long userId, Set<Role> roles);
}
