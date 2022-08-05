package com.ht.cloud.dto.permission;

import com.ht.cloud.enums.PermissionApplyTypeEnum;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class AddApplyPermissionDTO {


    /**
     * 申请类型，1-角色 2-卫星/参数 3-资源
     */
    @NotNull(message = "申请类型，1-角色 2-卫星/参数 3-资源")
    private PermissionApplyTypeEnum applyType;


    /**
     * 申请描述
     */
    @NotBlank(message = "申请描述必填")
    private String applyDesc;

    /**
     * 申请参数
     */
    @NotEmpty(message = "申请参数必填")
    private List<String> applyParamList;

    /**
     * 卫星列表
     */
    private List<Long> satList = new ArrayList<>();

}
