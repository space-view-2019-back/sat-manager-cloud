package com.ht.cloud.model.dto.permission;

import com.ht.cloud.model.enums.PermissionApplyTypeEnum;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ShowApplyPermissionDTO {


    /**
     * 申请类型，1-角色 2-卫星/参数 3-资源
     */
    @NotNull(message = "申请类型，1-角色 2-卫星/参数 3-资源")
    private PermissionApplyTypeEnum applyType;


    /**
     * 申请ID
     */
    @NotNull(message = "申请ID")
    private Long applyId;

}
