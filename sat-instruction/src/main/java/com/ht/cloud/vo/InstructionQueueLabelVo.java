package com.ht.cloud.vo;

import lombok.*;

import java.io.Serializable;
import java.util.*;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class InstructionQueueLabelVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * label 名字
     */
    private String labelName;

    /**
     * 是否正在处理
     */
    private boolean isProcessing;

    /**
     * 队列列表
     */
    @Builder.Default
    private List<InstructionQueuerVo> queueList = new ArrayList<>();
}