package com.nearprop.controller;

import com.nearprop.advertisement.dto.AdvertisementDto;
import com.nearprop.dto.ApiResponse;
import com.nearprop.dto.CreatePropertyDto;
import com.nearprop.dto.PropertyDto;
import com.nearprop.dto.PropertyFormDto;
import com.nearprop.dto.DeveloperPropertyFormDto;
import com.nearprop.entity.PropertyStatus;
import com.nearprop.entity.PropertyType;
import com.nearprop.entity.User;
import com.nearprop.entity.Role;
import com.nearprop.advertisement.service.PropertyAdvertisementService;
import com.nearprop.service.PropertyService;
import com.nearprop.exception.BadRequestException;
import com.nearprop.exception.ResourceNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

@RestController
@RequestMapping("/properties")
@RequiredArgsConstructor
@Slf4j
public class PropertyController {

    private final PropertyService propertyService;
    private final PropertyAdvertisementService propertyAdvertisementService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADVISOR', 'SELLER', 'ADMIN')")
    public ResponseEntity<PropertyDto> createProperty(
            @Valid @RequestBody CreatePropertyDto propertyDto,
            @AuthenticationPrincipal User currentUser) {
        PropertyDto createdProperty = propertyService.createProperty(propertyDto, currentUser.getId());
        return new ResponseEntity<>(createdProperty, HttpStatus.CREATED);
    }
    
