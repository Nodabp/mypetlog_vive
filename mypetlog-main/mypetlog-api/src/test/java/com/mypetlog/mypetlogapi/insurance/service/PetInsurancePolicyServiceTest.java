package com.mypetlog.mypetlogapi.insurance.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.insurance.*;
import com.mypetlog.entity.pet.Pet;
import com.mypetlog.mypetlogapi.insurance.dto.InsurancePolicyDTO.*;
import com.mypetlog.mypetlogapi.insurance.engine.CoverageGapCalculator;
import com.mypetlog.mypetlogapi.repository.insuranceRepository.*;
import com.mypetlog.mypetlogapi.repository.petRepository.PetAPIRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class PetInsurancePolicyServiceTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 28);

    private PetAPIRepository pets;
    private PetInsurancePolicyAPIRepository policies;
    private PetInsurancePolicyCoverageAPIRepository policyCoverages;
    private PetInsurancePolicyService service;
    private InsuranceProduct product;
    private CoverageItem patella;
    private CoverageItem dental;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        pets = mock(PetAPIRepository.class);
        policies = mock(PetInsurancePolicyAPIRepository.class);
        policyCoverages = mock(PetInsurancePolicyCoverageAPIRepository.class);
        CoverageItemAPIRepository coverageItems = mock(CoverageItemAPIRepository.class);
        InsuranceProductTermsAPIRepository terms = mock(InsuranceProductTermsAPIRepository.class);
        InsuranceProductCoverageAPIRepository productCoverages = mock(InsuranceProductCoverageAPIRepository.class);
        Clock fixed = Clock.fixed(Instant.parse("2026-11-28T03:00:00Z"), ZoneId.of("Asia/Seoul"));
        service = new PetInsurancePolicyService(pets, policies, policyCoverages, coverageItems, terms, productCoverages,
                new InsuranceClock(fixed));

        Pet pet = Pet.builder().name("뽀삐").build();
        pet.setId(1L);
        when(pets.findById(1L)).thenReturn(Optional.of(pet));
        product = InsuranceProduct.builder().name("가상 상품").providerName("가상보험사").build();
        product.setId(10L);
        patella = CoverageItem.builder().code("PATELLA").name("슬개골 탈구").build();
        patella.setId(100L);
        dental = CoverageItem.builder().code("DENTAL").name("치과 치료").build();
        dental.setId(101L);
        InsuranceProductTerms t = InsuranceProductTerms.builder().product(product).waitingPeriodDays(30)
                .reviewStatus(ReviewStatus.PUBLISHED).build();
        when(terms.findPublishedForCustomers()).thenReturn(List.of(t));
        when(terms.findByProductIds(anyCollection())).thenReturn(List.of(t));
        when(productCoverages.findActiveByProductIds(anyCollection())).thenReturn(List.of(
                InsuranceProductCoverage.builder().product(product).coverageItem(patella).build()));
        when(coverageItems.findByCodeInAndDeletedAtIsNull(any())).thenAnswer(inv -> ((Collection<String>) inv.getArgument(0))
                .stream().map(c -> c.equals("PATELLA") ? patella : c.equals("DENTAL") ? dental : null)
                .filter(Objects::nonNull).toList());
        when(policies.save(any())).thenAnswer(inv -> {
            PetInsurancePolicy p = inv.getArgument(0);
            p.setId(50L);
            return p;
        });
        when(policyCoverages.findAllByPolicyId(anyLong())).thenReturn(List.of());
    }

    private PetInsurancePolicy policy(PolicyStatus status, InsuranceProduct prod, LocalDate start) {
        PetInsurancePolicy p = PetInsurancePolicy.builder().pet(pets.findById(1L).orElseThrow()).product(prod)
                .productName(prod == null ? "내가 쓴 상품명" : null).insurerName(prod == null ? "내가 쓴 보험사" : null)
                .startDate(start).status(status).build();
        p.setId(50L);
        return p;
    }

    private static void assertCode(Throwable e, ErrorCode code) {
        assertThat(e).isInstanceOfSatisfying(CustomException.class, ce -> assertThat(ce.getErrorCode()).isEqualTo(code));
    }

    @Test
    void registeredProductDefaultsItsCoveredItemsAndIgnoresTypedNames() {
        PolicyDTO dto = service.create(1L, new PolicyRequest(10L, "무시될 이름", "무시될 상품", TODAY.minusDays(5), null));

        ArgumentCaptor<PetInsurancePolicyCoverage> saved = ArgumentCaptor.forClass(PetInsurancePolicyCoverage.class);
        verify(policyCoverages).save(saved.capture());
        assertThat(saved.getValue().getCoverageItem().getCode()).isEqualTo("PATELLA");
        ArgumentCaptor<PetInsurancePolicy> p = ArgumentCaptor.forClass(PetInsurancePolicy.class);
        verify(policies).save(p.capture());
        assertThat(p.getValue().getProduct()).isSameAs(product);
        assertThat(p.getValue().getProductName()).isNull();
        assertThat(p.getValue().getInsurerName()).isNull();
        assertThat(dto.registeredProduct()).isTrue();
        assertThat(dto.waitingEndsOn()).isEqualTo(TODAY.minusDays(5).plusDays(30));
        assertThat(dto.inWaitingPeriod()).isTrue();
    }

    @Test
    void userCanAdjustTheCoveredItemsOfARegisteredProduct() {
        service.create(1L, new PolicyRequest(10L, null, null, TODAY.minusDays(40), List.of("DENTAL")));

        ArgumentCaptor<PetInsurancePolicyCoverage> saved = ArgumentCaptor.forClass(PetInsurancePolicyCoverage.class);
        verify(policyCoverages).save(saved.capture());
        assertThat(saved.getValue().getCoverageItem().getCode()).isEqualTo("DENTAL");
    }

    @Test
    void freeFormPolicyKeepsTypedNamesAndHasUnknownWaitingPeriod() {
        PolicyDTO dto = service.create(1L, new PolicyRequest(null, " 직접  입력 보험사 ", "직접 입력 상품", TODAY.minusDays(5), List.of("PATELLA")));

        assertThat(dto.registeredProduct()).isFalse();
        assertThat(dto.insurerName()).isEqualTo("직접 입력 보험사");
        assertThat(dto.productName()).isEqualTo("직접 입력 상품");
        assertThat(dto.waitingEndsOn()).isNull();
        assertThat(dto.waitingUnknown()).isTrue();
    }

    @Test
    void invalidInputIsRejected() {
        assertThatThrownBy(() -> service.create(1L, new PolicyRequest(null, null, "  ", TODAY, List.of())))
                .satisfies(e -> assertCode(e, ErrorCode.INVALID_INPUT));
        assertThatThrownBy(() -> service.create(1L, new PolicyRequest(null, null, "상품", TODAY.plusDays(1), List.of())))
                .satisfies(e -> assertCode(e, ErrorCode.INVALID_INPUT));
        assertThatThrownBy(() -> service.create(1L, new PolicyRequest(999L, null, null, TODAY, null)))
                .satisfies(e -> assertCode(e, ErrorCode.INVALID_INPUT));
        assertThatThrownBy(() -> service.create(1L, new PolicyRequest(null, null, "상품", TODAY, List.of("NO_SUCH_CODE"))))
                .satisfies(e -> assertCode(e, ErrorCode.INVALID_INPUT));
    }

    @Test
    void endingMarksTheStatusAndASecondEndOrUpdateConflicts() {
        PetInsurancePolicy p = policy(PolicyStatus.ACTIVE, product, TODAY.minusDays(90));
        when(policies.findByIdAndPetId(50L, 1L)).thenReturn(Optional.of(p));

        PolicyDTO ended = service.end(1L, 50L);

        assertThat(ended.status()).isEqualTo("ENDED");
        assertThat(ended.endedOn()).isEqualTo(TODAY);
        assertThat(ended.inWaitingPeriod()).isFalse();
        assertThatThrownBy(() -> service.end(1L, 50L)).satisfies(e -> assertCode(e, ErrorCode.INSURANCE_POLICY_STATE_CONFLICT));
        assertThatThrownBy(() -> service.update(1L, 50L, new PolicyRequest(null, null, "상품", TODAY, null)))
                .satisfies(e -> assertCode(e, ErrorCode.INSURANCE_POLICY_STATE_CONFLICT));
    }

    @Test
    void policyOfAnotherPetIsNotFound() {
        when(policies.findByIdAndPetId(77L, 1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.end(1L, 77L)).satisfies(e -> assertCode(e, ErrorCode.INSURANCE_POLICY_NOT_FOUND));
    }

    @Test
    void activeViewsCarryWaitingEndForRegisteredAndNullForFreeForm() {
        PetInsurancePolicy registered = policy(PolicyStatus.ACTIVE, product, TODAY.minusDays(10));
        PetInsurancePolicy free = policy(PolicyStatus.ACTIVE, null, TODAY.minusDays(400));
        free.setId(51L);
        when(policies.findByPetIdAndStatus(1L, PolicyStatus.ACTIVE)).thenReturn(List.of(registered, free));
        when(policyCoverages.findActiveByPolicyIds(anyCollection())).thenReturn(List.of(
                PetInsurancePolicyCoverage.builder().policy(registered).coverageItem(patella).build(),
                PetInsurancePolicyCoverage.builder().policy(free).coverageItem(dental).build()));

        List<CoverageGapCalculator.PolicyView> views = service.activePolicyViews(1L);

        assertThat(views).hasSize(2);
        assertThat(views.get(0).waitingEndsOn()).isEqualTo(TODAY.minusDays(10).plusDays(30));
        assertThat(views.get(0).codes()).containsExactly("PATELLA");
        assertThat(views.get(1).waitingEndsOn()).isNull();
        assertThat(views.get(1).codes()).containsExactly("DENTAL");
    }

    @Test
    void endedPolicyIsNotPartOfTheGapInput() {
        when(policies.findByPetIdAndStatus(1L, PolicyStatus.ACTIVE)).thenReturn(List.of());
        assertThat(service.activePolicyViews(1L)).isEmpty();
        verify(policyCoverages, never()).findActiveByPolicyIds(any());
    }
}
