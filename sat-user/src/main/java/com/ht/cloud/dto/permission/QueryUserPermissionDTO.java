package com.ht.cloud.dto.permission;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.PermissionApplyStatusEnum;
import com.ht.cloud.enums.PermissionApplyTypeEnum;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper=false)
public class QueryUserPermissionDTO extends Page<SUser> {

    /**
     *
     */
    private static final long serialVersionUID = 1L;
    
    @JsonProperty( access = JsonProperty.Access.WRITE_ONLY)
    private Long userId;
    
    @JsonProperty( access = JsonProperty.Access.WRITE_ONLY)
    private PermissionApplyTypeEnum applyType;    
    
    @JsonProperty( access = JsonProperty.Access.WRITE_ONLY)
    private PermissionApplyStatusEnum applyStatus; 

}
