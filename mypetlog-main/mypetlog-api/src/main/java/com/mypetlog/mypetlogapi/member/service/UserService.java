package com.mypetlog.mypetlogapi.member.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.embed.Address;
import com.mypetlog.entity.user.*;
import com.mypetlog.mypetlogapi.member.dto.AgreementDTO;
import com.mypetlog.mypetlogapi.pet.service.PetService;
import com.mypetlog.mypetlogapi.member.dto.AddressDTO;
import com.mypetlog.mypetlogapi.member.dto.SignUpRequest;
import com.mypetlog.mypetlogapi.repository.loginRepository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.HashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UsersRepository usersRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final TermsAgreementRepository termsAgreementRepository;
    private final UserAddressRepository userAddressRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void signUp(SignUpRequest request) {

        Set<String> codes = new HashSet<>();
        Set<String> accepted = new HashSet<>();
        if (request.getTermsAgreements() == null) throw new CustomException(ErrorCode.INVALID_INPUT);
        for (AgreementDTO agreement : request.getTermsAgreements()) {
            if (agreement == null || agreement.getTermCode() == null
                    || !Set.of("TERMS001", "TERMS002", "TERMS003").contains(agreement.getTermCode())
                    || !codes.add(agreement.getTermCode()) || agreement.getAgreed() == null) {
                throw new CustomException(ErrorCode.INVALID_INPUT);
            }
            if (Boolean.TRUE.equals(agreement.getAgreed())) accepted.add(agreement.getTermCode());
        }
        if (!accepted.containsAll(Set.of("TERMS001", "TERMS002"))) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        if (usersRepository.existsByEmail(request.getEmail())) {
            throw new CustomException(ErrorCode.EMAIL_DUPLICATED);
        }

        String hashedPassword = passwordEncoder.encode(request.getPassword());

        Users user = toUser(request, hashedPassword);
        usersRepository.save(user);

        Role userRole = roleRepository.findByCode("USER")
                .orElseThrow(() -> new CustomException(ErrorCode.ROLE_NOT_FOUND));

        UserRole ur = UserRole.builder()
                .users(user)
                .role(userRole)
                .build();
        userRoleRepository.save(ur);

        if (request.getTermsAgreements() != null) {
            for (AgreementDTO agreement : request.getTermsAgreements()) {
                TermsAgreement ta = TermsAgreement.builder()
                        .users(user)
                        .termCode(agreement.getTermCode())
                        .version("v1.0")
                        .agreed(Boolean.TRUE.equals(agreement.getAgreed()))
                        .build();
                termsAgreementRepository.save(ta);
            }
        }

        if (request.getAddress() != null) {
            UserAddress userAddress = toUserAddress(request, user);
            userAddressRepository.save(userAddress);
        }
    }

    private Users toUser(SignUpRequest request, String hashedPassword) {
        return Users.builder()
                .email(request.getEmail())
                .passwordHash(hashedPassword)
                .nickname(request.getNickname())
                .birthDate(request.getBirthDate())
                .gender(request.getGender())
                .enabled(true)
                .locked(false)
                .build();
    }

    private Address toAddress(AddressDTO dto) {
        String street = dto.getStreet();
        if (dto.getDetail() != null && !dto.getDetail().isEmpty()) {
            street += " " + dto.getDetail();
        }
        return Address.builder()
                .zipCode(dto.getZipCode())
                .country(dto.getCountry())
                .state(dto.getState())
                .city(dto.getCity())
                .street(street)
                .build();
    }

    private UserAddress toUserAddress(SignUpRequest request, Users user) {
        Address address = toAddress(request.getAddress());
        return UserAddress.builder()
                .user(user)
                .address(address)
                .receiverName(request.getReceiverName())
                .receiverPhone(request.getReceiverPhone())
                .deliveryMemo(request.getDeliveryMemo())
                .isDefault(Boolean.TRUE.equals(request.getIsDefault()))
                .build();
    }
}