    @PostMapping(value = "/form", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADVISOR', 'SELLER', 'ADMIN')")
    public ResponseEntity<PropertyDto> createPropertyWithForm(
            @Valid @ModelAttribute PropertyFormDto propertyFormDto,
            @RequestParam(value = "images", required = false) List<MultipartFile> images,
            @RequestParam(value = "video", required = false) MultipartFile videoFile,
            @AuthenticationPrincipal User currentUser) {
        PropertyDto createdProperty = propertyService.createPropertyFromForm(propertyFormDto, images, videoFile, currentUser.getId());
        return new ResponseEntity<>(createdProperty, HttpStatus.CREATED);
    }

    @PostMapping(value = "/developer-form", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('DEVELOPER')")
    public ResponseEntity<PropertyDto> createDeveloperPropertyWithForm(
            @Valid @ModelAttribute DeveloperPropertyFormDto propertyFormDto,
            @RequestParam(value = "images", required = false) List<MultipartFile> images,
            @RequestParam(value = "video", required = false) MultipartFile videoFile,
            @AuthenticationPrincipal User currentUser) {
        
        // Verify user has developer role
        if (!currentUser.getRoles().contains(Role.DEVELOPER)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(null);
        }
        
        PropertyDto createdProperty = propertyService.createDeveloperPropertyFromForm(propertyFormDto, images, videoFile, currentUser.getId());
        return new ResponseEntity<>(createdProperty, HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADVISOR', 'SELLER', 'ADMIN')")
    public ResponseEntity<PropertyDto> updateProperty(
            @PathVariable("id") Long propertyId,
            @Valid @RequestBody CreatePropertyDto propertyDto,
            @AuthenticationPrincipal User currentUser) {
        PropertyDto updatedProperty = propertyService.updateProperty(propertyId, propertyDto, currentUser.getId());
        return ResponseEntity.ok(updatedProperty);
    }
    
    @PutMapping(value = "/{id}/form", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADVISOR', 'SELLER', 'ADMIN')")
    public ResponseEntity<PropertyDto> updatePropertyWithForm(
            @PathVariable("id") Long propertyId,
            @Valid @ModelAttribute PropertyFormDto propertyFormDto,
            @RequestParam(value = "images", required = false) List<MultipartFile> images,
            @RequestParam(value = "video", required = false) MultipartFile videoFile,
            @AuthenticationPrincipal User currentUser) {
        PropertyDto updatedProperty = propertyService.updatePropertyFromForm(propertyId, propertyFormDto, images, videoFile, currentUser.getId());
        return ResponseEntity.ok(updatedProperty);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PropertyDto> getProperty(
            @PathVariable("id") Long propertyId,
            @AuthenticationPrincipal User currentUser) {
        PropertyDto property = propertyService.getProperty(propertyId);
        
        // Check if property requires special access (not active/approved or no subscription)
        if (property.getRequiresSpecialAccess() != null && property.getRequiresSpecialAccess()) {
            // Only allow access to the owner or admin
            boolean isOwner = currentUser != null && property.getOwner() != null && 
                             currentUser.getId().equals(property.getOwner().getId());
            boolean isAdmin = currentUser != null && currentUser.getRoles().contains(com.nearprop.entity.Role.ADMIN);
            
            if (!isOwner && !isAdmin) {
                // Return 404 instead of 403 to avoid revealing the property exists
                throw new ResourceNotFoundException("Property not found with id: " + propertyId);
            }
        }
        
        return ResponseEntity.ok(property);
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<PropertyDto>>> getAllProperties(
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam(required = false) Double radius) {
        List<PropertyDto> properties = propertyService.getAllPropertiesWithoutPagination(latitude, longitude, radius);
        return ResponseEntity.ok(ApiResponse.success("Properties retrieved successfully", properties));
    }

    @GetMapping("/featured")
    public ResponseEntity<ApiResponse<List<PropertyDto>>> getFeaturedProperties() {
        List<PropertyDto> properties = propertyService.getFeaturedPropertiesWithoutPagination();
        return ResponseEntity.ok(ApiResponse.success("Featured properties retrieved successfully", properties));
    }

    @GetMapping("/my-properties")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<PropertyDto>>> getUserProperties(
            @AuthenticationPrincipal User currentUser) {
        List<PropertyDto> properties = propertyService.getUserPropertiesWithoutPagination(currentUser.getId());
        return ResponseEntity.ok(ApiResponse.success("User properties retrieved successfully", properties));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<PropertyDto>>> searchProperties(
            @RequestParam(required = false) PropertyType type,
            @RequestParam(required = false) PropertyStatus status,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Integer minBedrooms) {
        List<PropertyDto> properties = propertyService.searchPropertiesWithoutPagination(
                type, status, district, minPrice, maxPrice, minBedrooms);
        return ResponseEntity.ok(ApiResponse.success("Search results retrieved successfully", properties));
    }

    @DeleteMapping("/{propertyId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse> deleteProperty(
            @PathVariable Long propertyId,
            @AuthenticationPrincipal User currentUser) {
        propertyService.deleteProperty(propertyId, currentUser.getId());
        return ResponseEntity.ok(ApiResponse.success("Property deleted successfully"));
    }
    
    @DeleteMapping("/admin/{propertyId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse> adminDeleteProperty(
            @PathVariable Long propertyId) {
        try {
            boolean deleted = propertyService.adminDeleteProperty(propertyId);
            if (deleted) {
                Map<String, Object> data = new HashMap<>();
                data.put("propertyId", propertyId);
                data.put("deleted", true);
                return ResponseEntity.ok(ApiResponse.success("Property deleted successfully by admin", data));
            } else {
                Map<String, Object> data = new HashMap<>();
                data.put("propertyId", propertyId);
                data.put("deleted", false);
                data.put("reason", "Failed to delete property. It may have dependencies in the database.");
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(ApiResponse.error("Failed to delete property"));
            }
        } catch (ResourceNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Property not found with ID: " + propertyId));
        } catch (Exception e) {
            log.error("Error deleting property: {}", e.getMessage(), e);
            Map<String, Object> data = new HashMap<>();
            data.put("propertyId", propertyId);
            data.put("error", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error("Failed to delete property: " + e.getMessage()));
        }
    }

    @PutMapping("/{propertyId}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PropertyDto> approveProperty(@PathVariable Long propertyId) {
        PropertyDto property = propertyService.approveProperty(propertyId);
        return ResponseEntity.ok(property);
    }

    @PutMapping("/{propertyId}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PropertyDto> rejectProperty(@PathVariable Long propertyId) {
        PropertyDto property = propertyService.rejectProperty(propertyId);
        return ResponseEntity.ok(property);
    }
    
    @PutMapping("/{propertyId}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PropertyDto> deactivateProperty(@PathVariable Long propertyId) {
        PropertyDto property = propertyService.deactivateProperty(propertyId);
        return ResponseEntity.ok(property);
    }
    
    @PutMapping("/{propertyId}/hold")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PropertyDto> holdProperty(@PathVariable Long propertyId) {
        PropertyDto property = propertyService.holdProperty(propertyId);
        return ResponseEntity.ok(property);
    }
    
    @PutMapping("/{propertyId}/block")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PropertyDto> blockProperty(
            @PathVariable Long propertyId,
            @RequestParam(required = false) String reason) {
        PropertyDto property = propertyService.blockProperty(propertyId, reason);
        return ResponseEntity.ok(property);
    }
    
    @PutMapping("/{propertyId}/unblock")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PropertyDto> unblockProperty(@PathVariable Long propertyId) {
        PropertyDto property = propertyService.unblockProperty(propertyId);
        return ResponseEntity.ok(property);
    }

    @PutMapping("/{propertyId}/featured")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PropertyDto> markFeatured(
            @PathVariable Long propertyId,
            @RequestParam boolean featured) {
        PropertyDto property = propertyService.markFeatured(propertyId, featured);
        return ResponseEntity.ok(property);
    }

    @GetMapping("/districts")
    public ResponseEntity<List<String>> getAllDistricts() {
        List<String> districts = propertyService.getAllDistricts();
        return ResponseEntity.ok(districts);
    }

    @GetMapping("/states")
    
    public ResponseEntity<List<String>> getAllStates() {
        List<String> states = propertyService.getAllStates();
        return ResponseEntity.ok(states);
    }

    @GetMapping("/districts-by-state/{state}")
    public ResponseEntity<List<String>> getDistrictsByState(@PathVariable String state) {
        List<String> districts = propertyService.getDistrictsByState(state);
        return ResponseEntity.ok(districts);
    }

    @GetMapping("/stats/by-type")
    public ResponseEntity<Map<PropertyType, Long>> getPropertyCountByType() {
        Map<PropertyType, Long> stats = propertyService.getPropertyCountByType();
        return ResponseEntity.ok(stats);
    }

    @GetMapping("/stats/by-district")
    public ResponseEntity<Map<String, Long>> getPropertyCountByDistrict() {
        Map<String, Long> stats = propertyService.getPropertyCountByDistrict();
        return ResponseEntity.ok(stats);
    }

    @GetMapping("/admin/pending")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<PropertyDto>>> getPendingApprovalProperties() {
        List<PropertyDto> properties = propertyService.getPendingApprovalPropertiesWithoutPagination();
        return ResponseEntity.ok(ApiResponse.success("Pending approval properties retrieved successfully", properties));
    }
    
    // New endpoints for advertisements
    
    @GetMapping("/{id}/advertisements")
    public ResponseEntity<List<AdvertisementDto>> getAdvertisementsForProperty(
            @PathVariable("id") Long propertyId,
            @RequestParam(defaultValue = "3") int limit) {
        List<AdvertisementDto> advertisements = propertyAdvertisementService.getAdvertisementsForProperty(propertyId, limit);
        return ResponseEntity.ok(advertisements);
    }
    
    @GetMapping("/advertisements/nearby")
    public ResponseEntity<List<AdvertisementDto>> getAdvertisementsNearLocation(
            @RequestParam Double latitude,
            @RequestParam Double longitude,
            @RequestParam(defaultValue = "3") int limit) {
        List<AdvertisementDto> advertisements = propertyAdvertisementService.getAdvertisementsForLocation(latitude, longitude, limit);
        return ResponseEntity.ok(advertisements);
    }
    
    @GetMapping("/advertisements/district/{districtName}")
    public ResponseEntity<List<AdvertisementDto>> getAdvertisementsForDistrict(
            @PathVariable String districtName,
            @RequestParam(defaultValue = "3") int limit) {
        List<AdvertisementDto> advertisements = propertyAdvertisementService.getAdvertisementsForDistrict(districtName, limit);
        return ResponseEntity.ok(advertisements);
    }

    @PutMapping("/{id}/activate")
    @PreAuthorize("hasAnyRole('ADVISOR', 'SELLER', 'ADMIN')")
    public ResponseEntity<PropertyDto> activateProperty(
            @PathVariable("id") Long propertyId,
            @RequestParam("subscriptionId") Long subscriptionId,
            @RequestParam("expiryDate") String expiryDateStr,
            @AuthenticationPrincipal User currentUser) {
        
        LocalDateTime expiryDate = LocalDateTime.parse(expiryDateStr);
        PropertyDto property = propertyService.activateProperty(propertyId, currentUser.getId(), subscriptionId, expiryDate);
        return ResponseEntity.ok(property);
    }

    @GetMapping("/by-id/{permanentId}")
    public ResponseEntity<PropertyDto> getPropertyByPermanentId(
            @PathVariable("permanentId") String permanentId,
            @AuthenticationPrincipal User currentUser) {
        PropertyDto property = propertyService.getPropertyByPermanentId(permanentId);
        
        // Check if property requires special access (not active/approved or no subscription)
        if (property.getRequiresSpecialAccess() != null && property.getRequiresSpecialAccess()) {
            // Only allow access to the owner or admin
            boolean isOwner = currentUser != null && property.getOwner() != null && 
                             currentUser.getId().equals(property.getOwner().getId());
            boolean isAdmin = currentUser != null && currentUser.getRoles().contains(com.nearprop.entity.Role.ADMIN);
            
            if (!isOwner && !isAdmin) {
                // Return 404 instead of 403 to avoid revealing the property exists
                throw new ResourceNotFoundException("Property not found with permanent ID: " + permanentId);
            }
        }
        
        return ResponseEntity.ok(property);
    }
    
    @PutMapping("/{id}/activate-with-subscription")
    @PreAuthorize("hasAnyRole('ADVISOR', 'SELLER', 'ADMIN')")
    public ResponseEntity<PropertyDto> activatePropertyWithSubscription(
            @PathVariable("id") Long propertyId,
            @RequestParam("subscriptionId") Long subscriptionId,
            @AuthenticationPrincipal User currentUser) {
        
        PropertyDto property = propertyService.activatePropertyWithSubscription(propertyId, subscriptionId);
        return ResponseEntity.ok(property);
    }

    @PutMapping("/{id}/update-stock")
    @PreAuthorize("hasAnyRole('ADMIN', 'SELLER', 'DEVELOPER')")
    public PropertyDto updatePropertyStock(
            @PathVariable Long id,
            @RequestParam Integer stock,
            @AuthenticationPrincipal User currentUser) {
        Long userId = currentUser.getId();
        return propertyService.updatePropertyStock(id, stock, userId);
    }
    
    @PreAuthorize("hasAnyRole('ADMIN', 'DEVELOPER')")
    @PutMapping("/{id}/update-developer-details")
    public PropertyDto updateDeveloperPropertyDetails(
            @PathVariable Long id,
            @RequestParam(required = false) String unitType,
            @RequestParam(required = false) Integer unitCount,
            @RequestParam(required = false) Integer stock,
            @AuthenticationPrincipal User currentUser) {
        Long userId = currentUser.getId();
        return propertyService.updateDeveloperPropertyDetails(id, unitType, unitCount, stock, userId);
    }
} 