package com.ht.cloud.model.dto;

import com.ht.cloud.model.enums.InstructionAddStatusEnum;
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
