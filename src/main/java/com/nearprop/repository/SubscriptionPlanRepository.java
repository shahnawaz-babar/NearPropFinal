package com.nearprop.repository;

import com.nearprop.entity.SubscriptionPlan;
import com.nearprop.entity.SubscriptionPlan.PlanType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionPlanRepository extends JpaRepository<SubscriptionPlan, Long> {
    
    List<SubscriptionPlan> findByTypeAndActiveTrue(PlanType type);
    
    Optional<SubscriptionPlan> findByNameAndActiveTrue(String name);
    
    List<SubscriptionPlan> findByActiveTrue();
} 