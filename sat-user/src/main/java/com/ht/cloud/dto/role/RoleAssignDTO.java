package com.ht.cloud.dto.role;

import java.util.ArrayList;
import java.util.List;

import javax.validation.constraints.NotNull;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class RoleAssignDTO {


    /**
     * 角色ID不能为空
     */
    @NotNull(message = "角色ID不能为空")
    private Long roleId;
    
    /**
     * 卫星列表
     */
    private List<Long> satList = new ArrayList<>();

    /**
     * 添加列表
     */
    private List<String> addList = new ArrayList<>();

    /**
     * 移除列表
     */
    private List<String> removeList = new ArrayList<>();


}
