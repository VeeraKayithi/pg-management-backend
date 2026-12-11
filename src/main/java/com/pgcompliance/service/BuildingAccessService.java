package com.pgcompliance.service;

import com.pgcompliance.entity.User;

import java.util.Set;

public interface BuildingAccessService {

    User getCurrentUser();

    boolean isSuperAdmin();

    Set<Long> getAccessibleBuildingIds();

    boolean hasBuildingAccess(Long buildingId);

    void validateReadAccess(Long buildingId);

    void validateWriteAccess(Long buildingId);

    void validateSuperAdminAccess();
}