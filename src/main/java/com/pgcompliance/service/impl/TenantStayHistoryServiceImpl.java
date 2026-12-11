package com.pgcompliance.service.impl;

import com.pgcompliance.dto.TenantStayHistoryDto;
import com.pgcompliance.service.TenantStayHistoryService;
import com.pgcompliance.service.BuildingAccessService;
import com.pgcompliance.entity.RoomTransferHistory;
import com.pgcompliance.entity.Tenant;
import com.pgcompliance.entity.TenantStay;
import com.pgcompliance.exception.ResourceNotFoundException;
import com.pgcompliance.repository.RoomTransferHistoryRepository;
import com.pgcompliance.repository.TenantRepository;
import com.pgcompliance.repository.TenantStayRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class TenantStayHistoryServiceImpl implements TenantStayHistoryService {
        private final TenantRepository tenantRepository;
        private final TenantStayRepository stayRepository;
        private final RoomTransferHistoryRepository transferRepository;
        private final BuildingAccessService buildingAccessService;

        @Override
        @Transactional(readOnly = true)
        public List<TenantStayHistoryDto> getHistory(Long tenantId) {
                Tenant tenant = tenantRepository.findById(tenantId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Tenant not found with id: " + tenantId));

                if (tenant.getRoom() == null) {
                        throw new ResourceNotFoundException("Tenant has no assigned room");
                }

                buildingAccessService.validateReadAccess(
                                tenant.getRoom().getBuilding().getBuildingId());

                boolean superAdmin = buildingAccessService.isSuperAdmin();

                Set<Long> allowedBuildingIds = superAdmin
                                ? null
                                : buildingAccessService.getAccessibleBuildingIds();

                return stayRepository
                                .findByTenantTenantIdOrderByJoiningDateDescStayIdDesc(tenantId)
                                .stream()
                                .filter(stay -> superAdmin || allowedBuildingIds.contains(
                                                stay.getRoom().getBuilding().getBuildingId()))
                                .map(stay -> toDto(stay, allowedBuildingIds))
                                .toList();
        }

        private TenantStayHistoryDto toDto(
                        TenantStay stay,
                        Set<Long> allowedBuildingIds) {

                List<TenantStayHistoryDto.Transfer> transfers = transferRepository
                                .findByStayStayIdOrderByTransferredAtAscTransferIdAsc(
                                                stay.getStayId())
                                .stream()
                                .filter(transfer -> allowedBuildingIds == null
                                                || accessibleTransfer(transfer, allowedBuildingIds))
                                .map(t -> new TenantStayHistoryDto.Transfer(
                                                t.getTransferId(),
                                                t.getFromRoom().getRoomId(),
                                                t.getFromRoom().getRoomNumber(),
                                                t.getToRoom().getRoomId(),
                                                t.getToRoom().getRoomNumber(),
                                                t.getTransferredAt()))
                                .toList();

                return new TenantStayHistoryDto(
                                stay.getStayId(),
                                stay.getJoiningDate(),
                                stay.getLeavingDate(),
                                stay.getStayStatus().name(),
                                stay.getRoom().getRoomId(),
                                stay.getRoom().getRoomNumber(),
                                stay.getRoom().getBuilding().getBuildingName(),
                                stay.getStayStatus() == TenantStay.StayStatus.COMPLETED
                                                && stay.getLeavingDate() == null,
                                transfers);
        }

        private boolean accessibleTransfer(
                        RoomTransferHistory transfer,
                        Set<Long> allowedBuildingIds) {

                Long fromBuildingId = transfer.getFromRoom().getBuilding().getBuildingId();

                Long toBuildingId = transfer.getToRoom().getBuilding().getBuildingId();

                return allowedBuildingIds.contains(fromBuildingId)
                                && allowedBuildingIds.contains(toBuildingId);
        }
}
