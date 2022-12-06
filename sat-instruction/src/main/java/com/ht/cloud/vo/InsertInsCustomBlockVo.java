package com.ht.cloud.vo;

import com.ht.cloud.enums.InstructionTypeEnum;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class InsertInsCustomBlockVo {

    /**
     * 数据块内容
     */
    String content;

    /**
     * 数据块描述
     */
    String description;

    /**
     * 插入类型
     * 3, "程控指令块",
     * 4, "程控数据块";
     */
    InstructionTypeEnum insType;

}
