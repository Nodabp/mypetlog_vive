package com.mypetlog.mypetlogapi.insurance.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/** Contract of /api/user/pets/{petId}/insurance-policies. Policy names typed by the owner are returned to the owner only. */
public final class InsurancePolicyDTO {
    private InsurancePolicyDTO() {}

    /**
     * Create/update body. Registered product: send productId (names are ignored). Free-form: send productName (insurerName optional).
     *
     * @param coverageCodes covered coverage item codes; omitted (null) = defaults of the registered product on create, unchanged on update
     */
    public record PolicyRequest(
            Long productId,
            @Size(max = 100) String insurerName,
            @Size(max = 100) String productName,
            @NotNull LocalDate startDate,
            List<@Size(max = 50) String> coverageCodes) {}

    public record CoverageRefDTO(String code, String name) {}

    /**
     * @param productName     catalog name for a registered product, otherwise the name the owner typed
     * @param waitingEndsOn   start date + waiting days; null when unknown (free-form policy or no waiting period on the terms)
     * @param waitingUnknown  true for an ACTIVE policy whose waiting period cannot be known
     * @param inWaitingPeriod true while the waiting period of a registered product has not ended yet
     */
    public record PolicyDTO(Long id, Long productId, boolean registeredProduct, String insurerName, String productName,
                            String status, LocalDate startDate, LocalDate endedOn, List<CoverageRefDTO> coverages,
                            LocalDate waitingEndsOn, boolean waitingUnknown, boolean inWaitingPeriod) {}

    /** Registered product choice for the form, with its default covered items and waiting period (null = not stated). */
    public record ProductOptionDTO(Long productId, String name, String providerName, List<String> coverageCodes,
                                   Integer waitingPeriodDays) {}

    public record PolicyListDTO(List<PolicyDTO> policies, List<CoverageRefDTO> coverageOptions, List<ProductOptionDTO> productOptions) {}
}
