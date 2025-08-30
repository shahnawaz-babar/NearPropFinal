package com.nearprop.service.admin.impl;

import com.nearprop.dto.SubscriptionPlanDto;
import com.nearprop.dto.admin.CreateSubscriptionPlanDto;
import com.nearprop.entity.SubscriptionPlan;
import com.nearprop.entity.SubscriptionPlan.PlanType;
import com.nearprop.exception.ConflictException;
import com.nearprop.exception.InvalidInputException;
import com.nearprop.exception.ResourceNotFoundException;
import com.nearprop.repository.SubscriptionPlanRepository;
import com.nearprop.repository.SubscriptionRepository;
import com.nearprop.service.admin.SubscriptionPlanAdminService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionPlanAdminServiceImpl implements SubscriptionPlanAdminService {

    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final SubscriptionRepository subscriptionRepository;
    
    @Override
    @Transactional
    public SubscriptionPlanDto createSubscriptionPlan(CreateSubscriptionPlanDto createDto) {
        // Check if plan name already exists
        Optional<SubscriptionPlan> existingPlan = subscriptionPlanRepository.findByNameAndActiveTrue(createDto.getName());
        if (existingPlan.isPresent()) {
            throw new ConflictException("A subscription plan with this name already exists");
        }
        
        // // Set appropriate defaults for franchise plans
        if (createDto.getType() == PlanType.FRANCHISEE) {
            createDto.setMaxProperties(-1); // Unlimited
            createDto.setMaxTotalReels(-1); // Unlimited
            createDto.setMaxReelsPerProperty(-1); // Unlimited
            createDto.setDurationDays(365); // 1 year default for franchisees
        }
        
        // Create new plan
        SubscriptionPlan plan = SubscriptionPlan.builder()
                .name(createDto.getName())
                .description(createDto.getDescription())
                .type(createDto.getType())
                .price(createDto.getPrice())
                .marketingFee(createDto.getMarketingFee())
                .durationDays(createDto.getDurationDays())
                .maxProperties(createDto.getMaxProperties())
                .maxReelsPerProperty(createDto.getMaxReelsPerProperty())
                .maxTotalReels(createDto.getMaxTotalReels())
                .contentHideAfterDays(createDto.getContentHideAfterDays())
                .contentDeleteAfterDays(createDto.getContentDeleteAfterDays())
                .active(createDto.getActive())
                .build();
        
        SubscriptionPlan savedPlan = subscriptionPlanRepository.save(plan);
        log.info("Created new subscription plan: {}", savedPlan.getName());
        
        return mapToDto(savedPlan);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SubscriptionPlanDto> getAllSubscriptionPlans(Pageable pageable) {
        return subscriptionPlanRepository.findAll(pageable)
                .map(this::mapToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionPlanDto getSubscriptionPlanById(Long id) {
        SubscriptionPlan plan = findPlanById(id);
        return mapToDto(plan);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionPlanDto> getSubscriptionPlansByType(PlanType type) {
        return subscriptionPlanRepository.findByTypeAndActiveTrue(type).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public SubscriptionPlanDto updateSubscriptionPlan(Long id, CreateSubscriptionPlanDto updateDto) {
        SubscriptionPlan plan = findPlanById(id);
        
        // Check if we're trying to change the name to one that already exists
        if (!plan.getName().equals(updateDto.getName())) {
            Optional<SubscriptionPlan> existingPlan = subscriptionPlanRepository.findByNameAndActiveTrue(updateDto.getName());
            if (existingPlan.isPresent()) {
                throw new ConflictException("A subscription plan with this name already exists");
            }
        }
        
        // Check if trying to change a plan type that has active subscriptions
        if (plan.getType() != updateDto.getType()) {
            long activeSubscriptions = subscriptionRepository.countActiveByPlanId(id);
            if (activeSubscriptions > 0) {
                throw new InvalidInputException("Cannot change plan type while there are active subscriptions");
            }
        }
        
        // Update plan details, preserving existing values if not provided
        plan.setName(updateDto.getName());
        plan.setDescription(updateDto.getDescription());
        plan.setType(updateDto.getType());
        plan.setPrice(updateDto.getPrice());
        plan.setMarketingFee(updateDto.getMarketingFee());
        plan.setDurationDays(updateDto.getDurationDays());
        plan.setMaxProperties(updateDto.getMaxProperties() != null ? updateDto.getMaxProperties() : plan.getMaxProperties());
        plan.setMaxReelsPerProperty(updateDto.getMaxReelsPerProperty() != null ? updateDto.getMaxReelsPerProperty() : plan.getMaxReelsPerProperty());
        plan.setMaxTotalReels(updateDto.getMaxTotalReels() != null ? updateDto.getMaxTotalReels() : plan.getMaxTotalReels());
        plan.setContentHideAfterDays(updateDto.getContentHideAfterDays());
        plan.setContentDeleteAfterDays(updateDto.getContentDeleteAfterDays());
        plan.setActive(updateDto.getActive());
        
        SubscriptionPlan updatedPlan = subscriptionPlanRepository.save(plan);
        log.info("Updated subscription plan: {}", updatedPlan.getId());
        
        return mapToDto(updatedPlan);
    }

    @Override
    @Transactional
    public SubscriptionPlanDto setSubscriptionPlanActiveStatus(Long id, boolean active) {
        SubscriptionPlan plan = findPlanById(id);
        
        // If deactivating, check if there are active subscriptions
        if (!active && plan.isActive()) {
            long activeSubscriptions = subscriptionRepository.countActiveByPlanId(id);
            if (activeSubscriptions > 0) {
                throw new InvalidInputException("Cannot deactivate plan while there are active subscriptions");
            }
        }
        
        plan.setActive(active);
        SubscriptionPlan updatedPlan = subscriptionPlanRepository.save(plan);
        
        log.info("Set subscription plan {} active status to {}", id, active);
        return mapToDto(updatedPlan);
    }

    @Override
    @Transactional
    public void deleteSubscriptionPlan(Long id) {
        SubscriptionPlan plan = findPlanById(id);
        
        // Check if there are active subscriptions
        long activeSubscriptions = subscriptionRepository.countActiveByPlanId(id);
        if (activeSubscriptions > 0) {
            throw new InvalidInputException("Cannot delete plan while there are active subscriptions");
        }
        
        // Soft delete by setting active=false
        plan.setActive(false);
        subscriptionPlanRepository.save(plan);
        
        log.info("Deleted subscription plan: {}", id);
    }
    
    // Helper methods
    
    private SubscriptionPlan findPlanById(Long id) {
        return subscriptionPlanRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription plan not found with ID: " + id));
    }
    
    private SubscriptionPlanDto mapToDto(SubscriptionPlan plan) {
        return SubscriptionPlanDto.builder()
                .id(plan.getId())
                .name(plan.getName())
                .description(plan.getDescription())
                .type(plan.getType())
                .price(plan.getPrice())
                .marketingFee(plan.getMarketingFee())
                .durationDays(plan.getDurationDays())
                .maxProperties(plan.getMaxProperties())
                .maxReelsPerProperty(plan.getMaxReelsPerProperty())
                .maxTotalReels(plan.getMaxTotalReels())
                .contentHideAfterDays(plan.getContentHideAfterDays())
                .contentDeleteAfterDays(plan.getContentDeleteAfterDays())
                .active(plan.isActive())
                .createdAt(plan.getCreatedAt())
                .updatedAt(plan.getUpdatedAt())
                .hasUnlimitedProperties(plan.hasUnlimitedProperties())
                .hasUnlimitedReels(plan.hasUnlimitedReels())
                .build();
    }
} 