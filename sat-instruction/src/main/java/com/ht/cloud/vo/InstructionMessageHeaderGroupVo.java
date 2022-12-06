package com.ht.cloud.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.enums.InstructionStatusEnum;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class InstructionMessageHeaderGroupVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * ID
     */
    private Long id;

    /**
     * 分组详情
     */
    private String groupInfo;

    /**
     * 是否为分组指令
     */
    @Builder.Default
    private boolean isGroup = false;

    @Builder.Default
    private boolean isProcessing = false;

    /**
     * 指令详情列表
     */
    @Builder.Default
    private List<InstructionMessageHeaderVo> messageList = new LinkedList<>();

}