package com.mypetlog.mypetlogapi.market.service;
import com.mypetlog.common.core.commonDTO.SearchRequest;
import com.mypetlog.common.core.error.*;
import org.springframework.data.domain.*;
import java.util.Set;
public enum MarketPaging {
    PRODUCT(Set.of("id","createdAt","updatedAt","title","price.amount","status")),
    COMMENT(Set.of("id","createdAt","updatedAt","content")),
    FAVORITE(Set.of("id","createdAt","updatedAt")),
    TRANSACTION(Set.of("id","createdAt","updatedAt","status"));
    private final Set<String> fields;
    MarketPaging(Set<String> fields){this.fields=fields;}
    public Pageable pageable(SearchRequest request){
        if(request.getPage()==null || request.getPage()<1 || request.getSize()==null || request.getSize()<1 || request.getSize()>100
                || request.getSortBy()==null || !fields.contains(request.getSortBy())) throw new CustomException(ErrorCode.INVALID_INPUT);
        Sort.Direction direction=Boolean.TRUE.equals(request.getAsc())?Sort.Direction.ASC:Sort.Direction.DESC;
        Sort sort=Sort.by(direction,request.getSortBy());
        if(!"id".equals(request.getSortBy())) sort=sort.and(Sort.by(direction,"id"));
        return PageRequest.of(request.getPage()-1,request.getSize(),sort);
    }
}
