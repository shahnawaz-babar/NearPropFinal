package com.nearprop.repository;

import com.nearprop.entity.Role;
import com.nearprop.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByMobileNumber(String mobileNumber);
    Optional<User> findByEmail(String email);
    Optional<User> findByPermanentId(String permanentId);
    boolean existsByMobileNumber(String mobileNumber);
    boolean existsByEmail(String email);
    boolean existsByPermanentId(String permanentId);
    
    // Added method to find user by username (using mobile number as username)
    default Optional<User> findByUsername(String username) {
        return findByMobileNumber(username);
    }
    
    @Query("SELECT u FROM User u JOIN u.roles r WHERE r = :role")
    List<User> findAllByRole(Role role);
    
    @Query("SELECT u FROM User u JOIN u.roles r WHERE r = :role AND u.district = :district")
    List<User> findAllByRoleAndDistrict(Role role, String district);
    
    @Query("SELECT COUNT(u) > 0 FROM User u JOIN u.roles r WHERE r = :role AND u.district = :district")
    boolean existsByRoleAndDistrict(Role role, String district);

    @Query("SELECT u FROM User u WHERE u.district IN :districts")
    List<User> findByDistrictIn(@Param("districts") List<String> districts);

    List<User> findByDistrictId(Long districtId);
    
    @Query("SELECT u FROM User u WHERE u.districtId IN :districtIds")
    List<User> findByDistrictIdIn(@Param("districtIds") List<Long> districtIds);
} 