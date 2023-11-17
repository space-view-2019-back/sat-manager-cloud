package com.ht.cloud.model.dto;

import com.ht.cloud.model.enums.InstructionApplyStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InstructionApplyInfoDTO {

    private Long userId;

    private InstructionApplyStatus status;

    private LocalDateTime applyTime;

    private String desc;

    public InstructionApplyInfoDTO(Long userId, InstructionApplyStatus status) {
        this.userId = userId;
        this.status = status;
    }

}
