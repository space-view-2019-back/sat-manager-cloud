package com.ht.cloud.vo;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class TaskPlanCustomBlockVo {
    
    /**
     * 数据块内容
     */
    String content;
    
    /**
     * 数据块描述
     */
    String description;
    
}
