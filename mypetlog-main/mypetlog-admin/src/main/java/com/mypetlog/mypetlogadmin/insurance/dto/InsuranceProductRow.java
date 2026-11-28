package com.mypetlog.mypetlogadmin.insurance.dto;

import com.mypetlog.entity.insurance.ReviewStatus;
import com.mypetlog.entity.insurance.TargetSpecies;

import java.time.LocalDate;

public record InsuranceProductRow(Long id, String name, String providerName, ReviewStatus status,
                                  boolean active, TargetSpecies targetSpecies,
                                  LocalDate sourceCheckedAt, long daysSinceChecked, boolean stale) {
}
