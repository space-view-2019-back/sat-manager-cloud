 package com.ht.cloud.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DepartmentInfoVo {
    
    /**
     * 部门
     */
    private String department;

    /**
     * 职位
     */
    private String position;


}
