package com.pgcompliance.dto;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class StaffAccountResponseDto {

  private Long userId;

  private String username;

  private String role;

  private Boolean active;

  private List<Long> buildingIds;

  private List<String> buildingNames;
}