package com.mypetlog.mypetlogapi.member.service;

import com.mypetlog.common.core.error.CustomException;
import com.mypetlog.common.core.error.ErrorCode;
import com.mypetlog.entity.user.Users;
import com.mypetlog.entity.user.UserAddress;
import com.mypetlog.entity.embed.Address;
import com.mypetlog.mypetlogapi.member.dto.UserAddressRequest;
import com.mypetlog.mypetlogapi.member.dto.UserAddressResponse;
import com.mypetlog.mypetlogapi.repository.loginRepository.UserAddressRepository;
import com.mypetlog.mypetlogapi.repository.loginRepository.UsersRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserAddressService {

    private final UsersRepository userRepository;
    private final UserAddressRepository userAddressRepository;

    @Transactional(readOnly = true)
    public List<UserAddressResponse> getAddresses(Long userId) {
        return userAddressRepository.findByUserId(userId)
                .stream()
                .map(UserAddressResponse::from)
                .toList();
    }


    @Transactional(readOnly = true)
    public UserAddressResponse getDefaultAddress(Long userId) {
        return userAddressRepository.findByUserIdAndIsDefaultTrue(userId)
                .map(UserAddressResponse::from)
                .orElse(null);
    }


    @Transactional
    public void addAddress(Long userId, UserAddressRequest request) {
        Users user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        boolean makeDefault = Boolean.TRUE.equals(request.getIsDefault())
                || userAddressRepository.findByUserIdAndIsDefaultTrue(userId).isEmpty();
        if (makeDefault) {
            userAddressRepository.clearDefaultByUser(userId);
        }

        UserAddress newAddress = UserAddress.builder()
                .user(user)
                .address(Address.builder()
                        .city(request.getCity())
                        .state(request.getState())
                        .street(request.getStreet())
                        .zipCode(request.getZipCode())
                        .country(request.getCountry())
                        .build())
                .receiverName(request.getReceiverName())
                .receiverPhone(request.getReceiverPhone())
                .deliveryMemo(request.getDeliveryMemo())
                .isDefault(makeDefault)
                .build();

        userAddressRepository.save(newAddress);
    }

    @Transactional
    public void deleteAddress(Long userId, Long addressId) {
        UserAddress address = userAddressRepository.findByIdAndUser_Id(addressId, userId)
                .orElseThrow(() -> new CustomException(ErrorCode.ADDRESS_NOT_FOUND));
        if (Boolean.TRUE.equals(address.getIsDefault())) throw new CustomException(ErrorCode.INVALID_INPUT);
        userAddressRepository.delete(address);
    }

    @Transactional
    public void setDefault(Long userId, Long addressId) {
        UserAddress address = userAddressRepository.findByIdAndUser_Id(addressId, userId)
                .orElseThrow(() -> new CustomException(ErrorCode.ADDRESS_NOT_FOUND));

        if (Boolean.TRUE.equals(address.getIsDefault())) return;

        userAddressRepository.clearDefaultByUser(userId);
        address.setIsDefault(true);
    }
}
