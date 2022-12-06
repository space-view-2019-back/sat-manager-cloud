package com.ht.cloud.bo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotNull;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FormulaHandleBO {

    /**
     * 卫星ID
     */
    @NotNull
    private Long satelliteId;

    /**
     * 队列名称
     */
    private String queueName;

    /**
     * 指令ID
     */
    private Long insId;

    /**
     * 成功状态
     */
    private boolean success;

    /**
     * 是否为前判
     */
    private boolean isBefore;

}
