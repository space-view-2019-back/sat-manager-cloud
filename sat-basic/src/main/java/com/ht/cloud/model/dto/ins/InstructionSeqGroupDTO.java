package com.ht.cloud.model.dto.ins;

import cn.hutool.core.util.IdUtil;
import com.ht.cloud.model.entity.RUserSequence;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InstructionSeqGroupDTO {

    @NotBlank(message = "指令序号名不能为空")
    private String groupName;

    private List<InstructionSeqDTO> seqList;

    public InstructionSeqGroupDTO(String groupName) {
        this.groupName = groupName;
    }

    public RUserSequence transSeq(Long userId, LocalDateTime now) {
        RUserSequence userSequence = new RUserSequence();
        userSequence.setId(IdUtil.getSnowflakeNextId());
        userSequence.setName(groupName);
        userSequence.setDescription("批量导入");
        userSequence.setUserId(userId);
        userSequence.setInsertTime(now);
        return userSequence;

    }
}
