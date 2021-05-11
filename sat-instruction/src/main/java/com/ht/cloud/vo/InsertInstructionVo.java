package com.ht.cloud.vo;

import java.io.Serializable;
import java.util.List;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
public class InsertInstructionVo implements Serializable {

    private static final long serialVersionUID = 1L;


    /**
     * 卫星ID
     */
    private Long satelliteId;
    
    /**
     * 1插入队列当前位置
     * 2追加至当前队列尾部
     */
    private Integer insertType;
    
    /**
     * 指令队列ID 集合
     */
    private List<Long> insList;
    
}