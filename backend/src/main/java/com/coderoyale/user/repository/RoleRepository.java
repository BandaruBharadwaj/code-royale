package com.coderoyale.user.repository;

import java.util.Optional;

import com.coderoyale.user.domain.Role;
import com.coderoyale.user.domain.RoleName;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, Long> {

	Optional<Role> findByName(RoleName name);

}
