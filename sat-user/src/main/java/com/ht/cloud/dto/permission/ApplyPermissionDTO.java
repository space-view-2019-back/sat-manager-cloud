 package com.ht.cloud.dto.permission;

import java.util.ArrayList;
import java.util.List;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;

import org.hibernate.validator.constraints.Range;

import com.ht.cloud.enums.PermissionApplyTypeEnum;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ApplyPermissionDTO {
    
    
    /**
     * 申请类型，1-角色 2-卫星/参数 3-资源
     */
    @Range(min = 1,max = 3,message = "申请类型，1-角色 2-卫星/参数 3-资源")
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
