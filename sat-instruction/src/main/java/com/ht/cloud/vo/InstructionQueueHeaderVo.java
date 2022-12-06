package com.ht.cloud.vo;

import com.ht.cloud.entity.BParam;
import lombok.*;

import java.io.Serializable;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class InstructionQueueHeaderVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 参数列表
     */
    private CopyOnWriteArrayList<InstructionParamVo> paramList = new CopyOnWriteArrayList<>();

    /**
      * 队列选项列表
     */
    private List<InstructionQueueLabelVo> queueLabelList = new ArrayList<>();

}