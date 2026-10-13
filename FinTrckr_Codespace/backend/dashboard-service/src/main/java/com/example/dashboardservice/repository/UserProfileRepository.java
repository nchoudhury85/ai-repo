package com.example.dashboardservice.repository;

import com.example.dashboardservice.model.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserProfileRepository extends JpaRepository<UserProfile, String> {
    // JpaRepository#count() already gives us total users — no custom query needed for that.
}
