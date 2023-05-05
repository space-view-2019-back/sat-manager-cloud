package com.ht.cloud.dto;

import com.ht.cloud.enums.InstructionAddStatusEnum;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InstructionApplyInfoDTO {

    private Long id;

    private InstructionAddStatusEnum status = InstructionAddStatusEnum.APPLY;

    public InstructionApplyInfoDTO(Long id) {
        this.id = id;
    }
}
