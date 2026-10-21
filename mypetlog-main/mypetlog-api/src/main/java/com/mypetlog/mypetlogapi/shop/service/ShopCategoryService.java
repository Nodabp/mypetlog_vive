package com.mypetlog.mypetlogapi.shop.service;

import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.common.core.util.PaginationUtils;
import com.mypetlog.entity.shop.ShopCategory;
import com.mypetlog.mypetlogapi.repository.shopRepository.ShopCategoryAPIRepository;
import com.mypetlog.mypetlogapi.shop.dto.ShopCategoryDTO;
import com.mypetlog.mypetlogapi.shop.dto.ShopCategoryParentDTO;
import com.mypetlog.mypetlogapi.shop.dto.ShopProductDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Log4j2
@Service
@RequiredArgsConstructor
public class ShopCategoryService {

    private final ShopCategoryAPIRepository categoryAPIRepository;

    public List<ShopCategoryParentDTO> getCategoryHierarchy() {
        List<ShopCategory> parents = categoryAPIRepository.findByParentIsNull();

        return parents.stream()
                .map(parent -> {
                    List<ShopCategory> children = categoryAPIRepository.findByParent(parent);

                    List<ShopCategoryDTO> childDTOs = children.stream()
                            .map(child -> ShopCategoryDTO.builder()
                                    .id(child.getId())
                                    .name(child.getName())
                                    .description(child.getDescription())
                                    .active(child.getActive())
                                    .build())
                            .toList();

                    return ShopCategoryParentDTO.builder()
                            .id(parent.getId())
                            .name(parent.getName())
                            .description(parent.getDescription())
                            .active(parent.getActive())
                            .children(childDTOs)
                            .build();
                })
                .toList();
    }

}
