package com.ht.cloud.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

/**
 * 用户状态Enum
 */
@Getter
@AllArgsConstructor
public enum UserStatusEnum {
    
    /**
     * 禁用
     */
    DISABLED(0,"禁用"),
    
    /**
     * 正常
     */
    ENABLED(1,"正常"),
    
    /**
     * 审核中
     */
    REVIEW(2,"审核中"),
    
    /**
     * 风险
     */
    DANGER(3,"风险") ;

    @Setter
    @EnumValue
    private Integer status;
    

    @Getter
    @Setter
    private String desc;


    @JsonValue
    public Integer getSatus() {
        return status;
    }
}
