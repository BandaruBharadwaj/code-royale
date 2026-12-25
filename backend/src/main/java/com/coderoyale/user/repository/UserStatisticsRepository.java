package com.coderoyale.user.repository;

import com.coderoyale.user.domain.UserStatistics;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserStatisticsRepository extends JpaRepository<UserStatistics, Long> {

}
