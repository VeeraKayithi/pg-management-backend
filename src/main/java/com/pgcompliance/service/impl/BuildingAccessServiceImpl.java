
package com.pgcompliance.service.impl;

import com.pgcompliance.constant.UserRole;
import com.pgcompliance.entity.User;
import com.pgcompliance.repository.UserRepository;
import com.pgcompliance.service.BuildingAccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BuildingAccessServiceImpl
    implements BuildingAccessService {

  private final UserRepository userRepository;

  @Override
  public User getCurrentUser() {

    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

    if (authentication == null
        || !authentication.isAuthenticated()
        || authentication instanceof AnonymousAuthenticationToken) {

      throw new AccessDeniedException(
          "User is not authenticated");
    }

    String username = authentication.getName();

    return userRepository.findByUsername(username)
        .orElseThrow(() -> new AccessDeniedException(
            "Logged-in user not found"));
  }

  @Override
  public boolean isSuperAdmin() {

    return getCurrentUser().getRole() == UserRole.ADMIN;
  }

  /**
   * Returns all building IDs assigned to the current staff user.
   *
   * Super Admin is not restricted by assignments.
   * For Super Admin, this method returns an empty set.
   */
  @Override
  @Transactional(readOnly = true)
  public Set<Long> getAccessibleBuildingIds() {

    User user = getCurrentUser();

    if (user.getRole() == UserRole.ADMIN) {
      return Set.of();
    }

    if (user.getRole() != UserRole.BUILDING_ADMIN
        && user.getRole() != UserRole.SUPERVISOR) {

      throw new AccessDeniedException(
          "You do not have permission to access building data");
    }

    Set<Long> buildingIds = user.getBuildings()
        .stream()
        .map(building -> building.getBuildingId())
        .collect(Collectors.toSet());

    if (buildingIds.isEmpty()) {

      throw new AccessDeniedException(
          "No buildings are assigned to this account");
    }

    return buildingIds;
  }

  /**
   * Checks whether the current user can access a building.
   */
  @Override
  @Transactional(readOnly = true)
  public boolean hasBuildingAccess(Long buildingId) {

    if (buildingId == null) {
      return false;
    }

    User user = getCurrentUser();

    if (user.getRole() == UserRole.ADMIN) {
      return true;
    }

    if (user.getRole() != UserRole.BUILDING_ADMIN
        && user.getRole() != UserRole.SUPERVISOR) {
      return false;
    }

    return user.getBuildings()
        .stream()
        .anyMatch(building -> building.getBuildingId().equals(buildingId));
  }

  /**
   * Read access:
   * ADMIN -> All buildings
   * BUILDING_ADMIN -> Assigned buildings
   * SUPERVISOR -> Assigned buildings
   */
  @Override
  @Transactional(readOnly = true)
  public void validateReadAccess(Long buildingId) {

    User user = getCurrentUser();

    if (user.getRole() == UserRole.ADMIN) {
      return;
    }

    if (user.getRole() != UserRole.BUILDING_ADMIN
        && user.getRole() != UserRole.SUPERVISOR) {

      throw new AccessDeniedException(
          "You do not have permission to access building data");
    }

    validateAssignedBuilding(user, buildingId);
  }

  /**
   * Only Super Admin can perform Super Admin operations.
   */
  @Override
  public void validateSuperAdminAccess() {

    User user = getCurrentUser();

    if (user.getRole() != UserRole.ADMIN) {

      throw new AccessDeniedException(
          "Only Super Admin can perform this operation");
    }
  }

  /**
   * Write access:
   * ADMIN -> All buildings
   * BUILDING_ADMIN -> Assigned buildings
   * SUPERVISOR -> No write access
   */
  @Override
  @Transactional(readOnly = true)
  public void validateWriteAccess(Long buildingId) {

    User user = getCurrentUser();

    if (user.getRole() == UserRole.ADMIN) {
      return;
    }

    if (user.getRole() != UserRole.BUILDING_ADMIN) {

      throw new AccessDeniedException(
          "You do not have permission to modify building data");
    }

    validateAssignedBuilding(user, buildingId);
  }

  private void validateAssignedBuilding(
      User user,
      Long buildingId) {

    if (buildingId == null) {

      throw new AccessDeniedException(
          "Building ID is required");
    }

    boolean assigned = user.getBuildings()
        .stream()
        .anyMatch(building -> building.getBuildingId().equals(buildingId));

    if (!assigned) {

      throw new AccessDeniedException(
          "You do not have access to this building");
    }
  }
}
